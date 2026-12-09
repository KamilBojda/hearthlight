package haven;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.function.BooleanSupplier;

/* Hearthlight's own commands (those of the palette's marked for it) as
 * buttons in the game's action menu, in a "Hearthlight" folder with a folder per kind, so that
 * they can be put on the hotbars like the game's actions. A hotbar keeps
 * them on the server as a text slot ("pag:paginae/hl/..."), so they follow
 * the character.
 *
 * The game's menu buttons are resources (an icon, and an action layer with
 * the name and the folder); these are made here, in memory, from
 * Hearthlight's icons, and served from the local resource pool. */
public class HlMenu {
    public static final String ROOT = "paginae/hl";
    private static final int VER = 1;
    private static final Map<String, byte[]> made = new HashMap<>();
    private static boolean installed = false;

    /* Where a command goes, by its kind. */
    static String folder(HlPalette.Command c) {
	if(c.folder != null)
	    return(c.folder);
	switch(c.kind) {
	case "Window": return("Windows");
	case "Toggle": case "Overlay": return("Switches");
	case "Combat": return("Combat");
	case "Session": return("Session");
	default: return("Actions");
	}
    }

    private static final Map<String, String> foldericons = new HashMap<>();
    static {
	foldericons.put("Windows", "window");
	foldericons.put("Switches", "check");
	foldericons.put("Actions", "hand");
	foldericons.put("Combat", "sword");
	foldericons.put("Mining", "ore");
	foldericons.put("Session", "chr");
    }

    /* "Refill all drinks" -> "refill-all-drinks" */
    static String slug(String name) {
	String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
	return(s.isEmpty() ? "x" : s);
    }

    static String resname(HlPalette.Command c) {return(ROOT + "/" + slug(c.name));}
    static String foldername(String folder) {return(ROOT + "/f/" + slug(folder));}

    public static boolean ours(String resname) {
	return(resname.equals(ROOT) || resname.startsWith(ROOT + "/"));
    }

    /* ---- the resources ---- */

    private static final byte[] SIG = "Haven Resource 1".getBytes(Utils.ascii);

    private static void layer(MessageBuf out, String name, byte[] data) {
	out.addstring(name);
	out.addint32(data.length);
	out.addbytes(data);
    }

    /* A menu button: its icon, name, folder and a line of description. */
    static byte[] resource(String name, String parent, String icon, String desc, boolean folder) {
	MessageBuf out = new MessageBuf();
	out.addbytes(SIG);
	out.adduint16(VER);
	/* image: old format, z 0, no flags, id -1, no offset, then a PNG */
	MessageBuf img = new MessageBuf();
	img.adduint8(0); img.addint8((byte)0);
	img.addint16((short)0);
	img.adduint8(0);
	img.addint16((short)-1);
	img.addint16((short)0); img.addint16((short)0);
	img.addbytes(png(icon, folder));
	layer(out, "image", img.fin());
	MessageBuf act = new MessageBuf();
	act.addstring((parent == null) ? "" : parent);
	act.adduint16(VER);
	act.addstring(name);
	act.addstring("");	/* skill needed */
	act.adduint16(0);	/* hotkey */
	act.adduint16(0);	/* no server action */
	layer(out, "action", act.fin());
	if(desc != null)
	    layer(out, "pagina", desc.getBytes(Utils.utf8));
	return(out.fin());
    }

    private static byte[] png(String icon, boolean folder) {
	int s = 32;
	BufferedImage img = TexI.mkbuf(Coord.of(s, s));
	Graphics2D g = img.createGraphics();
	g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	g.setColor(folder ? HlTheme.bg : HlTheme.bg2);
	g.fillRoundRect(1, 1, s - 2, s - 2, 8, 8);
	g.setColor(folder ? HlTheme.accent : HlTheme.edge);
	g.drawRoundRect(1, 1, s - 3, s - 3, 8, 8);
	g.drawImage(HlIcons.image(icon, 22, folder ? HlTheme.accent : HlTheme.hot), 5, 5, null);
	g.dispose();
	try {
	    ByteArrayOutputStream buf = new ByteArrayOutputStream();
	    javax.imageio.ImageIO.write(img, "png", buf);
	    return(buf.toByteArray());
	} catch(IOException e) {
	    throw(new RuntimeException(e));
	}
    }

    private static class Source implements Resource.ResSource {
	public InputStream get(String name) throws IOException {
	    byte[] d;
	    synchronized(made) {
		d = made.get(name);
	    }
	    if(d == null)
		throw(new FileNotFoundException(name));
	    return(new ByteArrayInputStream(d));
	}
	public String toString() {return("Hearthlight menu");}
    }

    /* Make the resources of all the commands, once. */
    private static void install(List<HlPalette.Command> cmds) {
	synchronized(made) {
	    if(!installed) {
		made.put(ROOT, resource("Hearthlight", null, "tools", "Hearthlight's own actions, switches and windows. Drag them to a hotbar.", true));
		for(Map.Entry<String, String> f : foldericons.entrySet())
		    made.put(foldername(f.getKey()), resource(f.getKey(), ROOT, f.getValue(), null, true));
		installed = true;
		Resource.local().add(new Source());
	    }
	    for(HlPalette.Command c : cmds) {
		String rn = resname(c);
		if(!made.containsKey(rn)) {
		    String f = folder(c);
		    if(!foldericons.containsKey(f))
			f = "Actions";
		    made.put(rn, resource(c.name, foldername(f), c.icon, null, false));
		}
	    }
	}
    }

    /* ---- the buttons ---- */

    public static class Pag extends MenuGrid.Pagina {
	public final HlPalette.Command cmd;
	private MenuGrid.PagButton btn = null;

	Pag(MenuGrid scm, Resource.Named res, HlPalette.Command cmd) {
	    super(scm, res, res);
	    this.cmd = cmd;
	}

	public MenuGrid.PagButton button() {
	    if(btn == null)
		btn = new Button(this);
	    return(btn);
	}
    }

    static class Button extends MenuGrid.PagButton {
	final HlPalette.Command cmd;

	Button(Pag pag) {
	    super(pag);
	    this.cmd = pag.cmd;
	}

	public void use(MenuGrid.Interaction iact) {
	    cmd.run.run();
	}

	public void draw(GOut g, GSprite spr) {
	    super.draw(g, spr);
	    BooleanSupplier on = cmd.on;
	    if((on != null) && on.getAsBoolean()) {
		/* a switch that is on */
		g.chcolor(HlTheme.accent);
		Coord sz = spr.sz();
		g.rect(Coord.z, sz);
		g.rect(Coord.of(1, 1), sz.sub(2, 2));
		g.chcolor();
	    }
	}
    }

    /* Add the commands to a new menu (each login has its own). */
    public static void register(MenuGrid menu, List<HlPalette.Command> cmds) {
	install(cmds);
	Resource.Pool pool = Resource.local();
	List<MenuGrid.Pagina> add = new ArrayList<>();
	Set<String> used = new HashSet<>();
	for(HlPalette.Command c : cmds) {
	    if(!c.menu || !c.shown.getAsBoolean())
		continue;	/* not chosen for the menu, or e.g. an experimental feature that is off */
	    Resource.Named rn = pool.load(resname(c), VER);
	    Pag p = new Pag(menu, rn, c);
	    menu.putpag(rn, p);
	    add.add(p);
	    used.add(foldericons.containsKey(folder(c)) ? folder(c) : "Actions");
	}
	if(add.isEmpty())
	    return;
	/* only folders with buttons in them: an empty one would ask the server */
	add.add(menu.paginafor(pool.load(ROOT, VER)));
	for(String f : used)
	    add.add(menu.paginafor(pool.load(foldername(f), VER)));
	synchronized(menu.paginae) {
	    menu.paginae.addAll(add);
	}
	menu.relayout();
    }

    /* A hotbar slot holding "pag:paginae/hl/...". */
    public static MenuGrid.Pagina fromslot(MenuGrid menu, String data) {
	if((menu == null) || !data.startsWith("pag:"))
	    return(null);
	String rn = data.substring(4);
	if(!ours(rn))
	    return(null);
	/* only a button that is there: another would ask the server */
	MenuGrid.Pagina p = menu.paginafor(Resource.local().load(rn, VER), null);
	return((p instanceof Pag) ? p : null);
    }

    /* The menu button of a palette command, to drag it to a hotbar. */
    public static MenuGrid.Pagina of(MenuGrid menu, HlPalette.Command c) {
	if(menu == null)
	    return(null);
	MenuGrid.Pagina p = menu.paginafor(Resource.local().load(resname(c), VER), null);
	return((p instanceof Pag) ? p : null);
    }
}
