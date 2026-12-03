package haven;

/* Drinks by itself when the stamina bar falls below a level (like pressing
 * the Drink action), also during other actions, since drinking does not
 * stop most of them. Waits while a task that uses the hand runs and while
 * the stamina is still rising (a drink going on), and backs off for a
 * while when drinking did not start (nothing to drink). */
public class AutoDrink {
    public static volatile boolean enabled = Utils.getprefb("autodrink-on", false);
    public static volatile int threshold = Utils.getprefi("autodrink-level", 70);
    private static final double delay = 1.0, backoff = 15.0, startwait = 3.0, settle = 1.5;
    private static double lastsent = -100, blockeduntil = 0;
    private static boolean waiting = false, hadprog = false;
    private static double st0 = 0, prevst = -1, lastrise = -100;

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
	double st = gui.meterfill("/stam");
	if(st > prevst + 0.001)
	    lastrise = now;
	prevst = st;
	if(waiting) {
	    /* did the drinking start? the stamina rises, or a progress bar
	     * appears where there was none */
	    if((st > st0 + 0.005) || (!hadprog && (gui.prog != null))) {
		waiting = false;
	    } else if(now - lastsent > startwait) {
		waiting = false;
		blockeduntil = now + backoff;
	    }
	    return;
	}
	if((now < blockeduntil) || (now - lastsent < delay) || (now - lastrise < settle))
	    return;
	if((gui.map == null) || (gui.map.player() == null))
	    return;
	if((st <= 0) || (st >= (threshold / 100.0)))
	    return;
	lastsent = now;
	waiting = true;
	st0 = st;
	hadprog = (gui.prog != null);
	gui.wdgmsg("act", "drink");
    }
}
