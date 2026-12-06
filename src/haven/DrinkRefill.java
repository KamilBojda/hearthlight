/*
 *  This file is part of the Haven & Hearth game client.
 *  Copyright (C) 2009 Fredrik Tolf <fredrik@dolda2000.com>, and
 *                     Björn Johannessen <johannessen.bjorn@gmail.com>
 *
 *  Redistribution and/or modification of this file is subject to the
 *  terms of the GNU Lesser General Public License, version 3, as
 *  published by the Free Software Foundation.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Other parts of this source tree adhere to other copying
 *  rights. Please see the file `COPYING' in the root directory of the
 *  source tree for details.
 *
 *  A copy the GNU Lesser General Public License is distributed along
 *  with the source tree of which this file is a part in the file
 *  `doc/LPGL-3'. If it is missing for any reason, please see the Free
 *  Software Foundation's website at <http://www.fsf.org/>, or write
 *  to the Free Software Foundation, Inc., 59 Temple Place, Suite 330,
 *  Boston, MA 02111-1307 USA
 */

package haven;

import java.awt.Color;
import java.util.*;

/* "Refill all drinks": finds the drink containers the player carries and
 * the nearest fresh water, walks to the shore and refills each container
 * the way it is done by hand (pick it up, use it on the water, put it
 * back). Stops on Escape, on any unexpected state, and on timeouts. */
public class DrinkRefill {
    public static final String NAME = "Refilling drinks";
    private static final int range = 12;	/* tiles to look around for objects */
    private static final int tilerange = 15;	/* tiles to look around for water tiles */
    private static final String[] sources = {"barrel", "cistern", "well", "trough", "fountain", "spring"};

    /* ---- the action itself ---- */

    private static final String[] vessels = {"kuksa", "bucket", "waterskin", "cup", "flask", "bottle", "jug", "canteen"};
    public static final int defrange = 3;
    public static int seekrange() {
	return(Math.max(1, Math.min(25, Utils.getprefi("ui-drinkrange", defrange))));
    }

    public static void seekrange(int val) {
	Utils.setprefi("ui-drinkrange", val);
    }
    private static final double acttimeout = 3.0;
    private static final double filltime = 0.7;	/* longest wait for a fill to show */
    private static final double walktimeout = 30.0;
    public static final String deftiles = "gfx/tiles/water,gfx/tiles/deep";
    private static Job job = null;

    public static String tilelist() {
	return(Utils.getpref("ui-drinktiles", deftiles));
    }

    public static void tilelist(String val) {
	Utils.setpref("ui-drinktiles", val);
    }

    private static List<String> tilenames() {
	List<String> ret = new ArrayList<>();
	for(String t : tilelist().split(",")) {
	    t = t.trim();
	    if(!t.isEmpty())
		ret.add(t);
	}
	return(ret);
    }

    /* How full a container is, {cur, max}, from the game's level meter on
     * its icon (ui/tt/level), or null when it has none. */
    static double[] level(List<ItemInfo> info) {
	for(ItemInfo i : info) {
	    if(!i.getClass().getName().endsWith(".Level"))
		continue;
	    Object cur = HlUtil.fieldval(i, "cur"), max = HlUtil.fieldval(i, "max");
	    if((cur instanceof Number) && (max instanceof Number) && (((Number)max).doubleValue() > 0))
		return(new double[] {((Number)cur).doubleValue(), ((Number)max).doubleValue()});
	}
	return(null);
    }

    private static class Vessel {
	GItem item;
	Coord cell;
	int slot = -1;
	String name;
    }

    private static class Job {
	final GameUI gui;
	final MapView mv;
	final List<Vessel> todo = new ArrayList<>();
	int idx = 0, done = 0, phase = 0;
	double deadline = 0, wait = 0;
	Coord2d standpos, waterpos;
	Coord watertile;
	boolean pending = false;
	double waterdist = 0;
	Gob barrel = null;
	int attempt = 0;
	String before = null;
	int full = 0;

	Job(GameUI gui) {
	    this.gui = gui;
	    this.mv = gui.map;
	}

	void log(String msg) {
	    if(System.getProperty("haven.dbgdrink") != null)
		System.err.println("DRINK " + msg);
	}

	void finish(String msg) {
	    log("finished: " + msg);
	    job = null;
	    HlTasks.end(NAME);
	    if(msg != null)
		gui.ui.msg(msg, Color.WHITE, null);
	}

	void fail(String msg) {
	    log("stopped: " + msg);
	    job = null;
	    HlTasks.end(NAME);
	    gui.error(msg);
	}

	/* Convert a point on the ground to where it is on the screen. */
	Coord screen(Coord2d p) {
	    try {
		double z = gui.ui.sess.glob.map.getcz(p.x, p.y);
		Coord3f sc = mv.screenxf(new Coord3f((float)p.x, (float)p.y, (float)z));
		return(Coord.of((int)sc.x, (int)sc.y));
	    } catch(Loading l) {
		Coord3f sc = mv.screenxf(p);
		return((sc == null) ? Coord.z : Coord.of((int)sc.x, (int)sc.y));
	    }
	}

	String tilename(MCache map, Coord tc) {
	    try {
		return(map.tileset(map.gettile(tc)).getres().name);
	    } catch(Loading l) {
		return(null);
	    }
	}

	/* The containers worth refilling: empty ones and ones holding water. */
	void collect() {
	    List<WItem> inv = new ArrayList<>();
	    if(gui.maininv != null)
		inv.addAll(gui.maininv.wmap.values());
	    for(WItem w : inv)
		consider(w.item, w.c.sub(1, 1).div(Inventory.sqsz), -1);
	    if(gui.equipory != null) {
		for(int slot : new int[] {HlHands.LHAND, HlHands.RHAND, 19, 20, 5, 11}) {
		    GItem g = gui.equipory.slotitems[slot];
		    if(g != null)
			consider(g, null, slot);
		}
	    }
	}

	void consider(GItem it, Coord cell, int slot) {
	    String res = "?";
	    try {
		for(Vessel v : todo) {
		    if(v.item == it)
			return;
		}
		res = it.resource().name;
		List<ItemInfo> info = it.info();
		ItemInfo.Contents c = ItemInfo.find(ItemInfo.Contents.class, info);
		boolean named = false;
		for(String s : vessels) {
		    if(res.contains(s))
			named = true;
		}
		if((c == null) && !named) {
		    log("not a drink container: " + res);
		    return;
		}
		if(c != null) {
		    /* Only top up water; leave milk, wine and so on alone. */
		    StringBuilder txt = new StringBuilder();
		    for(ItemInfo i : c.sub) {
			if(i instanceof ItemInfo.Name)
			    txt.append(((ItemInfo.Name)i).str.text).append(' ');
		    }
		    if(!txt.toString().toLowerCase().contains("water")) {
			log("skipping " + res + ": holds " + txt);
			return;
		    }
		}
		double[] lv = level(info);
		if((lv != null) && (lv[0] >= lv[1])) {
		    log("skipping " + res + ": full");
		    full++;
		    return;
		}
		Vessel v = new Vessel();
		v.item = it;
		v.cell = cell;
		v.slot = slot;
		ItemInfo.Name nm = ItemInfo.find(ItemInfo.Name.class, info);
		v.name = (nm == null) ? res : nm.str.text;
		todo.add(v);
		log("container: " + res + " (" + v.name + ")");
	    } catch(Loading l) {
		pending = true;
		log("still loading: " + res);
	    }
	}

	/* The nearest fresh water tile, and a dry tile next to it to stand on. */
	boolean findwater(Gob pl) {
	    MCache map = gui.ui.sess.glob.map;
	    List<String> names = tilenames();
	    Coord ptc = pl.rc.floor(MCache.tilesz);
	    Coord best = null;
	    double bd = 0;
	    int range = seekrange();
	    for(int dy = -range; dy <= range; dy++) {
		for(int dx = -range; dx <= range; dx++) {
		    if(Math.hypot(dx, dy) > range + 0.5)
			continue;
		    Coord tc = ptc.add(dx, dy);
		    String nm = tilename(map, tc);
		    if((nm == null) || !names.contains(nm))
			continue;
		    double d = Math.hypot(dx, dy);
		    if((best == null) || (d < bd)) {
			best = tc;
			bd = d;
		    }
		}
	    }
	    if(best == null)
		return(false);
	    waterdist = bd;
	    watertile = best;
	    waterpos = best.mul(MCache.tilesz).add(MCache.tilesz.div(2));
	    /* Already right next to it? */
	    if((Math.abs(ptc.x - best.x) <= 1) && (Math.abs(ptc.y - best.y) <= 1)) {
		standpos = null;
		return(true);
	    }
	    Coord stand = null;
	    double sd = 0;
	    for(int dy = -1; dy <= 1; dy++) {
		for(int dx = -1; dx <= 1; dx++) {
		    if((dx == 0) && (dy == 0))
			continue;
		    Coord tc = best.add(dx, dy);
		    String nm = tilename(map, tc);
		    if((nm == null) || nm.contains("water") || nm.contains("deep") || nm.contains("cave"))
			continue;
		    double d = tc.mul(MCache.tilesz).add(MCache.tilesz.div(2)).dist(pl.rc);
		    if((stand == null) || (d < sd)) {
			stand = tc;
			sd = d;
		    }
		}
	    }
	    if(stand == null)
		return(false);
	    standpos = stand.mul(MCache.tilesz).add(MCache.tilesz.div(2));
	    return(true);
	}

	/* Whether a barrel holds water: it shows a water overlay. */
	Gob.Overlay wateroverlay(Gob g) {
	    for(Gob.Overlay ol : new ArrayList<>(g.ols)) {
		if((ol.spr != null) && (ol.spr.res != null) && ol.spr.res.name.contains("barrel-water"))
		    return(ol);
	    }
	    return(null);
	}

	/* The nearest barrel with water within the search range. */
	Gob findbarrel(Gob pl) {
	    double maxd = (seekrange() + 0.5) * MCache.tilesz.x;
	    Gob best = null;
	    double bd = 0;
	    OCache oc = gui.ui.sess.glob.oc;
	    synchronized(oc) {
		for(Gob g : oc) {
		    if(g == pl)
			continue;
		    Drawable d = g.getattr(Drawable.class);
		    if(d == null)
			continue;
		    try {
			Resource r = d.getres();
			if((r == null) || !r.name.contains("barrel") || r.name.contains("barrel-"))
			    continue;
		    } catch(Loading l) {
			continue;
		    }
		    if(wateroverlay(g) == null)
			continue;
		    double dist = g.rc.dist(pl.rc);
		    if((dist <= maxd) && ((best == null) || (dist < bd))) {
			best = g;
			bd = dist;
		    }
		}
	    }
	    if(best != null)
		waterdist = bd / MCache.tilesz.x;
	    return(best);
	}

	/* What the held container looks like, to tell if a fill changed it. */
	String handdesc() {
	    if(gui.hand.isEmpty())
		return(null);
	    GItem g = gui.hand.iterator().next().item;
	    try {
		List<ItemInfo> info = g.info();
		StringBuilder b = new StringBuilder(g.resource().name);
		ItemInfo.Contents c = ItemInfo.find(ItemInfo.Contents.class, info);
		if(c != null) {
		    for(ItemInfo i : c.sub) {
			if(i instanceof ItemInfo.Name)
			    b.append('|').append(((ItemInfo.Name)i).str.text);
		    }
		}
		double[] lv = level(info);
		if(lv != null)
		    b.append('|').append(lv[0]);
		return(b.toString());
	    } catch(Loading l) {
		return("loading");
	    }
	}

	/* Use the held item on the water: on the tile, or on the barrel. On a
	 * barrel the click is an Alt-click, which fills the container from the
	 * barrel; a plain click would pour what it holds into the barrel. */
	void useheld(boolean overlayform) {
	    if(barrel == null) {
		mv.wdgmsg("itemact", screen(waterpos), waterpos.floor(OCache.posres), 0);
		return;
	    }
	    Gob.Overlay ol = wateroverlay(barrel);
	    boolean ov = overlayform && (ol != null);
	    Object[] args = {screen(barrel.rc), barrel.rc.floor(OCache.posres), UI.MOD_META,
			     ov ? 1 : 0, (int)barrel.id, barrel.rc.floor(OCache.posres), ov ? ol.id : 0, -1};
	    log("itemact on barrel, overlay form: " + ov);
	    mv.wdgmsg("itemact", args);
	}

	void start() {
	    if(mv == null) {
		finish(null);
		return;
	    }
	    if(!gui.hand.isEmpty()) {
		fail("Put down the item in your hand before refilling.");
		return;
	    }
	    if(HlUtil.cursor(gui) != null) {
		fail("Cancel the special cursor (right-click) before refilling.");
		return;
	    }
	    Gob pl = mv.player();
	    if(pl == null) {
		finish(null);
		return;
	    }
	    pending = false;
	    collect();
	    if(pending) {
		/* Some item info is still being loaded; give it a moment. */
		phase = 0;
		deadline = Utils.rtime() + 2.0;
		return;
	    }
	    plan(pl);
	}

	void plan(Gob pl) {
	    if(todo.isEmpty()) {
		if(full > 0)
		    finish("All drink containers are full.");
		else
		    fail("No drink containers found to refill.");
		return;
	    }
	    boolean tile = findwater(pl);
	    double tiledist = waterdist;
	    Gob bar = findbarrel(pl);
	    if(!tile && (bar == null)) {
		fail("No fresh water or water barrel within " + seekrange() + " tiles (water tiles: " + tilelist() + ").");
		return;
	    }
	    if((bar != null) && (!tile || (waterdist < tiledist))) {
		barrel = bar;
		watertile = null;
		waterpos = bar.rc;
		/* Stand a little way off, on the side we come from. */
		double d = bar.rc.dist(pl.rc);
		if(d <= MCache.tilesz.x * 2.2) {
		    standpos = null;
		} else {
		    double k = (MCache.tilesz.x * 1.8) / d;
		    standpos = bar.rc.add(pl.rc.sub(bar.rc).mul(k));
		}
	    }
	    gui.ui.msg("Refilling " + todo.size() + " container" + ((todo.size() == 1) ? "" : "s") + "...", Color.WHITE, null);
	    log("source " + ((barrel != null) ? ("barrel at " + barrel.rc) : ("water tile " + watertile)) + ", stand " + standpos + ", " + todo.size() + " containers");
	    double now = Utils.rtime();
	    if(standpos != null) {
		mv.wdgmsg("click", screen(standpos), standpos.floor(OCache.posres), 1, 0);
		phase = 1;
		deadline = now + walktimeout;
	    } else {
		phase = 2;
	    }
	}

	void tick() {
	    double now = Utils.rtime();
	    if(now < wait)
		return;
	    Gob pl = mv.player();
	    if(pl == null) {
		fail("Refill stopped: the character is gone.");
		return;
	    }
	    switch(phase) {
	    case 0: {
		/* Waiting for item info to load, then look again. */
		pending = false;
		full = 0;
		collect();
		if(!pending || (now > deadline))
		    plan(pl);
		break;
	    }
	    case 1: {
		/* Walking to the shore. */
		boolean moving = (pl.getattr(Moving.class) != null);
		double d = pl.rc.dist(standpos);
		if((d < MCache.tilesz.x * 0.9) || (!moving && (d < MCache.tilesz.x * 2.5))) {
		    log("arrived");
		    phase = 2;
		    wait = now + 0.1;
		} else if(now > deadline) {
		    fail("Refill stopped: could not reach the water.");
		}
		break;
	    }
	    case 2: {
		/* Pick up the next container. */
		if(!gui.hand.isEmpty()) {
		    fail("Refill stopped: you picked up an item.");
		    return;
		}
		if(idx >= todo.size()) {
		    finish("Refilled " + done + " of " + todo.size() + " containers.");
		    return;
		}
		Vessel v = todo.get(idx);
		log("take " + v.name);
		HlTasks.status((idx + 1) + " of " + todo.size());
		attempt = 0;
		v.item.wdgmsg("take", Coord.of(Inventory.sqsz.x / 2, Inventory.sqsz.y / 2));
		phase = 3;
		deadline = now + acttimeout;
		break;
	    }
	    case 3: {
		if(!gui.hand.isEmpty()) {
		    /* Use the held container on the water. */
		    before = handdesc();
		    log("held: " + before);
		    useheld(false);
		    phase = 4;
		    deadline = now + filltime;
		} else if(now > deadline) {
		    log("could not pick up " + todo.get(idx).name);
		    idx++;
		    phase = 2;
		}
		break;
	    }
	    case 4: {
		/* Go on as soon as the container has changed. If it has not
		 * after a short while, a barrel gets the other form of click
		 * once; anything else is simply done (e.g. already full). */
		boolean changed = !Objects.equals(before, handdesc());
		if(!changed && (now < deadline))
		    break;
		if(!changed && (barrel != null) && (attempt == 0)) {
		    attempt = 1;
		    useheld(true);
		    deadline = now + filltime;
		    break;
		}
		/* Put it back where it was. */
		Vessel v = todo.get(idx);
		if(v.slot >= 0)
		    gui.equipory.wdgmsg("drop", v.slot);
		else
		    gui.maininv.wdgmsg("drop", v.cell);
		phase = 5;
		deadline = now + acttimeout;
		break;
	    }
	    case 5: {
		if(gui.hand.isEmpty()) {
		    done++;
		    idx++;
		    phase = 2;
		} else if(now > deadline) {
		    fail("Refill stopped: could not put " + todo.get(idx).name + " back; it is in your hand.");
		}
		break;
	    }
	    }
	}
    }

    public static void run(GameUI gui) {
	if(job != null) {
	    job.finish("Refill cancelled.");
	    return;
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.finish("Refill cancelled.");}))
	    return;
	job = new Job(gui);
	job.start();
    }

    /* Called every frame. */
    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }


}
