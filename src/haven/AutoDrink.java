package haven;

/* Drinks by itself when the stamina bar falls below a level (like pressing
 * the Drink action). Does nothing while a progress bar is running or while
 * a task that uses the hand runs, and backs off for a while when drinking
 * did not start (nothing to drink). */
public class AutoDrink {
    public static volatile boolean enabled = Utils.getprefb("autodrink-on", false);
    public static volatile int threshold = Utils.getprefi("autodrink-level", 70);
    private static final double delay = 1.0, backoff = 15.0, startwait = 1.8;
    private static double lastsent = -100, blockeduntil = 0;
    private static boolean waiting = false;

    public static void enabled(boolean val) {
	enabled = val;
	Utils.setprefb("autodrink-on", val);
    }

    public static void threshold(int val) {
	threshold = Utils.clip(val, 5, 100);
	Utils.setprefi("autodrink-level", threshold);
    }

    public static void tick(GameUI gui) {
	if(!enabled)
	    return;
	String task = HlTasks.running();
	if((task != null) && !task.equals(AutoPick.NAME))
	    return;
	double now = Utils.rtime();
	if(waiting) {
	    /* did the drinking start (a progress bar appeared)? */
	    if(gui.prog != null) {
		waiting = false;
	    } else if(now - lastsent > startwait) {
		waiting = false;
		blockeduntil = now + backoff;
	    }
	    return;
	}
	if((gui.prog != null) || (now < blockeduntil) || (now - lastsent < delay))
	    return;
	if((gui.map == null) || (gui.map.player() == null))
	    return;
	double st = gui.meterfill("/stam");
	if((st <= 0) || (st >= (threshold / 100.0)))
	    return;
	lastsent = now;
	waiting = true;
	gui.wdgmsg("act", "drink");
    }
}
