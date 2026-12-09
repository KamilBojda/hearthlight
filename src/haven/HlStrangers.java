package haven;

import java.awt.Color;
import java.util.*;

/* A warning when a player you do not know comes into view: a line in the
 * System chat with how far and which way, and a bell. Known are the
 * players in your kin list and of your village (the game marks both on
 * the object) and your party; kin in the red group, your enemies, are
 * warned about by name. Someone is warned about once, and again only
 * after being out of sight for a while. The warning waits a moment after
 * a player appears, since the marks may arrive a little after the player
 * does. */
public class HlStrangers {
    public static volatile boolean on = Utils.getprefb("hl-strangers", true);
    public static volatile boolean sound = Utils.getprefb("hl-strangers-sound", true);
    public static void on(boolean v) {on = v; Utils.setprefb("hl-strangers", v);}
    public static void sound(boolean v) {sound = v; Utils.setprefb("hl-strangers-sound", v);}

    private static final double grace = 1.0;	/* seconds in view before a warning */
    private static final double forget = 120;	/* seconds out of view before warning again */
    private static final String[] dirs = {"east", "north-east", "north", "north-west", "west", "south-west", "south", "south-east"};

    private static class Seen {
	double first, last;
	boolean warned;
	Seen(double now) {first = last = now;}
    }

    private static final Map<Long, Seen> seen = new HashMap<>();
    private static Object sess = null;
    private static double lastrun = 0;
    private static Resource bell = null;

    static boolean player(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	return((d instanceof Composite) && "gfx/borka/body".equals(((Composite)d).baseres.name));
    }

    /* "23 tiles north-east" of the player at from. */
    static String where(Coord2d from, Coord2d to) {
	Coord2d d = to.sub(from);
	int tiles = (int)Math.round(Math.hypot(d.x, d.y) / MCache.tilesz.x);
	/* the map has north up and y growing southwards */
	double a = Math.atan2(-d.y, d.x);
	int i = (int)Math.round(a / (Math.PI / 4));
	return(tiles + ((tiles == 1) ? " tile " : " tiles ") + dirs[Math.floorMod(i, 8)]);
    }

    public static void tick(GameUI gui) {
	if(!on)
	    return;
	double now = Utils.rtime();
	if(now - lastrun < 0.25)
	    return;
	lastrun = now;
	if(gui.ui.sess != sess) {
	    sess = gui.ui.sess;
	    seen.clear();
	}
	MapView mv = gui.map;
	Gob me = (mv == null) ? null : mv.player();
	if(me == null)
	    return;
	Set<Long> party = new HashSet<>(gui.ui.sess.glob.party.memb.keySet());
	List<Gob> all = new ArrayList<>();
	OCache oc = gui.ui.sess.glob.oc;
	synchronized(oc) {
	    for(Gob g : oc)
		all.add(g);
	}
	List<String> warn = new ArrayList<>();
	for(Gob g : all) {
	    if((g.id == mv.plgob) || party.contains(g.id))
		continue;
	    try {
		if(!player(g))
		    continue;
	    } catch(Loading l) {
		continue;
	    }
	    Seen s = seen.get(g.id);
	    if((s == null) || (now - s.last > forget))
		seen.put(g.id, s = new Seen(now));
	    s.last = now;
	    boolean enemy = HlUtil.enemy(g);
	    if(!enemy && (HlUtil.kin(g) || HlUtil.villager(g))) {
		s.warned = true;	/* known: nothing to say */
		continue;
	    }
	    if(!s.warned && (now - s.first >= grace)) {
		s.warned = true;
		String nm = HlUtil.kinname(g);
		warn.add((enemy ? ("Enemy " + ((nm != null) ? nm : "player")) : "Unknown player") + " spotted, " + where(me.rc, g.rc) + ".");
	    }
	}
	seen.values().removeIf(s -> now - s.last > forget);
	if(warn.isEmpty())
	    return;
	for(String w : warn)
	    gui.syslog.append(w, new Color(255, 120, 90));
	if(sound) {
	    try {
		if(bell == null)
		    bell = Resource.local().loadwait("sfx/hud/mmap/bell3");
		gui.ui.sfx(bell);
	    } catch(RuntimeException e) {
	    }
	}
    }
}
