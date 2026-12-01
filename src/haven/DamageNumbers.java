package haven;

import java.awt.Color;
import java.util.*;

/* Adds up the damage numbers the game floats over objects during a fight
 * (soft hit points, hard hit points and armour) so that the running total
 * can be shown over each object. */
public class DamageNumbers {
    private static final int SHP = 61455, HHP = 64527, ARM = 36751;
    public static final Color SHP_C = Utils.col16(SHP), HHP_C = Utils.col16(HHP), ARM_C = Utils.col16(ARM);

    public static class Total {
	public int shp, hhp, armor;

	public boolean empty() {
	    return((shp == 0) && (hhp == 0) && (armor == 0));
	}
    }

    private static final Map<Long, Total> totals = new HashMap<>();
    public static volatile boolean clearmine = Utils.getprefb("combat-clearmine", true);
    public static volatile boolean clearall = Utils.getprefb("combat-clearall", false);

    public static void clearmine(boolean v) {
	clearmine = v;
	Utils.setprefb("combat-clearmine", v);
    }

    public static void clearall(boolean v) {
	clearall = v;
	Utils.setprefb("combat-clearall", v);
    }

    public static Total get(long gobid) {
	synchronized(totals) {
	    Total t = totals.get(gobid);
	    return((t == null) ? null : copy(t));
	}
    }

    private static Total copy(Total t) {
	Total c = new Total();
	c.shp = t.shp;
	c.hhp = t.hhp;
	c.armor = t.armor;
	return(c);
    }

    /* An overlay was added to an object: if it is a floating damage number, add it up. */
    public static void overlay(Gob gob, Gob.Overlay ol) {
	try {
	    if((ol.spr == null) || (ol.spr.res == null) || !"gfx/fx/floatimg".equals(ol.spr.res.name))
		return;
	    if(!(ol.sm instanceof OCache.OlSprite))
		return;
	    byte[] sdt = ((OCache.OlSprite)ol.sm).sdt;
	    if((sdt == null) || (sdt.length < 7))
		return;
	    MessageBuf m = new MessageBuf(sdt);
	    int v = m.int32();
	    m.uint8();
	    int c = m.uint16();
	    synchronized(totals) {
		Total t = totals.computeIfAbsent(gob.id, k -> new Total());
		if(c == SHP)
		    t.shp += v;
		else if(c == HHP)
		    t.hhp += v;
		else if(c == ARM)
		    t.armor += v;
	    }
	} catch(RuntimeException e) {
	}
    }

    public static void clear(long gobid) {
	synchronized(totals) {
	    totals.remove(gobid);
	}
    }

    public static void clearall() {
	synchronized(totals) {
	    totals.clear();
	}
    }

    /* A fight is over. */
    public static void fightended(GameUI gui) {
	if(clearall)
	    clearall();
	else if(clearmine)
	    clear(gui.plid);
    }
}
