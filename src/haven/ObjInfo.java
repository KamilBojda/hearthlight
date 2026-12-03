package haven;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;
import haven.render.*;

/* Information drawn over objects in the world: how far crops and trees
 * have grown, what trees and bushes can be harvested, what a barrel
 * holds, what coops, troughs and garden pots lack, and the health of
 * damaged objects. */
public class ObjInfo extends GAttrib implements RenderTree.Node, PView.Render2D {
    public static final String[] partids = {"plant", "tree", "treeparts", "needs", "health", "barrel", "contents", "quality", "taken", "timer", "damage", "fleece"};
    public static final String[] partnames = {"Crop growth", "Tree and bush growth", "What trees and bushes give",
					      "What coops, troughs and pots need", "Damaged objects", "Barrel contents",
					      "Cheese stage on each rack shelf, sign contents", "Quality (after inspecting an object)",
					      "How much is left (after inspecting)",
					      "Smelting time left (ore smelter, stack furnace, finery forge)",
					      "Damage dealt and taken in fights",
					      "Shearable animals (shears over them)"};
    private static final Map<String, Boolean> partstate = new HashMap<>();
    public static volatile boolean enabled = Utils.getprefb("ui-objinfo", true);
    private static final int TREE_START = 10, BUSH_START = 30;
    private static final Color BARREL_COL = new Color(252, 235, 255);
    private static final Color BG = new Color(0, 0, 0, 84);

    static {
	for(String p : partids)
	    partstate.put(p, Utils.getprefb("ui-objinfo-" + p, true));
    }

    public static boolean part(String id) {
	synchronized(partstate) {
	    return(partstate.getOrDefault(id, true));
	}
    }

    public static void part(String id, boolean val) {
	synchronized(partstate) {
	    partstate.put(id, val);
	}
	Utils.setprefb("ui-objinfo-" + id, val);
    }

    public static void enabled(boolean val) {
	enabled = val;
	Utils.setprefb("ui-objinfo", val);
    }

    /* What inspecting an object told: its quality and how much of it is taken. */
    private static final Map<Long, Integer> quality = new LinkedHashMap<Long, Integer>() {
	protected boolean removeEldestEntry(Map.Entry<Long, Integer> e) {return(size() > 400);}
    };
    private static final Map<Long, Integer> taken = new LinkedHashMap<Long, Integer>() {
	protected boolean removeEldestEntry(Map.Entry<Long, Integer> e) {return(size() > 400);}
    };
    private static final java.util.regex.Pattern QRE = java.util.regex.Pattern.compile("Quality:\\s*(\\d+)");
    private static final java.util.regex.Pattern TRE = java.util.regex.Pattern.compile("(\\d+)% taken");

    /* The game answers an inspection with a message from its own resource code; read it by name. */
    public static void notice(GameUI gui, UI.Notice msg) {
	boolean dbg = System.getProperty("haven.dbgnotice") != null;
	if(dbg)
	    System.err.println("notice: " + msg.getClass().getName() + ": " + msg.message());
	if(!msg.getClass().getName().equals("haven.res.ui.inspect.Info"))
	    return;
	try {
	    long id = ((Number)msg.getClass().getField("gobid").get(msg)).longValue();
	    String text = (String)msg.getClass().getField("text").get(msg);
	    if(dbg)
		System.err.println("inspect: gob " + id + ": " + text);
	    for(String line : text.split("\\r?\\n")) {
		java.util.regex.Matcher m = QRE.matcher(line.trim());
		if(m.find()) {
		    synchronized(quality) {
			quality.put(id, Integer.parseInt(m.group(1)));
		    }
		}
		m = TRE.matcher(line.trim());
		if(m.find()) {
		    synchronized(taken) {
			taken.put(id, Integer.parseInt(m.group(1)));
		    }
		}
	    }
	} catch(ReflectiveOperationException | RuntimeException e) {
	    if(dbg)
		System.err.println("inspect: could not read the message: " + e);
	}
    }


    /* Smelting timers: when a smelter's window is opened the time left on its items is read, and
     * it is then counted down over the (lit) smelter by the clock. */
    private static class TimerData {
	Window wnd = null;
	double wndat = 0;	/* when the window was found (its items arrive after it) */
	int remaining = 0;	/* seconds, as of ts */
	long ts = 0;

	int value(boolean cold) {
	    if((remaining <= 0) || (ts <= 0))
		return(0);
	    return((int)((cold ? 2f : 1f) * remaining - ((System.currentTimeMillis() - ts) / 1000f)));
	}
    }

    private static final Map<Long, TimerData> timers = new HashMap<>();
    private static Gob interacted = null;
    private static double interactedat = 0;
    private static double timerlast = 0;
    private static final String SMELTER = "gfx/terobjs/smelter", STACKF = "gfx/terobjs/primsmelter", FORGE = "gfx/terobjs/fineryforge";

    private static String windowof(String res) {
	if(SMELTER.equals(res)) return("ore smelter");
	if(STACKF.equals(res)) return("stack furnace");
	if(FORGE.equals(res)) return("finery forge");
	return(null);
    }

    /* The player right-clicked an object: remember it if it is a smelter. */
    public static void interacted(Gob gob) {
	try {
	    Drawable d = gob.getattr(Drawable.class);
	    String res = (d == null) ? null : d.getres().name;
	    if((res != null) && (windowof(res) != null)) {
		interacted = gob;
		interactedat = Utils.rtime();
	    }
	} catch(Loading l) {
	}
    }

    private static void collect(Widget w, List<WItem> out) {
	for(Widget ch = w.child; ch != null; ch = ch.next) {
	    if(ch instanceof WItem)
		out.add((WItem)ch);
	    collect(ch, out);
	}
    }

    private static boolean lit(String res, int sdt) {
	if(SMELTER.equals(res)) return((sdt & 0b0010) != 0);
	if(STACKF.equals(res)) return((sdt & 0b0001) != 0);
	return(true);	/* the finery forge's flags are not known */
    }

    private static int remaining(WItem w, String res, boolean lit) {
	GItem item = w.item;
	double meter = 0;
	try {
	    if(item.meter > 0) {
		meter = item.meter / 100.0;
	    } else {
		GItem.MeterInfo m = ItemInfo.find(GItem.MeterInfo.class, item.info());
		meter = (m != null) ? m.meter() : 0;
	    }
	    if(meter <= 0)
		return(-1);
	    double minutes;
	    if(FORGE.equals(res)) {
		minutes = 9;
	    } else {
		boolean well = false;
		for(ItemInfo inf : item.info()) {
		    if((inf instanceof ItemInfo.AdHoc) && ((ItemInfo.AdHoc)inf).str.text.contains("Well mined"))
			well = true;
		}
		minutes = well ? 41.25 : 55;
	    }
	    double rem = minutes * 60 * (1 - meter);
	    if(lit)
		rem -= (System.currentTimeMillis() - item.meterUpdated) / 1000.0;
	    return(Math.max((int)rem, 0));
	} catch(Loading l) {
	    return(-1);
	}
    }

    /* Called every frame; the work is done a few times a second. */
    public static void timertick(GameUI gui) {
	double now = Utils.rtime();
	if(now - timerlast < 0.4)
	    return;
	timerlast = now;
	Gob g = interacted;
	if((g != null) && (now - interactedat > 10))
	    interacted = g = null;
	if(g != null) {
	    try {
		String res = g.getattr(Drawable.class).getres().name;
		String want = windowof(res);
		for(Widget w = gui.child; (w != null) && (want != null); w = w.next) {
		    if((w instanceof Window) && (((Window)w).cap != null) && ((Window)w).cap.toLowerCase().contains(want)) {
			synchronized(timers) {
			    TimerData td = timers.computeIfAbsent(g.id, k -> new TimerData());
			    td.wnd = (Window)w;
			    td.wndat = now;
			}
			interacted = null;
			break;
		    }
		}
	    } catch(RuntimeException e) {
	    }
	}
	synchronized(timers) {
	    for(Iterator<Map.Entry<Long, TimerData>> it = timers.entrySet().iterator(); it.hasNext();) {
		Map.Entry<Long, TimerData> e = it.next();
		TimerData td = e.getValue();
		Gob gob = gui.ui.sess.glob.oc.getgob(e.getKey());
		if(gob == null) {
		    it.remove();
		    continue;
		}
		if(td.wnd != null) {
		    if(td.wnd.parent == null) {
			td.wnd = null;
		    } else {
			try {
			    Drawable d = gob.getattr(Drawable.class);
			    String res = d.getres().name;
			    ResDrawable rd = (d instanceof ResDrawable) ? (ResDrawable)d : null;
			    Message m = (rd == null) ? null : rd.sdt.clone();
			    int sdt = ((m == null) || m.eom()) ? 0 : m.uint8();
			    boolean lit = lit(res, sdt);
			    List<WItem> items = new ArrayList<>();
			    collect(td.wnd, items);
			    int best = -1;
			    for(WItem w : items) {
				int r = remaining(w, res, lit);
				if((r >= 0) && ((best < 0) || (r < best)))
				    best = r;
			    }
			    /* Only what the items tell: right after the window
			     * opens they are not there yet, and the time from
			     * before must not be lost. An empty smelter has none. */
			    if(best >= 0) {
				td.remaining = best;
				td.ts = System.currentTimeMillis();
			    } else if(items.isEmpty() && (now - td.wndat > 2.0)) {
				td.remaining = 0;
				td.ts = System.currentTimeMillis();
			    }
			} catch(RuntimeException x) {
			}
		    }
		}
		if((td.wnd == null) && (td.value(false) <= 0))
		    it.remove();
	    }
	}
    }

    /* The smelting time left on an item in a smelter's or finery forge's
     * window, in seconds, or -1 when it is in no such window. It counts
     * down between the game's updates only when the smelter is known to
     * be lit (its window was opened from the object). */
    public static int itemleft(WItem w) {
	Window wnd = w.getparent(Window.class);
	if((wnd == null) || (wnd.cap == null))
	    return(-1);
	String cap = wnd.cap.toLowerCase(), res;
	if(cap.contains(windowof(SMELTER)))
	    res = SMELTER;
	else if(cap.contains(windowof(STACKF)))
	    res = STACKF;
	else if(cap.contains(windowof(FORGE)))
	    res = FORGE;
	else
	    return(-1);
	boolean lit = false;
	try {
	    Long id = null;
	    synchronized(timers) {
		for(Map.Entry<Long, TimerData> e : timers.entrySet()) {
		    if(e.getValue().wnd == wnd)
			id = e.getKey();
		}
	    }
	    Gob gob = (id == null) ? null : w.ui.sess.glob.oc.getgob(id);
	    if(gob != null) {
		Drawable d = gob.getattr(Drawable.class);
		ResDrawable rd = (d instanceof ResDrawable) ? (ResDrawable)d : null;
		Message m = (rd == null) ? null : rd.sdt.clone();
		lit = lit(res, ((m == null) || m.eom()) ? 0 : m.uint8());
	    }
	} catch(RuntimeException e) {
	}
	return(remaining(w, res, lit));
    }

    public static String timefmt(int secs) {
	int h = secs / 3600, m = (secs % 3600) / 60, s = secs % 60;
	return((h > 0) ? String.format("%d:%02d:%02d", h, m, s) : String.format("%d:%02d", m, s));
    }

    /* The icons of what trees, bushes and the like give, by resource name of the object. */
    private static final Map<String, Map<String, String>> contents = new HashMap<>();

    private static void c(String res, String... kv) {
	Map<String, String> m = new HashMap<>();
	for(int i = 0; i + 1 < kv.length; i += 2)
	    m.put(kv[i], kv[i + 1]);
	contents.put("gfx/terobjs/" + res, m);
    }

    static {
	for(String b : new String[] {"blackberrybush", "blackcurrant", "blackthorn", "dogrose", "elderberrybush", "gooseberrybush",
				     "raspberrybush", "redcurrant", "sandthorn", "witherstand"})
	    c("bushes/" + b, "Seed", "gfx/invobjs/seed-" + b);
	c("bushes/teabush", "Seed", "gfx/invobjs/seed-teabush", "Leaf", "gfx/invobjs/tea-fresh");
	c("trees/alder", "Bough", "gfx/invobjs/bough-alder");
	c("trees/almondtree", "Seed", "gfx/invobjs/almond");
	c("trees/appletree", "Seed", "gfx/invobjs/apple");
	c("trees/appletreegreen", "Seed", "gfx/invobjs/applegreen");
	c("trees/beech", "Seed", "gfx/invobjs/seed-beech", "Bark", "gfx/invobjs/toughbark", "Bough", "gfx/invobjs/bough-beech");
	c("trees/birch", "Bark", "gfx/invobjs/bark-birch");
	c("trees/cedar", "Bark", "gfx/invobjs/toughbark");
	c("trees/cherry", "Seed", "gfx/invobjs/cherry");
	c("trees/chestnuttree", "Seed", "gfx/invobjs/chestnut");
	c("trees/conkertree", "Leaf", "gfx/invobjs/leaf-conkertree");
	c("trees/elm", "Bark", "gfx/invobjs/toughbark", "Bough", "gfx/invobjs/bough-elm");
	c("trees/figtree", "Seed", "gfx/invobjs/fig", "Leaf", "gfx/invobjs/leaf-fig");
	c("trees/fir", "Bough", "gfx/invobjs/bough-fir");
	c("trees/grayalder", "Bough", "gfx/invobjs/small/bough-grayalder");
	c("trees/hazel", "Seed", "gfx/invobjs/hazelnut");
	c("trees/juniper", "Seed", "gfx/invobjs/seed-juniper", "Bark", "gfx/invobjs/toughbark");
	c("trees/laurel", "Seed", "gfx/invobjs/seed-laurel", "Leaf", "gfx/invobjs/leaf-laurel");
	c("trees/lemontree", "Seed", "gfx/invobjs/lemon");
	c("trees/linden", "Bark", "gfx/invobjs/toughbark", "Bough", "gfx/invobjs/small/bough-linden");
	c("trees/maple", "Leaf", "gfx/invobjs/leaf-maple");
	c("trees/medlartree", "Seed", "gfx/invobjs/medlar");
	c("trees/mulberry", "Seed", "gfx/invobjs/mulberry", "Leaf", "gfx/invobjs/leaf-mulberrytree", "Bark", "gfx/invobjs/toughbark");
	c("trees/olivetree", "Seed", "gfx/invobjs/olive");
	c("trees/orangetree", "Seed", "gfx/invobjs/orange");
	c("trees/peartree", "Seed", "gfx/invobjs/pear");
	c("trees/persimmontree", "Seed", "gfx/invobjs/persimmon");
	c("trees/plumtree", "Seed", "gfx/invobjs/plum");
	c("trees/poplar", "Bough", "gfx/invobjs/bough-poplar");
	c("trees/quincetree", "Seed", "gfx/invobjs/quince");
	c("trees/sorbtree", "Seed", "gfx/invobjs/sorbapple");
	c("trees/spruce", "Bough", "gfx/invobjs/small/bough-spruce");
	c("trees/strawberrytree", "Seed", "gfx/invobjs/woodstrawberry");
	c("trees/sweetgum", "Bough", "gfx/invobjs/small/bough-sweetgum");
	c("trees/walnuttree", "Seed", "gfx/invobjs/walnut");
	c("trees/wartybirch", "Bark", "gfx/invobjs/bark-birch");
	c("trees/willow", "Bark", "gfx/invobjs/bark-willow");
	c("trees/yew", "Bough", "gfx/invobjs/small/bough-yew");
	c("chickencoop", "Water", "gfx/invobjs/water", "Food", "gfx/invobjs/straw");
	c("trough", "Food", "gfx/invobjs/straw");
	c("gardenpot", "Water", "gfx/invobjs/water", "Soil", "gfx/invobjs/soil", "Flower", "gfx/invobjs/flower", "NotPlanted", "gfx/invobjs/gardenpot");
    }

    private static final Map<String, BufferedImage> icons = new HashMap<>();
    private boolean pending = false;

    private BufferedImage icon(String name, boolean big) {
	if(name == null)
	    return(null);
	String key = name + (big ? "#b" : "");
	synchronized(icons) {
	    if(icons.containsKey(key))
		return(icons.get(key));
	}
	try {
	    BufferedImage img = Resource.remote().load(name).get().layer(Resource.imgc).img;
	    img = PUtils.convolvedown(img, big ? UI.scale(40, 40) : UI.scale(20, 20), CharWnd.iconfilter);
	    synchronized(icons) {
		icons.put(key, img);
	    }
	    return(img);
	} catch(Loading l) {
	    pending = true;
	    return(null);
	} catch(RuntimeException e) {
	    synchronized(icons) {
		icons.put(key, null);
	    }
	    return(null);
	}
    }

    private static Color grad(double t) {
	t = Utils.clip(t, 0, 1);
	Color[] cs = {Color.RED, Color.ORANGE, Color.YELLOW, Color.GREEN};
	double p = t * (cs.length - 1);
	int i = Math.min(cs.length - 2, (int)p);
	return(Utils.blendcol(cs[i], cs[i + 1], p - i));
    }

    private static BufferedImage text(String str, Color col) {
	return(Utils.outline2(Text.render(str, col).img, Color.BLACK));
    }

    private static final Set<Long> dbgseen = new HashSet<>();
    private double lastdbg = 0;
    private Tex tex = null;
    private String sig = null;
    private double acc = 0;
    private final Coord3f pos = new Coord3f(0, 0, 1);

    public ObjInfo(Gob gob) {
	super(gob);
    }

    public void ctick(double dt) {
	if(!enabled)
	    return;
	acc += dt;
	if((acc < 0.5) && !pending && (sig != null))
	    return;
	acc = 0;
	try {
	    build();
	} catch(Loading l) {
	    pending = true;
	} catch(RuntimeException e) {
	    if(System.getProperty("haven.dbgnotice") != null) {
		System.err.println("objinfo: building gob " + gob.id + " failed: " + e);
		e.printStackTrace();
	    }
	    throw(e);
	}
    }

    private void set(String nsig, BufferedImage[] parts) {
	if(nsig.equals(sig) && !pending)
	    return;
	sig = nsig;
	Tex old = tex;
	boolean any = false;
	for(BufferedImage p : parts) {
	    if(p != null)
		any = true;
	}
	tex = any ? new TexI(ItemInfo.catimgsh(UI.scale(3), partsNonNull(parts))) : null;
	if(old != null)
	    old.dispose();
    }

    private static BufferedImage[] partsNonNull(BufferedImage[] in) {
	List<BufferedImage> l = new ArrayList<>();
	for(BufferedImage i : in) {
	    if(i != null)
		l.add(i);
	}
	return(l.toArray(new BufferedImage[0]));
    }

    private static int stage(ResDrawable rd) {
	Message m = rd.sdt.clone();
	return(m.eom() ? -1 : m.uint8());
    }

    private static int treescale(ResDrawable rd) {
	Message m = rd.sdt.clone();
	if(m.eom())
	    return(-1);
	m.skip(1);
	return(m.eom() ? -1 : m.uint8());
    }

    /* The parts that any kind of object can have. */
    private void common(List<BufferedImage> parts, StringBuilder sg) {
	if(part("damage")) {
	    DamageNumbers.Total dt = DamageNumbers.get(gob.id);
	    if((dt != null) && !dt.empty()) {
		sg.append("|d").append(dt.shp).append('/').append(dt.hhp).append('/').append(dt.armor);
		List<BufferedImage> nums = new ArrayList<>();
		if(dt.shp > 0) nums.add(text(Integer.toString(dt.shp), DamageNumbers.SHP_C));
		if(dt.hhp > 0) nums.add(text(Integer.toString(dt.hhp), DamageNumbers.HHP_C));
		if(dt.armor > 0) nums.add(text(Integer.toString(dt.armor), DamageNumbers.ARM_C));
		if(!nums.isEmpty())
		    parts.add(ItemInfo.catimgsh(UI.scale(4), nums.toArray(new BufferedImage[0])));
	    }
	}
	if(part("health")) {
	    GobHealth h = gob.getattr(GobHealth.class);
	    if((h != null) && (h.hp < 1.0f)) {
		int pc = Math.round(h.hp * 100);
		sg.append("|h").append(pc);
		parts.add(text(pc + "%", grad(h.hp)));
	    }
	}
    }

    private void build() {
	pending = false;

	Drawable d = gob.getattr(Drawable.class);
	if(!(d instanceof ResDrawable)) {
	    /* animals and players: only what every object can show */
	    List<BufferedImage> cp = new ArrayList<>();
	    StringBuilder cs = new StringBuilder("c");
	    if(part("fleece") && (d instanceof Composite) && shearable((Composite)d)) {
		BufferedImage img = icon("gfx/invobjs/shears", false);
		cs.append("|F").append((img != null) ? "+" : "?");
		if(img != null)
		    cp.add(img);
	    }
	    common(cp, cs);
	    set(cs.toString(), cp.toArray(new BufferedImage[0]));
	    return;
	}
	ResDrawable rd = (ResDrawable)d;
	Resource gres = rd.getres();
	if(gres == null) {
	    set("none", new BufferedImage[0]);
	    return;
	}
	String res = gres.name;
	List<BufferedImage> parts = new ArrayList<>();
	StringBuilder sg = new StringBuilder(res);

	if(res.startsWith("gfx/terobjs/plants/") && part("plant")) {
	    int max = 0;
	    for(FastMesh.MeshRes l : gres.layers(FastMesh.MeshRes.class))
		max = Math.max(max, l.id / 10);
	    int st = stage(rd);
	    if((st >= 0) && (max > 0)) {
		st = Math.min(st, max);
		sg.append("|p").append(st).append('/').append(max);
		parts.add(text(st + "/" + max, grad((double)st / max)));
	    }
	} else if((res.startsWith("gfx/terobjs/trees/") || res.startsWith("gfx/terobjs/bushes/")) && !isfelled(res)) {
	    boolean tree = res.startsWith("gfx/terobjs/trees/");
	    int scale = treescale(rd);
	    int growth = -1;
	    if(scale >= 0) {
		growth = tree ? (int)((100.0 / (100 - TREE_START)) * (scale - TREE_START))
		    : (int)((100.0 / (100 - BUSH_START)) * (scale - BUSH_START));
	    }
	    if(part("tree") && (growth >= 0) && (growth < 100)) {
		sg.append("|g").append(growth);
		parts.add(text(growth + "%", grad(growth / 100.0)));
	    }
	    if(part("treeparts") && ((growth < 0) || (growth >= 100))) {
		Map<String, String> data = contents.get(res);
		if(data != null) {
		    Message m = rd.sdt.clone();
		    int flags = m.eom() ? 0 : m.uint8();
		    boolean seed = (flags & 1) != 1, leaf = (flags & 2) != 2;
		    String[][] want = {{"Seed", seed ? "1" : null}, {"Leaf", leaf ? "1" : null}, {"Bark", "1"}, {"Bough", "1"}};
		    List<BufferedImage> ic = new ArrayList<>();
		    for(String[] w : want) {
			if(w[1] == null)
			    continue;
			BufferedImage img = icon(data.get(w[0]), false);
			if(data.get(w[0]) != null) {
			    sg.append('|').append(w[0]).append((img != null) ? "+" : "?");
			    if(img != null)
				ic.add(img);
			}
		    }
		    if(!ic.isEmpty())
			parts.add(ItemInfo.catimgs(1, ic.toArray(new BufferedImage[0])));
		}
	    }
	} else if(res.startsWith("gfx/terobjs/barrel") && part("barrel")) {
	    String what = null;
	    for(Gob.Overlay ol : new ArrayList<>(gob.ols)) {
		if((ol.spr != null) && (ol.spr.res != null) && ol.spr.res.name.startsWith("gfx/terobjs/barrel-")) {
		    String n = ol.spr.res.name;
		    n = n.substring(n.lastIndexOf('-') + 1);
		    what = n.isEmpty() ? n : (Character.toUpperCase(n.charAt(0)) + n.substring(1));
		    break;
		}
	    }
	    if(what != null) {
		sg.append("|b").append(what);
		parts.add(text(what, BARREL_COL));
	    }
	} else if(part("needs") && (res.equals("gfx/terobjs/chickencoop") || res.equals("gfx/terobjs/trough") || res.equals("gfx/terobjs/gardenpot"))) {
	    Map<String, String> data = contents.get(res);
	    Message m = rd.sdt.clone();
	    int f = m.eom() ? 0 : m.uint8();
	    List<String> missing = new ArrayList<>();
	    if(res.endsWith("chickencoop")) {
		if((f & 2) == 0) missing.add("Food");
		if((f & 1) == 0) missing.add("Water");
	    } else if(res.endsWith("trough")) {
		if((f & 1) == 0) missing.add("Food");
	    } else {
		int nol = 0;
		for(Gob.Overlay ol : new ArrayList<>(gob.ols)) {
		    if(ol.id > 0)
			nol++;
		}
		boolean water = (f & 1) != 0, soil = (f & 2) != 0;
		if(!water) missing.add("Water");
		if(!soil) missing.add("Soil");
		if(nol > 1) missing.add("Flower");
		if(water && soil && (nol == 0)) missing.add("NotPlanted");
	    }
	    List<BufferedImage> ic = new ArrayList<>();
	    boolean big = !res.endsWith("gardenpot");
	    for(String k : missing) {
		BufferedImage img = icon(data.get(k), big);
		sg.append('|').append(k).append((img != null) ? "+" : "?");
		if(img != null)
		    ic.add(img);
	    }
	    if(!ic.isEmpty())
		parts.add(ItemInfo.catimgs(1, ic.toArray(new BufferedImage[0])));
	}

	if(part("timer") && (windowof(res) != null)) {
	    TimerData td;
	    synchronized(timers) {
		td = timers.get(gob.id);
	    }
	    Message sm = rd.sdt.clone();
	    int sdt = sm.eom() ? 0 : sm.uint8();
	    if((td != null) && lit(res, sdt)) {
		/* a stack furnace that is lit but not hot with ore in it burns twice as long */
		boolean cold = STACKF.equals(res) && ((sdt & 0b10) != 0) && ((sdt & 0b1_0000) == 0);
		int v = td.value(cold);
		if(v > 0) {
		    String ts = timefmt(v);
		    sg.append("|T").append(ts);
		    parts.add(text(ts, new Color(255, 224, 160)));
		}
	    }
	}
	if(part("quality")) {
	    Integer q;
	    synchronized(quality) {
		q = quality.get(gob.id);
	    }
	    if((q != null) && (System.getProperty("haven.dbgnotice") != null) && !dbgseen.contains(gob.id)) {
		dbgseen.add(gob.id);
		System.err.println("objinfo: gob " + gob.id + " (" + res + ") has quality " + q + ", label built");
	    }
	    if((q != null) && (q > 0)) {
		sg.append("|q").append(q);
		parts.add(text("Q" + q, new Color(235, 252, 255)));
	    }
	}
	if(part("taken")) {
	    Integer t;
	    synchronized(taken) {
		t = taken.get(gob.id);
	    }
	    if(t != null) {
		int left = 100 - t;
		sg.append("|t").append(left);
		parts.add(text(left + "%", grad(left / 100.0)));
	    }
	}
	if(res.startsWith("gfx/terobjs/cheeserack")) {
	    /* The stage of each tray, over its own shelf (as KamiClient). */
	    boolean on = part("contents");
	    for(Gob.Overlay ol : new ArrayList<>(gob.ols)) {
		Sprite tray = traysprite(ol);
		if((tray == null) || (tray.res == null) || !tray.res.name.startsWith("gfx/terobjs/items/cheesetray-"))
		    continue;
		String t = tray.res.name.substring(tray.res.name.lastIndexOf('-') + 1);
		t = t.isEmpty() ? t : (Character.toUpperCase(t.charAt(0)) + t.substring(1));
		tray.label2d = (on && !t.isEmpty()) ? label(t) : null;
	    }
	} else if(part("contents")) {
	    if(res.startsWith("gfx/terobjs/iconsign")) {
		Message m = rd.sdt.clone();
		if(!m.eom()) {
		    int id = m.uint16() & ~0x8000;
		    try {
			Resource ires = gob.context(Session.class).getres(id).get();
			Resource.Tooltip tt = ires.layer(Resource.tooltip);
			String what = (tt != null) ? tt.t : ires.name.substring(ires.name.lastIndexOf('/') + 1);
			sg.append("|s").append(what);
			parts.add(text(what, BARREL_COL));
		    } catch(Loading l) {
			pending = true;
		    }
		}
	    }
	}

	common(parts, sg);
	set(sg.toString(), parts.toArray(new BufferedImage[0]));
    }

    /* The item sprite held in an equipment-like overlay (a tray on a rack). */
    private static Sprite traysprite(Gob.Overlay ol) {
	return(HlUtil.equipped(ol));
    }

    /* A tame animal wearing its fleece (a model part named "...-fleece",
     * as KamiClient reads it) can be sheared. */
    private static final String[] tame = {"/sheep/", "/goat/", "/cattle/", "/pig/", "/horse/"};
    private static boolean shearable(Composite c) {
	String base = c.baseres.name;
	if(!base.startsWith("gfx/kritter/") || !HlUtil.contains(base, tame) || base.contains("/aurochs"))
	    return(false);
	for(Composited.MD md : new ArrayList<>(c.comp.cmod)) {
	    Resource r = md.mod.get();
	    if((r != null) && r.name.contains("-fleece"))
		return(true);
	}
	return(false);
    }

    private static boolean isfelled(String res) {
	return(res.contains("log") || res.contains("stump") || res.contains("trunk") || res.contains("fall"));
    }

    public void draw(GOut g, Pipe state) {
	Tex t = tex;
	if(!enabled || (t == null))
	    return;
	Coord3f sc = Homo3D.obj2view(pos, state, Area.sized(g.sz()));
	if(sc == null)
	    return;
	drawlabel(g, t, Coord.of((int)sc.x, (int)sc.y));
    }

    /* A label on a dark backing, standing on c. */
    public static void drawlabel(GOut g, Tex t, Coord c) {
	if(c.isect(Coord.z, g.sz())) {
	    g.chcolor(BG);
	    g.frect(c.sub(t.sz().x / 2 + UI.scale(2), t.sz().y + UI.scale(1)), t.sz().add(UI.scale(4), UI.scale(2)));
	    g.chcolor();
	    g.aimage(t, c, 0.5, 1.0);
	}
    }

    /* The labels of cheese stages, made once each. */
    private static final Map<String, Tex> labels = new HashMap<>();
    private static Tex label(String str) {
	synchronized(labels) {
	    return(labels.computeIfAbsent(str, k -> new TexI(text(k, BARREL_COL))));
	}
    }

    public void dispose() {
	if(tex != null) {
	    tex.dispose();
	    tex = null;
	}
	sig = null;
    }
}
