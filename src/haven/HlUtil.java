package haven;

import java.util.*;

/* Small helpers shared by the client's tools. */
public class HlUtil {
    /* The action with the given resource name, e.g. "paginae/act/atk". */
    public static MenuGrid.Pagina pagina(GameUI gui, String res) {
	if((gui.menu == null) || (res == null) || res.isEmpty())
	    return(null);
	synchronized(gui.menu.paginae) {
	    for(MenuGrid.Pagina p : gui.menu.paginae) {
		try {
		    if(res.equals(p.res().name))
			return(p);
		} catch(Loading l) {
		}
	    }
	}
	return(null);
    }

    /* The action with the given name as shown in the menu, e.g. "Light fire". */
    public static MenuGrid.Pagina paginabyname(GameUI gui, String name) {
	if(gui.menu == null)
	    return(null);
	synchronized(gui.menu.paginae) {
	    for(MenuGrid.Pagina p : gui.menu.paginae) {
		try {
		    if(p.button().name().equalsIgnoreCase(name))
			return(p);
		} catch(Loading l) {
		}
	    }
	}
	return(null);
    }

    /* The open right-click (petal) menu, if any. */
    public static FlowerMenu flower(Widget w) {
	for(Widget ch = w.child; ch != null; ch = ch.next) {
	    if(ch instanceof FlowerMenu)
		return((FlowerMenu)ch);
	    FlowerMenu r = flower(ch);
	    if(r != null)
		return(r);
	}
	return(null);
    }

    /* Choose the first petal whose name contains one of the words. */
    public static boolean choose(FlowerMenu fm, String... words) {
	for(FlowerMenu.Petal p : fm.opts) {
	    String n = p.name.toLowerCase();
	    for(String w : words) {
		if(n.contains(w)) {
		    fm.choose(p);
		    return(true);
		}
	    }
	}
	return(false);
    }

    /* Where a point on the ground is on the screen. */
    public static Coord screen(GameUI gui, Coord2d p) {
	try {
	    double z = gui.ui.sess.glob.map.getcz(p.x, p.y);
	    Coord3f sc = gui.map.screenxf(new Coord3f((float)p.x, (float)p.y, (float)z));
	    return((sc == null) ? Coord.z : Coord.of((int)sc.x, (int)sc.y));
	} catch(Loading l) {
	    Coord3f sc = gui.map.screenxf(p);
	    return((sc == null) ? Coord.z : Coord.of((int)sc.x, (int)sc.y));
	}
    }

    /* Right-click an object, as the mouse would; mods as in UI.MOD_*. */
    public static void rclick(GameUI gui, Gob g, int mods) {
	FlowerMenu.nopick();
	Coord2d rc = g.rc;
	gui.map.wdgmsg("click", screen(gui, rc), rc.floor(OCache.posres), 3, mods, 0, (int)g.id, rc.floor(OCache.posres), 0, -1);
    }

    /* Use the held item on an object. */
    public static void itemact(GameUI gui, Gob g) {
	Coord2d rc = g.rc;
	gui.map.wdgmsg("itemact", screen(gui, rc), rc.floor(OCache.posres), 0, 0, (int)g.id, rc.floor(OCache.posres), 0, -1);
    }

    /* All objects within a number of tiles of the player, nearest first. */
    public static List<Gob> near(GameUI gui, double tiles) {
	List<Gob> ret = new ArrayList<>();
	if(gui.map == null)
	    return(ret);
	Gob pl = gui.map.player();
	if(pl == null)
	    return(ret);
	double max = tiles * MCache.tilesz.x;
	OCache oc = gui.ui.sess.glob.oc;
	synchronized(oc) {
	    for(Gob g : oc) {
		if((g != pl) && (g.rc.dist(pl.rc) <= max))
		    ret.add(g);
	    }
	}
	ret.sort(Comparator.comparingDouble(g -> g.rc.dist(pl.rc)));
	return(ret);
    }

    /* A field of an object by name, public or not, from its class or one
     * it extends (game code from resources keeps some private), or null. */
    /* The cursor the game set, or null for the plain arrow. Waits (null)
     * while its resource loads. */
    public static String cursor(GameUI gui) {
	for(Widget w : new Widget[] {gui.ui.root, gui, gui.map}) {
	    if((w == null) || (w.cursor == null))
		continue;
	    try {
		String nm = w.cursor.get().name;
		if(!nm.equals("gfx/hud/curs/arw"))
		    return(nm);
	    } catch(Loading l) {
		return("loading");
	    }
	}
	return(null);
    }

    /* Nothing in the hand and the plain cursor: clicks on items take them.
     * With another cursor (a feast's "eat", "study", ...) the same click
     * would use that on the item instead, so tasks that click items wait
     * for this. Says why not on the screen when "what" is given. */
    public static boolean plainhand(GameUI gui, String what) {
	String err = null;
	if(!gui.hand.isEmpty())
	    err = "Put down the item in your hand before " + what + ".";
	else if(cursor(gui) != null)
	    err = "Cancel the special cursor (right-click) before " + what + ".";
	if((err != null) && (what != null))
	    gui.error(err);
	return(err == null);
    }

    public static Object fieldval(Object obj, String name) {
	for(Class<?> cl = obj.getClass(); cl != null; cl = cl.getSuperclass()) {
	    try {
		java.lang.reflect.Field f = cl.getDeclaredField(name);
		f.setAccessible(true);
		return(f.get(obj));
	    } catch(NoSuchFieldException e) {
	    } catch(ReflectiveOperationException | RuntimeException e) {
		return(null);
	    }
	}
	return(null);
    }

    /* The sprite an equipment overlay (gfx/fx/eq: a tray on a cheese rack,
     * a visitor flag on a gate) holds, or null. */
    public static Sprite equipped(Gob.Overlay ol) {
	Sprite spr = ol.spr;
	if((spr == null) || (spr.res == null) || !spr.res.name.startsWith("gfx/fx/eq"))
	    return(null);
	Object o = fieldval(spr, "espr");
	return((o instanceof Sprite) ? (Sprite)o : null);
    }

    /* The game marks players on their object with attributes made by its
     * own code: one for those in your kin list (with their kin id), one
     * for those of your village. */
    static final String BUDDY = "haven.res.ui.obj.buddy.Buddy";
    static final String VILMATE = "haven.res.ui.obj.buddy_v.Vilmate";

    private static GAttrib attr(Gob g, String cls) {
	synchronized(g) {
	    for(GAttrib a : g.attr.values()) {
		if(a.getClass().getName().equals(cls))
		    return(a);
	    }
	}
	return(null);
    }

    /* Whether a player is in your kin list. */
    public static boolean kin(Gob g) {
	return((g != null) && (attr(g, BUDDY) != null));
    }

    /* Whether a player is of your village. */
    public static boolean villager(Gob g) {
	return((g != null) && (attr(g, VILMATE) != null));
    }

    /* A player's entry in your kin list, or null (not kin, or the list
     * has not come yet). */
    public static BuddyWnd.Buddy buddy(Gob g) {
	GAttrib a = (g == null) ? null : attr(g, BUDDY);
	if(a == null)
	    return(null);
	Object id = fieldval(a, "id");
	if(!(id instanceof Integer))
	    return(null);
	GameUI gui;
	try {
	    gui = g.context(GameUI.class);
	} catch(RuntimeException e) {
	    return(null);
	}
	if((gui == null) || (gui.buddies == null))
	    return(null);
	return(gui.buddies.find((Integer)id));
    }

    /* The name you know a player by (from your kin list), or null. */
    public static String kinname(Gob g) {
	BuddyWnd.Buddy b = buddy(g);
	return(((b != null) && (b.name != null) && !b.name.trim().isEmpty()) ? b.name : null);
    }

    /* The red kin group: those you have marked as enemies. */
    public static final int REDGROUP = 2;

    public static boolean enemy(Gob g) {
	BuddyWnd.Buddy b = buddy(g);
	return((b != null) && (b.group == REDGROUP));
    }

    /* The resource name of an object, or null if it has none or is loading. */
    public static String resname(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	if(d == null)
	    return(null);
	try {
	    Resource r = d.getres();
	    return((r == null) ? null : r.name);
	} catch(Loading l) {
	    return(null);
	}
    }

    /* Small animals that can be picked up by clicking them. */
    public static final String[] critters = {"/bayshrimp", "/bogturtle", "/brimstonebutterfly", "/bullfinch", "/cavecentipede", "/cavemoth",
	"/chicken", "/crab", "/cranefly", "/dragonfly", "/dumbledore", "/earthworm", "/firefly", "/forestlizard", "/forestsnail", "/frog",
	"/grasshopper", "/hedgehog", "/irrbloss", "/items/grub", "/items/hoppedcow", "/items/mandrakespirited", "/jellyfish", "/kritter/tick/tick",
	"/ladybug", "/lobster", "/magpie", "/mallard", "/mole", "/monarchbutterfly", "/moonmoth", "/opiumdragon", "/ptarmigan", "/quail", "/rabbit",
	"/rat/rat", "/rockdove", "/sandflea", "/seagull", "/silkmoth", "/springbumblebee", "/squirrel", "/stagbeetle", "/stalagoomba", "/toad",
	"/waterstrider", "/whirlingsnowflake", "/woodgrouse-f", "/woodworm"};

    public static boolean contains(String name, String[] pats) {
	for(String p : pats) {
	    if(name.contains(p))
		return(true);
	}
	return(false);
    }

    /* How many inventory cells an item covers. Item images are a pixel or
     * two smaller than the cells they cover, so round to the nearest. */
    public static Coord cells(WItem w) {
	return(Coord.of(Math.max(1, (w.sz.x + 2) / Inventory.sqsz.x), Math.max(1, (w.sz.y + 2) / Inventory.sqsz.y)));
    }

    /* Where the player is on the map: the segment and the offset of the
     * session's tiles in it, from the corner minimap. */
    public static MiniMap.Location sessloc(GameUI gui) {
	return((gui.mmap == null) ? null : gui.mmap.sessloc);
    }

    /* The world position of the map marker with this name on the player's
     * map segment: an exact name first, else one that contains it. */
    public static Coord2d markerpos(GameUI gui, String name) {
	MiniMap.Location loc = sessloc(gui);
	if((loc == null) || (name == null) || name.isEmpty() || (gui.mmap == null))
	    return(null);
	MapFile file = gui.mmap.file;
	MapFile.Marker exact = null, part = null;
	file.lock.readLock().lock();
	try {
	    for(MapFile.Marker m : file.markers) {
		if((m.seg != loc.seg.id) || (m.nm == null))
		    continue;
		if(m.nm.equals(name)) {
		    exact = m;
		    break;
		}
		if((part == null) && m.nm.contains(name))
		    part = m;
	    }
	} finally {
	    file.lock.readLock().unlock();
	}
	MapFile.Marker m = (exact != null) ? exact : part;
	if(m == null)
	    return(null);
	return(m.tc.sub(loc.tc).mul(MCache.tilesz).add(MCache.tilesz.div(2)));
    }

    /* Distance in tiles. */
    public static double tiles(Coord2d a, Coord2d b) {
	return(a.dist(b) / MCache.tilesz.x);
    }

    private static final String[] compass = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};

    /* The direction from a to b as on the map, where north is up. */
    public static String compass(Coord2d a, Coord2d b) {
	double ang = Math.atan2(b.y - a.y, b.x - a.x);
	int i = (int)Math.round(ang / (Math.PI / 4));
	return(compass[Utils.floormod(i, 8)]);
    }
}
