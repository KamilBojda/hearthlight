package haven;

import java.awt.Color;
import java.util.*;

/* "Light fire": drinks until the stamina is full, crafts the "Light fire"
 * recipe and, as soon as the lit item is on the cursor, uses it on the
 * closest lightable object (fireplace, furnace, kiln, ...). */
public class LightFire {
    public static final String NAME = "Light fire";
    public static final String deftargets = "pow,fireplace,furnace,kiln,smokeshed,smelter,oven";
    private static Job job = null;
    private static final double handwait = 0.2;	/* seconds between the item showing up and the click */
    private static volatile String[] tokens = parse(Utils.getpref("ui-lightables", deftargets));
    public static volatile double range = Utils.getprefd("ui-lightrange", 2.0);

    private static String[] parse(String list) {
	List<String> ret = new ArrayList<>();
	for(String s : list.split(",")) {
	    s = s.trim().toLowerCase();
	    if(!s.isEmpty())
		ret.add(s);
	}
	return(ret.toArray(new String[0]));
    }

    public static String targets() {
	return(Utils.getpref("ui-lightables", deftargets));
    }

    public static void targets(String list) {
	Utils.setpref("ui-lightables", list);
	tokens = parse(list);
    }

    public static void range(double tiles) {
	range = Utils.clip(tiles, 0.5, 10);
	Utils.setprefd("ui-lightrange", range);
    }

    private static boolean lightable(Gob g) {
	String nm = HlUtil.resname(g);
	if((nm == null) || !nm.startsWith("gfx/terobjs/"))
	    return(false);
	String rest = nm.substring("gfx/terobjs/".length()).toLowerCase();
	for(String t : tokens) {
	    if(rest.contains(t))
		return(true);
	}
	return(false);
    }

    /* The closest lightable object within range of the player. */
    private static Gob nearest(GameUI gui) {
	for(Gob g : HlUtil.near(gui, range)) {
	    if(lightable(g))
		return(g);
	}
	return(null);
    }

    private static class Job {
	final GameUI gui;
	int stage = 0;
	double t = 0;
	int drinks = 0;
	boolean sawprog = false, sent = false;
	double handat = 0;
	MenuGrid.Pagina light;

	Job(GameUI gui) {
	    this.gui = gui;
	}

	void finish(String msg) {
	    job = null;
	    HlTasks.end(NAME);
	    gui.ui.msg(msg, Color.WHITE, null);
	}

	void fail(String msg) {
	    job = null;
	    HlTasks.end(NAME);
	    gui.error("Light fire: " + msg);
	}

	void tick() {
	    double now = Utils.rtime();
	    try {
		step(now);
	    } catch(Loading l) {
	    }
	}

	/* The open crafting panel of the recipe, if it is the one open. */
	boolean recipeopen() {
	    Makewindow mk = gui.makewindow();
	    try {
		return((mk != null) && mk.rcpnm.equalsIgnoreCase(light.button().name()));
	    } catch(Loading l) {
		return(false);
	    }
	}

	void step(double now) {
	    switch(stage) {
	    case 0:
		if(nearest(gui) == null) {
		    fail("no lightable object within " + String.format("%.1f", range) + " tiles.");
		    return;
		}
		light = HlUtil.paginabyname(gui, "Light fire");
		if(light == null) {
		    fail("the \"Light fire\" recipe was not found.");
		    return;
		}
		stage = 1;
		sent = false;
		t = now;
		break;
	    case 1:	/* drink until the stamina is full */
		HlTasks.status("drinking");
		if(!sent) {
		    if(gui.meterfill("/stam") >= 0.99) {
			stage = 2;
			sent = false;
			t = now;
			return;
		    }
		    if(drinks >= 8) {
			fail("could not fill the stamina.");
			return;
		    }
		    gui.wdgmsg("act", "drink");
		    drinks++;
		    sent = true;
		    sawprog = false;
		    t = now;
		} else if(!sawprog) {
		    if(gui.prog != null)
			sawprog = true;
		    else if(now - t > 1.5)
			sent = false;
		} else if((gui.prog == null) && (now - t > 0.5)) {
		    sent = false;
		} else if(gui.prog != null) {
		    t = now;
		}
		break;
	    case 2: {	/* open the recipe and craft it */
		HlTasks.status("crafting");
		if(recipeopen()) {
		    if(now - t > 0.7) {
			for(Makewindow.Input in : gui.makewindow().inputs) {
			    if(in.missing()) {
				fail("missing ingredients for the recipe.");
				return;
			    }
			}
			gui.makewindow().wdgmsg("make", 0);
			stage = 3;
			sawprog = false;
			t = now;
		    }
		} else if(!sent) {
		    light.button().use(new MenuGrid.Interaction(1, 0));
		    sent = true;
		    t = now;
		} else if(now - t > 4) {
		    fail("the crafting panel did not open.");
		}
		break;
	    }
	    case 3:	/* crafting */
		if(!sawprog) {
		    if(gui.prog != null) {
			sawprog = true;
			t = now;
		    } else if(now - t > 2.5) {
			fail("crafting did not start (missing ingredients?).");
		    }
		} else if(gui.prog != null) {
		    t = now;
		} else if(now - t > 0.3) {
		    stage = 4;
		    t = now;
		}
		break;
	    case 4:	/* wait for the lit item on the cursor */
		HlTasks.status("lighting");
		if(!gui.hand.isEmpty()) {
		    if(handat == 0)
			handat = now;
		    if(now - handat >= handwait) {
			stage = 5;
			sent = false;
			t = now;
		    }
		} else if(now - t > 4) {
		    fail("no lit item appeared on the cursor.");
		}
		break;
	    case 5: {
		Gob g = nearest(gui);
		if(g == null) {
		    fail("no lightable object within " + String.format("%.1f", range) + " tiles.");
		    return;
		}
		if(!sent) {
		    HlUtil.rclick(gui, g, 0);
		    sent = true;
		    t = now;
		} else {
		    FlowerMenu fm = HlUtil.flower(gui.ui.root);
		    if(fm != null) {
			if(HlUtil.choose(fm, "light", "ignite", "kindle")) {
			    finish("Light fire: done.");
			    return;
			}
			if(now - t > 1.0) {
			    fm.choose(null);
			    fail("the object offered no \"Light\" option.");
			}
		    } else if(now - t > 1.2) {
			/* the item is still held: use it on the object */
			if(!gui.hand.isEmpty())
			    HlUtil.itemact(gui, g);
			finish("Light fire: done.");
		    }
		}
		break;
	    }
	    }
	}
    }

    public static void run(GameUI gui) {
	if(job != null) {
	    job.finish("Light fire: stopped.");
	    return;
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.finish("Light fire: stopped.");}))
	    return;
	job = new Job(gui);
    }

    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }
}
