package haven;

import java.awt.Color;
import java.util.*;

/* Countdown timers for things that take a long time in the game (drying
 * frames, crops, cheese ...). They count in the game's own clock, which keeps
 * running while you are logged out, so a timer started before you leave is
 * right when you come back. A timer is set in real hours, minutes and seconds. */
public class Timers {
    public static final double RATIO = HlOpts.SERVER_RATIO;
    private static final String pref = "timers";

    public static class Timer {
	public final String name;
	public final long duration;		/* real seconds */
	public double start = 0;		/* game time it was started at, 0 while stopped */
	public long remaining;			/* real seconds, updated while running */

	Timer(String name, long duration) {
	    this.name = name;
	    this.duration = duration;
	    this.remaining = duration;
	}

	public boolean running() {
	    return(start != 0);
	}

	public String text() {
	    long t = Math.abs(running() ? remaining : duration);
	    int h = (int)(t / 3600), m = (int)((t % 3600) / 60), s = (int)(t % 60);
	    if(h >= 24)
		return(String.format("%d:%02d:%02d:%02d", h / 24, h % 24, m, s));
	    return(String.format("%d:%02d:%02d", h, m, s));
	}
    }

    private static final List<Timer> list = new ArrayList<>();
    public static volatile int rev = 0;

    static {
	for(String l : Utils.getprefsl(pref, new String[0])) {
	    try {
		String[] p = l.split("\t");
		Timer t = new Timer(p[0], Long.parseLong(p[1]));
		t.start = Double.parseDouble(p[2]);
		list.add(t);
	    } catch(RuntimeException e) {
	    }
	}
    }

    private static void save() {
	List<String> out = new ArrayList<>();
	for(Timer t : list)
	    out.add(t.name + "\t" + t.duration + "\t" + t.start);
	Utils.setprefsl(pref, out);
	rev++;
    }

    public static List<Timer> all() {
	synchronized(list) {
	    return(new ArrayList<>(list));
	}
    }

    public static Timer add(String name, long seconds) {
	Timer t = new Timer(name, seconds);
	synchronized(list) {
	    list.add(t);
	    save();
	}
	return(t);
    }

    public static void remove(Timer t) {
	synchronized(list) {
	    list.remove(t);
	    save();
	}
    }

    /* The game time now, in game seconds, or 0 before the server has told it. */
    public static double now(Glob glob) {
	if(glob.sgtime == 0)
	    return(0);
	return(glob.sgtime + ((Utils.rtime() - glob.epoch) * RATIO));
    }

    public static void start(Timer t, Glob glob) {
	double g = now(glob);
	if(g == 0)
	    return;
	synchronized(list) {
	    t.start = g;
	    t.remaining = t.duration;
	    save();
	}
    }

    public static void stop(Timer t) {
	synchronized(list) {
	    t.start = 0;
	    save();
	}
    }

    /* The running timer that finishes first, or null. */
    public static Timer soonest() {
	Timer best = null;
	for(Timer t : all()) {
	    if(t.running() && ((best == null) || (t.remaining < best.remaining)))
		best = t;
	}
	return(best);
    }

    private static double lastupd = 0;

    /* Called every frame: update the running timers and announce the ones that finished. */
    public static void tick(GameUI gui) {
	double rt = Utils.rtime();
	if(rt - lastupd < 0.2)
	    return;
	lastupd = rt;
	double g = now(gui.ui.sess.glob);
	if(g == 0)
	    return;
	for(Timer t : all()) {
	    if(!t.running())
		continue;
	    t.remaining = (long)Math.ceil(t.duration - ((g - t.start) / RATIO));
	    if(t.remaining <= 0) {
		long over = -t.remaining;
		stop(t);
		t.remaining = 0;
		announce(gui, t, over);
	    }
	}
    }

    private static void announce(GameUI gui, Timer t, long over) {
	String msg;
	if(over > 2) {
	    long h = over / 3600, m = (over % 3600) / 60, s = over % 60;
	    msg = String.format("Timer \"%s\" finished %d:%02d:%02d ago.", t.name, h, m, s);
	} else {
	    msg = String.format("Timer \"%s\" has finished.", t.name);
	}
	gui.ui.msg(msg, Color.WHITE, null);
	final String text = msg;
	Window w = gui.add(new Window(Coord.z, "Timer finished", true) {
		public void wdgmsg(Widget sender, String m, Object... args) {
		    if((sender == this) && m.equals("close")) {
			reqdestroy();
			return;
		    }
		    super.wdgmsg(sender, m, args);
		}
	    }, new Coord(UI.scale(260), UI.scale(120)));
	w.add(new Label(text), Coord.z);
	w.pack();
	w.raise();
    }
}
