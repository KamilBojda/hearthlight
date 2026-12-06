package haven;

import haven.render.*;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/* Minesweeper for mines: when the game shows a cave-in warning (falling
 * dust, gfx/fx/cavewarn), the tile it falls on is given a number, its
 * strength (1 to 8, higher is worse), drawn on the ground. Tiles can also
 * be flagged by hand: danger (×), safe (·) or unsure (?). Kept in the map
 * file, per map grid, so they stay between sessions; and can be exported
 * to a file and imported by someone else (the common ".hems" format).
 *
 * Each tile is one byte: the low four bits the number, the high four the
 * flag. */
public class HlSweeper {
    public static volatile boolean on = Utils.getprefb("hl-msweeper", true);
    /* Marking: clicks on the map flag tiles instead of walking. */
    public static volatile boolean marking = false;

    private static final String INDEX = "ender-ms-index";
    private static final String GRID = "ender-ms-grid-%x";
    private static final int TILES = MCache.cmaps.x * MCache.cmaps.y;

    static final byte NO_COUNT = (byte)0x0f;	/* leave the number alone */
    static final byte NO_FLAGS = (byte)0xf0;	/* leave the flag alone */
    static final byte COUNT = (byte)0x0f, FLAGS = (byte)0xf0;
    public static final byte CLEAR = 0x00, SAFE = 0x10, DANGER = 0x20, MAYBE = 0x30;
    /* An older layout, read when importing old exports. */
    private static final byte OLD_SAFE = (byte)0xff, OLD_DANGER = (byte)0xfe;

    private static HlSweeper cur = null;

    private final MapFile file;
    private final Object lock = new Object();
    private final Set<Long> ids = new HashSet<>();
    private final Map<Long, byte[]> vals = new HashMap<>();
    private final Map<Long, Node[]> nodes = new HashMap<>();

    private HlSweeper(MapFile file) {
	this.file = file;
	try(InputStream in = file.sfetch(INDEX)) {
	    StreamMessage msg = new StreamMessage(in);
	    if(msg.uint8() == 1) {
		while(!msg.eom())
		    ids.add(msg.int64());
	    }
	} catch(IOException | RuntimeException e) {
	    /* none yet */
	}
    }

    /* The map file of the logged-in character. */
    public static void attach(MapFile file) {
	cur = (file == null) ? null : new HlSweeper(file);
    }

    public static void on(boolean v) {
	on = v;
	Utils.setprefb("hl-msweeper", v);
    }

    /* ---- values ---- */

    static byte set(byte v, byte count, byte flags) {
	count &= COUNT;
	flags &= FLAGS;
	if(count != NO_COUNT)
	    v = (byte)((v & FLAGS) | count);
	if(flags != (NO_FLAGS & FLAGS))
	    v = (byte)((v & COUNT) | flags);
	return(v);
    }

    /* The cave-in warning's strength (0-255) as a tile number. */
    static byte count(int str) {
	return((byte)Utils.clip(str / 30, 0, 14));
    }

    static void unold(byte[] v) {
	for(int i = 0; i < v.length; i++) {
	    if(v[i] == OLD_SAFE)
		v[i] = SAFE;
	    else if(v[i] == OLD_DANGER)
		v[i] = DANGER;
	}
    }

    /* A cave-in warning appeared: sprite data starts with its strength. */
    public static void dust(Sprite.Owner owner, Message sdt) {
	HlSweeper s = cur;
	if((s == null) || !(sdt instanceof MessageBuf))
	    return;
	try {
	    int str = ((MessageBuf)sdt).clone().uint8();
	    Gob g = null;
	    if(owner instanceof Gob)
		g = (Gob)owner;
	    else if(owner instanceof Gob.Overlay)
		g = ((Gob.Overlay)owner).gob;
	    if(g == null)
		return;
	    s.mark(g.glob.map, g.rc, count(str), NO_FLAGS);
	} catch(RuntimeException e) {
	}
    }

    void mark(MCache map, Coord2d rc, byte count, byte flags) {
	Coord tc = rc.floor(MCache.tilesz);
	MCache.Grid grid;
	try {
	    grid = map.getgridt(tc);
	} catch(Loading l) {
	    return;
	}
	if(grid == null)
	    return;
	Coord lc = tc.sub(grid.gc.mul(MCache.cmaps));
	synchronized(lock) {
	    byte[] v = load(grid.id);
	    if(v == null) {
		vals.put(grid.id, v = new byte[TILES]);
		ids.add(grid.id);
		storeindex();
	    }
	    int i = lc.x + (lc.y * MCache.cmaps.x);
	    v[i] = set(v[i], count, flags);
	    store(grid.id, v);
	}
    }

    /* ---- the map file ---- */

    private byte[] load(long id) {
	synchronized(lock) {
	    byte[] v = vals.get(id);
	    if((v != null) || !ids.contains(id))
		return(v);
	    try(InputStream in = file.sfetch(GRID, id)) {
		v = readgrid(new StreamMessage(in));
	    } catch(IOException | RuntimeException e) {
		v = null;
	    }
	    if(v == null) {
		ids.remove(id);
		storeindex();
	    } else {
		vals.put(id, v);
	    }
	    return(v);
	}
    }

    static byte[] readgrid(Message msg) {
	int ver = msg.uint8();
	if((ver != 2) && (ver != 3))
	    return(null);
	byte[] v = new ZMessage(msg).bytes(TILES);
	if(ver == 2)
	    unold(v);
	return(v);
    }

    private void storeindex() {
	try(StreamMessage out = new StreamMessage(file.sstore(INDEX))) {
	    out.adduint8(1);
	    for(long id : ids)
		out.addint64(id);
	} catch(IOException | RuntimeException e) {
	}
    }

    private void store(long id, byte[] v) {
	try(StreamMessage out = new StreamMessage(file.sstore(GRID, id))) {
	    out.adduint8(3);
	    ZMessage z = new ZMessage(out);
	    z.addbytes(v);
	    z.finish();
	} catch(IOException | RuntimeException e) {
	}
    }

    /* ---- export and import ---- */

    private static final byte[] SIG = "Haven Minesweeper 1".getBytes(Utils.ascii);

    public static void export(GameUI gui) {
	HlSweeper s = cur;
	if(s == null)
	    return;
	java.awt.EventQueue.invokeLater(() -> {
	    javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
	    fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Minesweeper data", "hems"));
	    if(fc.showSaveDialog(null) != javax.swing.JFileChooser.APPROVE_OPTION)
		return;
	    Path p = fc.getSelectedFile().toPath();
	    if(p.getFileName().toString().indexOf('.') < 0)
		p = p.resolveSibling(p.getFileName() + ".hems");
	    Path path = p;
	    new HackThread(() -> {
		boolean ok = s.export(path);
		gui.ui.msg(ok ? "Minesweeper marks exported." : "Could not export the minesweeper marks.", ok ? Color.WHITE : Color.RED, null);
	    }, "Minesweeper export").start();
	});
    }

    private boolean export(Path path) {
	List<Long> all;
	synchronized(lock) {
	    all = new ArrayList<>(ids);
	}
	if(all.isEmpty())
	    return(false);
	try(OutputStream fp = new BufferedOutputStream(Files.newOutputStream(path))) {
	    StreamMessage msg = new StreamMessage(fp);
	    msg.addbytes(SIG);
	    msg.adduint8(3);
	    ZMessage z = new ZMessage(msg);
	    for(long id : all) {
		byte[] v = load(id);
		if(v == null)
		    continue;
		synchronized(lock) {
		    z.addint64(id);
		    z.addbytes(v);
		}
	    }
	    z.finish();
	    msg.flush();
	    return(true);
	} catch(IOException | RuntimeException e) {
	    return(false);
	}
    }

    public static void imp(GameUI gui) {
	HlSweeper s = cur;
	if(s == null)
	    return;
	java.awt.EventQueue.invokeLater(() -> {
	    javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
	    fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Minesweeper data", "hems"));
	    if(fc.showOpenDialog(null) != javax.swing.JFileChooser.APPROVE_OPTION)
		return;
	    Path path = fc.getSelectedFile().toPath();
	    new HackThread(() -> {
		int n = s.imp(path);
		gui.ui.msg((n >= 0) ? ("Minesweeper marks imported for " + n + " map grids.") : "Could not import the minesweeper marks.",
			   (n >= 0) ? Color.WHITE : Color.RED, null);
	    }, "Minesweeper import").start();
	});
    }

    private int imp(Path path) {
	try(InputStream fp = new BufferedInputStream(Files.newInputStream(path))) {
	    Message msg = new StreamMessage(fp);
	    if(!Arrays.equals(SIG, msg.bytes(SIG.length)))
		return(-1);
	    int ver = msg.uint8();
	    if((ver != 1) && (ver != 3))
		return(-1);
	    ZMessage z = new ZMessage(msg);
	    int n = 0;
	    while(!z.eom()) {
		long id = z.int64();
		byte[] in = z.bytes(TILES);
		if(ver == 1)
		    unold(in);
		merge(id, in);
		n++;
	    }
	    return(n);
	} catch(IOException | RuntimeException e) {
	    return(-1);
	}
    }

    /* Imported marks go over one's own, tile by tile, where they have any. */
    private void merge(long id, byte[] in) {
	synchronized(lock) {
	    byte[] v = load(id);
	    if(v == null) {
		vals.put(id, v = new byte[TILES]);
		ids.add(id);
		storeindex();
	    }
	    for(int i = 0; i < TILES; i++) {
		if(in[i] == 0)
		    continue;
		byte c = (byte)(in[i] & COUNT);
		v[i] = set(v[i], (c == 0) ? NO_COUNT : c, (byte)(in[i] & FLAGS));
	    }
	    store(id, v);
	}
    }

    /* ---- marking by hand ---- */

    private static Indir<Resource> prevcurs = null;

    public static void marking(MapView mv, boolean v) {
	if(v == marking)
	    return;
	marking = v;
	if(v) {
	    if(!on)
		on(true);
	    prevcurs = mv.cursor;
	    mv.cursor = MapWnd.markcurs.indir();
	    GameUI gui = mv.getparent(GameUI.class);
	    if(gui != null)
		gui.ui.msg("Marking tiles: click for danger, Shift for unsure, Alt for safe, Ctrl to clear. Right-click to stop.", Color.WHITE, null);
	} else {
	    mv.cursor = prevcurs;
	    prevcurs = null;
	}
    }

    /* A click on the map while marking; true when it was used. */
    public static boolean click(MapView mv, Coord c, int button) {
	if(!marking)
	    return(false);
	if(button == 3) {
	    marking(mv, false);
	    return(true);
	}
	if(button != 1)
	    return(true);
	HlSweeper s = cur;
	if(s == null)
	    return(true);
	UI ui = mv.ui;
	byte flag = ui.modctrl ? CLEAR : ui.modshift ? MAYBE : ui.modmeta ? SAFE : DANGER;
	mv.new Hittest(c) {
	    protected void hit(Coord pc, Coord2d mc, ClickData inf) {
		s.mark(ui.sess.glob.map, mc, NO_COUNT, flag);
	    }
	}.run();
	return(true);
    }

    /* ---- drawing ---- */

    private static final Color SAFE_COL = new Color(32, 220, 80), DANGER_COL = new Color(240, 32, 100), MAYBE_COL = new Color(193, 87, 251);
    private static final Color[] COLS = {
	new Color(150, 200, 245), new Color(142, 225, 207), new Color(182, 210, 127), new Color(233, 225, 34),
	new Color(250, 195, 56), new Color(255, 150, 65), new Color(230, 80, 32), new Color(235, 20, 16),
    };
    private static final Map<Byte, Tex> texs = new HashMap<>();

    /* What a tile shows: "× 3", "3", "·" ... */
    static String text(byte v) {
	byte f = (byte)(v & FLAGS), c = (byte)(v & COUNT);
	String fs = (f == SAFE) ? "·" : (f == DANGER) ? "×" : (f == MAYBE) ? "?" : null;
	String cs = (c == 0) ? null : String.valueOf(c);
	if(fs == null)
	    return(cs);
	return((cs == null) ? fs : (fs + " " + cs));
    }

    private static Tex tex(byte v) {
	if(v == 0)
	    return(null);
	synchronized(texs) {
	    if(texs.containsKey(v))
		return(texs.get(v));
	    byte f = (byte)(v & FLAGS), c = (byte)(v & COUNT);
	    BufferedImage fi = null, ci = null;
	    if(f == SAFE)
		fi = HlTheme.title.render("·", SAFE_COL).img;
	    else if(f == DANGER)
		fi = HlTheme.title.render("×", DANGER_COL).img;
	    else if(f == MAYBE)
		fi = HlTheme.title.render("?", MAYBE_COL).img;
	    if(c != 0)
		ci = HlTheme.title.render(String.valueOf(c), COLS[Utils.clip(c - 1, 0, COLS.length - 1)]).img;
	    Tex t = ((fi == null) && (ci == null)) ? null : new TexI(ItemInfo.catimgsh(UI.scale(2), fi, ci));
	    texs.put(v, t);
	    return(t);
	}
    }

    /* The marks of one map cut (a quarter of a grid each way), for the
     * terrain's layer; the empty node where there are none. */
    public static RenderTree.Node cut(MCache map, Coord cc) {
	HlSweeper s = cur;
	if((s == null) || !on)
	    return(RenderTree.Node.nil);
	MCache.Grid grid = map.getgrid(cc.div(MCache.cutn));
	Coord lc = cc.mod(MCache.cutn);
	int i = lc.x + (lc.y * MCache.cutn.x);
	synchronized(s.lock) {
	    byte[] v = s.load(grid.id);
	    if(v == null)
		return(RenderTree.Node.nil);
	    Node[] ns = s.nodes.computeIfAbsent(grid.id, k -> new Node[MCache.cutn.x * MCache.cutn.y]);
	    if((ns[i] == null) || (ns[i].v != v))
		ns[i] = new Node(map, v, lc, grid.gc.mul(MCache.cmaps).add(lc.mul(MCache.cutsz)));
	    return(ns[i]);
	}
    }

    static class Node implements RenderTree.Node, PView.Render2D {
	final MCache map;
	final byte[] v;
	final Coord lc;	/* the cut in its grid */
	final Coord ul;	/* its first tile, in the world */

	Node(MCache map, byte[] v, Coord lc, Coord ul) {
	    this.map = map; this.v = v; this.lc = lc; this.ul = ul;
	}

	public void draw(GOut g, Pipe state) {
	    Coord o = lc.mul(MCache.cutsz);
	    Area view = Area.sized(g.sz());
	    for(int y = 0; y < MCache.cutsz.y; y++) {
		for(int x = 0; x < MCache.cutsz.x; x++) {
		    Tex t = tex(v[(o.x + x) + ((o.y + y) * MCache.cmaps.x)]);
		    if(t == null)
			continue;
		    /* the tile's middle, from the cut's corner, on the ground */
		    Coord2d mc = Coord2d.of(x + 0.5, y + 0.5).mul(MCache.tilesz);
		    float z;
		    try {
			z = (float)map.getcz(mc.add(ul.mul(MCache.tilesz)));
		    } catch(Loading l) {
			z = 0;
		    }
		    Coord3f sc = Homo3D.obj2view(new Coord3f((float)mc.x, -(float)mc.y, z + 1), state, view);
		    if((sc == null) || !Coord.of((int)sc.x, (int)sc.y).isect(Coord.z, g.sz()))
			continue;
		    g.aimage(t, Coord.of((int)sc.x, (int)sc.y), 0.5, 0.5);
		}
	    }
	}
    }
}
