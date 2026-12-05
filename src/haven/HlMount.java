package haven;

import java.awt.Color;

/* Mount the nearest tame horse (a mare or stallion with no rider): whistle
 * it over when it is not close, then right-click it and choose
 * "Giddyup!". */
public class HlMount {
    public static final String NAME = "Mount horse";
    private static final double range = 60;	/* tiles */
    private static final double near = 20, close = 15;	/* world units */
    private static Job job = null;

    private static boolean tame(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	if(!(d instanceof Composite))
	    return(false);
	String nm = ((Composite)d).baseres.name;
	if(!nm.startsWith("gfx/kritter/horse/") || !(nm.endsWith("/mare") || nm.endsWith("/stallion")))
	    return(false);
	Composite c = (Composite)d;
	return(!c.hasPose("/dead") && !c.hasPose("/waterdead") && !c.hasPose("/knock"));
    }

    /* Someone rides it: a rider follows the horse it sits on. */
    private static boolean ridden(GameUI gui, Gob horse) {
	OCache oc = gui.ui.sess.glob.oc;
	synchronized(oc) {
	    for(Gob g : oc) {
		Following f = g.getattr(Following.class);
		if((f != null) && (f.tgt == horse.id))
		    return(true);
	    }
	}
	return(false);
    }

    private static Gob nearest(GameUI gui) {
	for(Gob g : HlUtil.near(gui, range)) {
	    try {
		if(tame(g) && !ridden(gui, g))
		    return(g);
	    } catch(Loading l) {
	    }
	}
	return(null);
    }

    private static class Job {
	final GameUI gui;
	final Gob horse;
	int stage = 0;
	double t = Utils.rtime();

	Job(GameUI gui, Gob horse) {
	    this.gui = gui;
	    this.horse = horse;
	}

	void end(String msg, boolean err) {
	    job = null;
	    HlTasks.end(NAME);
	    if(err)
		gui.error("Mount horse: " + msg);
	    else if(msg != null)
		gui.ui.msg(msg, Color.WHITE, null);
	}

	double dist() {
	    Gob pl = gui.map.player();
	    return((pl == null) ? Double.MAX_VALUE : pl.rc.dist(horse.rc));
	}

	void tick() {
	    double now = Utils.rtime();
	    if((gui.map == null) || (gui.ui.sess.glob.oc.getgob(horse.id) == null)) {
		end("the horse is gone.", true);
		return;
	    }
	    switch(stage) {
	    case 0:	/* far: whistle it over */
		if(dist() > near) {
		    HlTasks.status("whistling");
		    Coord mc = horse.rc.floor(OCache.posres);
		    gui.menu.wdgmsg("act", "pose", "whistle", 0, mc, 0, (int)horse.id, mc, 0, -1);
		    stage = 1;
		} else {
		    stage = 2;
		}
		t = now;
		break;
	    case 1:	/* until it comes, for a while */
		if((dist() <= close) || (now - t > 3.0)) {
		    stage = 2;
		    t = now;
		}
		break;
	    case 2:
		HlTasks.status("mounting");
		HlUtil.rclick(gui, horse, 0);
		stage = 3;
		t = now;
		break;
	    case 3: {
		FlowerMenu fm = HlUtil.flower(gui.ui.root);
		if(fm != null) {
		    if(HlUtil.choose(fm, "giddyup")) {
			end(null, false);
		    } else if(now - t > 1.0) {
			fm.choose(null);
			end("the horse offered no \"Giddyup!\".", true);
		    }
		} else if(now - t > 3.0) {
		    end("the horse did not answer (too far?).", true);
		}
		break;
	    }
	    }
	}
    }

    public static void run(GameUI gui) {
	if(job != null) {
	    job.end("stopped.", false);
	    return;
	}
	if(gui.map == null)
	    return;
	Gob pl = gui.map.player();
	if((pl != null) && (pl.getattr(Following.class) != null)) {
	    gui.error("Mount horse: you are already riding.");
	    return;
	}
	Gob h = nearest(gui);
	if(h == null) {
	    gui.error("Mount horse: no free tame horse within " + (int)range + " tiles.");
	    return;
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.end("stopped.", false);}))
	    return;
	job = new Job(gui, h);
    }

    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }
}
