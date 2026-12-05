package haven;

import haven.render.*;
import java.awt.Color;
import java.util.*;

/* Objects that work on something tinted when they have finished, and
 * optionally while they work: drying frames, tanning tubs, ore smelters,
 * stack furnaces and beehives. A gentle sign that there is something to
 * collect. What counts as finished is read from the object's state bits
 * and from what lies on it. */
public class HlReady implements Gob.SetupMod {
    public static volatile boolean done = Utils.getprefb("hl-ready-done", true);
    public static volatile boolean work = Utils.getprefb("hl-ready-work", false);
    public static final String[] colnames = {"Green", "Yellow", "Orange", "Red", "Blue", "Cyan", "Purple", "White"};
    private static final Color[] cols = {
	new Color(16, 255, 16), new Color(255, 230, 40), new Color(255, 140, 20), new Color(255, 40, 40),
	new Color(50, 110, 255), new Color(30, 230, 255), new Color(190, 70, 255), new Color(255, 255, 255)
    };
    public static volatile int donecol = Utils.clip(Utils.getprefi("hl-ready-donecol", 0), 0, cols.length - 1);
    public static volatile int workcol = Utils.clip(Utils.getprefi("hl-ready-workcol", 1), 0, cols.length - 1);
    private static final int alpha = 110;
    private static final MixColor[] ops = new MixColor[cols.length];
    static {
	for(int i = 0; i < cols.length; i++)
	    ops[i] = new MixColor(cols[i].getRed(), cols[i].getGreen(), cols[i].getBlue(), alpha);
    }

    /* Containers tinted when empty or full, as their state tells. */
    public static volatile boolean empty = Utils.getprefb("hl-cont-empty", false);
    public static volatile boolean full = Utils.getprefb("hl-cont-full", false);
    public static volatile int emptycol = Utils.clip(Utils.getprefi("hl-cont-emptycol", 4), 0, cols.length - 1);
    public static volatile int fullcol = Utils.clip(Utils.getprefi("hl-cont-fullcol", 6), 0, cols.length - 1);
    public static void empty(boolean v) {empty = v; Utils.setprefb("hl-cont-empty", v);}
    public static void full(boolean v) {full = v; Utils.setprefb("hl-cont-full", v);}
    public static void nextemptycol() {emptycol = (emptycol + 1) % cols.length; Utils.setprefi("hl-cont-emptycol", emptycol);}
    public static void nextfullcol() {fullcol = (fullcol + 1) % cols.length; Utils.setprefi("hl-cont-fullcol", fullcol);}

    /* The state values of containers when empty and when full. */
    private static final Map<String, int[][]> containers = new HashMap<>();
    static {
	int[][] chest = {{1, 2}, {29, 30}}, small = {{1, 2}, {17, 18}}, cabinet = {{1, 2}, {65, 66}};
	containers.put("gfx/terobjs/chest", chest);
	containers.put("gfx/terobjs/cupboard", chest);
	containers.put("gfx/terobjs/stonecasket", small);
	containers.put("gfx/terobjs/largechest", small);
	containers.put("gfx/terobjs/bonechest", small);
	containers.put("gfx/terobjs/crate", new int[][] {{0}, {16}});
	containers.put("gfx/terobjs/metalcabinet", cabinet);
	containers.put("gfx/terobjs/coffer", cabinet);
    }

    public static void done(boolean v) {done = v; Utils.setprefb("hl-ready-done", v);}
    public static void work(boolean v) {work = v; Utils.setprefb("hl-ready-work", v);}
    public static void nextdonecol() {donecol = (donecol + 1) % cols.length; Utils.setprefi("hl-ready-donecol", donecol);}
    public static void nextworkcol() {workcol = (workcol + 1) % cols.length; Utils.setprefi("hl-ready-workcol", workcol);}

    private static final int NONE = 0, DFRAME = 1, TTUB = 2, SMELTER = 3, STACKF = 4, BEEHIVE = 5, CONTAINER = 6;
    private static final int IDLE = 0, WORKING = 1, DONE = 2, EMPTY = 3, FULL = 4;

    private static int kind(String res) {
	if(res.endsWith("/dframe")) return(DFRAME);
	if(res.endsWith("/ttub")) return(TTUB);
	if(res.equals("gfx/terobjs/smelter")) return(SMELTER);
	if(res.equals("gfx/terobjs/primsmelter")) return(STACKF);
	if(res.endsWith("/beehive")) return(BEEHIVE);
	if(containers.containsKey(res)) return(CONTAINER);
	return(NONE);
    }

    private final Gob gob;
    private Resource lres = null;
    private int lkind = NONE;

    public HlReady(Gob gob) {
	this.gob = gob;
    }

    private int sdt(ResDrawable rd) {
	Message m = rd.sdt.clone();
	return(m.eom() ? 0 : m.uint8());
    }

    /* A drying frame: what hangs on it, finished when nothing still dries. */
    private int dframe() {
	boolean any = false;
	for(Gob.Overlay ol : new ArrayList<>(gob.ols)) {
	    if((ol.id < 0) || (ol.spr == null) || (ol.spr.res == null))
		continue;
	    String n = ol.spr.res.name;
	    any = true;
	    if(n.endsWith("-blood") || n.endsWith("-windweed") || n.endsWith("-fishraw"))
		return(WORKING);
	}
	return(any ? DONE : IDLE);
    }

    private int state(int kind, ResDrawable rd) {
	int s;
	switch(kind) {
	case DFRAME:
	    return(dframe());
	case TTUB:	/* bits: water, tannin, hide, leather */
	    s = sdt(rd);
	    return(((s & 0b1000) != 0) ? DONE : ((s & 0b0100) != 0) ? WORKING : IDLE);
	case SMELTER:	/* bits: open, lit, melting ore, bars (3 bits), closed */
	    s = sdt(rd);
	    return(((s & 0b0011_1000) != 0) ? DONE : (((s & 0b0110) == 0b0110) ? WORKING : IDLE));
	case STACKF:	/* bits: lit, ore, bars, partial heat, full heat */
	    s = sdt(rd);
	    return(((s & 0b0100) != 0) ? DONE : (((s & 0b0011) == 0b0011) ? WORKING : IDLE));
	case BEEHIVE:	/* bits: honey, bees, wax */
	    s = sdt(rd);
	    return(((s & 0b0100) != 0) ? DONE : IDLE);
	case CONTAINER: {
	    s = sdt(rd);
	    int[][] c = containers.get(rd.rres.name);
	    for(int v : c[1]) if(s == v) return(FULL);
	    for(int v : c[0]) if(s == v) return(EMPTY);
	    return(IDLE);
	}
	}
	return(IDLE);
    }

    public Pipe.Op gobstate() {
	if(!done && !work && !empty && !full)
	    return(null);
	Drawable d = gob.getattr(Drawable.class);
	if(!(d instanceof ResDrawable))
	    return(null);
	ResDrawable rd = (ResDrawable)d;
	Resource res = rd.rres;
	if(res == null)
	    return(null);
	if(res != lres) {
	    lres = res;
	    lkind = kind(res.name);
	}
	if(lkind == NONE)
	    return(null);
	int st = state(lkind, rd);
	if((st == DONE) && done)
	    return(ops[donecol]);
	if((st == WORKING) && work)
	    return(ops[workcol]);
	if((st == EMPTY) && empty)
	    return(ops[emptycol]);
	if((st == FULL) && full)
	    return(ops[fullcol]);
	return(null);
    }
}
