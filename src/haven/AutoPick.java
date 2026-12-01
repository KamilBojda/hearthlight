package haven;

import java.awt.Color;
import java.util.*;

/* "Auto-pick": walks to and picks up the herbs, small animals, gems and
 * arrows lying around the player (inside a radius), always the nearest one
 * from where the player is now, the way Shift+right-clicking each one
 * would. Optionally skips what has its minimap icon switched off, and
 * skips an object it cannot get to. */
public class AutoPick {
    public static final String NAME = "Auto-pick";
    public static final String[] kinds = {"herbs", "critters", "gems", "arrows"};
    public static final String[] kindnames = {"Herbs and mussels", "Small animals", "Gems", "Arrows"};
    private static final Map<String, Boolean> kindstate = new HashMap<>();
    public static volatile double radius = Utils.getprefd("autopick-radius", 5.0);
    public static volatile boolean onlyicons = Utils.getprefb("autopick-icons", true);
    private static Job job = null;

    static {
	for(String k : kinds)
	    kindstate.put(k, Utils.getprefb("autopick-" + k, true));
    }

    public static boolean kind(String k) {
	synchronized(kindstate) {
	    return(kindstate.getOrDefault(k, true));
	}
    }

    public static void kind(String k, boolean v) {
	synchronized(kindstate) {
	    kindstate.put(k, v);
	}
	Utils.setprefb("autopick-" + k, v);
    }

    public static void radius(double v) {
	radius = Utils.clip(v, 1, 20);
	Utils.setprefd("autopick-radius", radius);
    }

    public static void onlyicons(boolean v) {
	onlyicons = v;
	Utils.setprefb("autopick-icons", v);
    }

    /* Which kind of pick-up object this is (an index into kinds), or -1. */
    private static int kindof(String name) {
	if(name.startsWith("gfx/terobjs/herbs/") || name.contains("/precioussnowflake"))
	    return(0);
	if(name.endsWith("/gems/gemstone"))
	    return(2);
	if(name.equals("gfx/terobjs/items/arrow"))
	    return(3);
	if((name.startsWith("gfx/kritter/") || name.contains("/terobjs/items/")) && HlUtil.contains(name, HlUtil.critters))
	    return(1);
	return(-1);
    }

    private static boolean wanted(GameUI gui, Gob g) {
	String nm = HlUtil.resname(g);
	if(nm == null)
	    return(false);
	int k = kindof(nm);
	if((k < 0) || !kind(kinds[k]))
	    return(false);
	return(!onlyicons || onradar(gui, g));
    }

    /* Whether the object's icon is shown on the minimap; objects without an icon count as shown. */
    private static boolean onradar(GameUI gui, Gob g) {
	GobIcon icon = g.getattr(GobIcon.class);
	if((icon == null) || (gui.iconconf == null))
	    return(true);
	try {
	    GobIcon.Setting s = gui.iconconf.get(icon.icon());
	    return((s == null) || s.show);
	} catch(Loading l) {
	    return(true);
	}
    }

    private static class Job {
	final GameUI gui;
	final Set<Long> skip = new HashSet<>();
	Gob cur = null;
	double t = 0, still = 0;
	Coord2d lastpos = null;
	int done = 0, skipped = 0;

	Job(GameUI gui) {
	    this.gui = gui;
	}

	void finish(String msg) {
	    job = null;
	    HlTasks.end(NAME);
	    gui.ui.msg(msg, Color.WHITE, null);
	}

	/* The nearest wanted object from where the player is now. */
	Gob next() {
	    for(Gob g : HlUtil.near(gui, radius)) {
		if(!skip.contains(g.id) && wanted(gui, g))
		    return(g);
	    }
	    return(null);
	}

	void tick() {
	    double now = Utils.rtime();
	    try {
		step(now);
	    } catch(Loading l) {
	    }
	}

	void step(double now) {
	    OCache oc = gui.ui.sess.glob.oc;
	    Gob pl = gui.map.player();
	    if(pl == null)
		return;
	    if(cur != null) {
		/* Done once the object is gone from the world. */
		if(oc.getgob(cur.id) == null) {
		    done++;
		    cur = null;
		} else {
		    FlowerMenu fm = HlUtil.flower(gui.ui.root);
		    if((fm != null) && HlUtil.choose(fm, "pick", "take"))
			return;
		    /* Skip it once the player has stood still for a while
		     * without getting it: something is in the way. */
		    if((lastpos == null) || (pl.rc.dist(lastpos) > 0.5)) {
			lastpos = pl.rc;
			still = now;
		    }
		    if(((now - still) > 2.5) || ((now - t) > 20)) {
			skip.add(cur.id);
			skipped++;
			cur = null;
		    }
		    return;
		}
	    }
	    cur = next();
	    if(cur == null) {
		finish(String.format("Auto-pick: picked up %d%s.", done, (skipped > 0) ? (", skipped " + skipped) : ""));
		return;
	    }
	    HlTasks.status(done + " picked");
	    HlUtil.rclick(gui, cur, UI.MOD_SHIFT);
	    t = now;
	    still = now;
	    lastpos = pl.rc;
	}
    }

    public static void run(GameUI gui) {
	if(job != null) {
	    job.finish("Auto-pick: stopped.");
	    return;
	}
	Job j = new Job(gui);
	if(j.next() == null) {
	    gui.ui.msg("Auto-pick: nothing to pick up within " + String.format("%.1f", radius) + " tiles.", Color.WHITE, null);
	    return;
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.finish("Auto-pick: stopped.");}))
	    return;
	job = j;
    }

    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }
}
