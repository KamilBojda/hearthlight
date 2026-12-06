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

import java.util.*;

/* Stacks the items of an inventory, one kind at a time, with the same
 * steps as doing it by hand: pick up an item and right-click it onto
 * another of the same kind (or onto an existing stack) while holding
 * Ctrl and Shift, which the game defines as "make stacks of all such
 * available items". Stops on timeouts, if the player picks something up,
 * or after a step limit. */
public class ContainerStacker {
    private static final String stackcls = "haven.res.ui.stackinv.ItemStack";
    private static final double acttimeout = 1.5;
    private final Inventory inv;
    private final Set<String> done = new HashSet<>();
    private int phase = 0, steps = 0, maxsteps = 0;
    private double deadline = 0, wait = 0;
    private WItem src;
    private Deque<WItem> cands = new ArrayDeque<>();
    private String key, name;
    private Coord srccell, srcsize;
    private boolean dbg = System.getProperty("haven.dbgstack") != null;

    public ContainerStacker(Inventory inv) {
	this.inv = inv;
    }

    private void log(String msg) {
	if(dbg)
	    System.err.println("STACK " + msg);
    }

    private static boolean isstack(GItem g) {
	Widget c = g.contents;
	return((c != null) && stackcls.equals(c.getClass().getName()));
    }

    /* The kind of an item, the same for loose items and their stacks. */
    private static String keyof(GItem g, String[] nameout) {
	try {
	    ItemInfo.Name nm = ItemInfo.find(ItemInfo.Name.class, g.info());
	    String n = (nm == null) ? g.resource().name : nm.str.text;
	    if(n.endsWith(", stack of"))
		n = n.substring(0, n.length() - ", stack of".length());
	    if(nameout != null)
		nameout[0] = n;
	    return(g.resource().name + "|" + n);
	} catch(Loading l) {
	    return(null);
	}
    }

    public static final String NAME = "Stacking";

    void stop() {
	finish("Stacking stopped.");
    }

    /* Quietly, when the inventory goes away. */
    void quit() {
	finish(null);
    }

    private void finish(String err) {
	inv.stackdone();
	HlTasks.end(NAME);
	GameUI gui = inv.getparent(GameUI.class);
	if((err != null) && (gui != null))
	    gui.error(err);
    }

    public void start() {
	GameUI gui = inv.getparent(GameUI.class);
	if((gui == null) || !HlUtil.plainhand(gui, "stacking")) {
	    /* not begun: must not end a task that is running elsewhere */
	    inv.stackdone();
	    return;
	}
	if(!HlTasks.begin(gui, NAME, this::stop)) {
	    inv.stackdone();
	    return;
	}
	maxsteps = (2 * inv.wmap.size()) + 4;
    }

    /* Pick the next kind with something to stack, and the items to try
     * stacking the picked up one onto, best first. */
    private boolean next() {
	Map<String, List<WItem>> loose = new LinkedHashMap<>();
	Map<String, List<WItem>> stacks = new HashMap<>();
	Map<String, String> names = new HashMap<>();
	for(WItem w : inv.wmap.values()) {
	    if(w.item.spr() == null)
		return(false);
	    String[] nm = new String[1];
	    String k = keyof(w.item, nm);
	    if(k == null)
		return(false);
	    names.put(k, nm[0]);
	    (isstack(w.item) ? stacks : loose).computeIfAbsent(k, x -> new ArrayList<>()).add(w);
	}
	for(Map.Entry<String, List<WItem>> e : loose.entrySet()) {
	    String k = e.getKey();
	    if(done.contains(k))
		continue;
	    List<WItem> l = e.getValue();
	    List<WItem> st = stacks.getOrDefault(k, Collections.<WItem>emptyList());
	    if((l.size() < 2) && st.isEmpty())
		continue;
	    cands.clear();
	    /* Another loose item first: a stack may be full. */
	    if(l.size() >= 2)
		cands.add(l.get(1));
	    cands.addAll(st);
	    src = l.get(0);
	    key = k;
	    name = names.get(k);
	    log("kind " + name + ": " + l.size() + " loose, " + st.size() + " stacks");
	    HlTasks.status(name);
	    return(true);
	}
	return(false);
    }

    private boolean fits(boolean[][] o, Coord p, Coord sz) {
	if((p.x < 0) || (p.y < 0) || (p.x + sz.x > inv.isz.x) || (p.y + sz.y > inv.isz.y))
	    return(false);
	for(int y = p.y; y < p.y + sz.y; y++) {
	    for(int x = p.x; x < p.x + sz.x; x++) {
		if(o[x][y])
		    return(false);
	    }
	}
	return(true);
    }

    /* Where the held item can go back: its old cell if still free,
     * else the first free spot. */
    private Coord freespot() {
	boolean[][] o = new boolean[inv.isz.x][inv.isz.y];
	if(inv.sqmask != null) {
	    for(int y = 0; y < inv.isz.y; y++) {
		for(int x = 0; x < inv.isz.x; x++)
		    o[x][y] = inv.sqmask[y * inv.isz.x + x];
	    }
	}
	for(WItem w : inv.wmap.values()) {
	    Coord p = w.c.sub(1, 1).div(Inventory.sqsz);
	    Coord sz = HlUtil.cells(w);
	    for(int y = p.y; (y < p.y + sz.y) && (y < inv.isz.y); y++) {
		for(int x = p.x; (x < p.x + sz.x) && (x < inv.isz.x); x++)
		    o[x][y] = true;
	    }
	}
	if(fits(o, srccell, srcsize))
	    return(srccell);
	for(int y = 0; y < inv.isz.y; y++) {
	    for(int x = 0; x < inv.isz.x; x++) {
		if(fits(o, Coord.of(x, y), srcsize))
		    return(Coord.of(x, y));
	    }
	}
	return(null);
    }

    public void tick() {
	GameUI gui = inv.getparent(GameUI.class);
	if(gui == null)
	    return;
	double now = Utils.rtime();
	switch(phase) {
	case 0:
	    if(now < wait)
		return;
	    if(!gui.hand.isEmpty()) {
		finish("Stacking stopped: you picked up an item.");
		return;
	    }
	    if(HlUtil.cursor(gui) != null) {
		finish("Stacking stopped: the cursor changed.");
		return;
	    }
	    if(steps++ >= maxsteps) {
		finish("Stacking stopped: could not finish.");
		return;
	    }
	    if(!next()) {
		/* Either nothing is left to stack, or items are still loading. */
		boolean loading = false;
		for(WItem w : inv.wmap.values()) {
		    if(w.item.spr() == null)
			loading = true;
		}
		if(loading)
		    steps--;
		else
		    finish(null);
		return;
	    }
	    srccell = src.c.sub(1, 1).div(Inventory.sqsz);
	    srcsize = HlUtil.cells(src);
	    src.item.wdgmsg("take", Coord.of(Inventory.sqsz.x / 2, Inventory.sqsz.y / 2));
	    phase = 1;
	    deadline = now + 3;
	    break;
	case 1:
	    if(!gui.hand.isEmpty()) {
		phase = 2;
		tryact(now);
	    } else if(now > deadline) {
		finish("Stacking stopped: the server did not respond.");
	    }
	    break;
	case 2:
	    if(gui.hand.isEmpty()) {
		log("stacked " + name);
		done.add(key);
		phase = 0;
		wait = now + 0.3;
	    } else if(now > deadline) {
		/* Not accepted: try the next candidate, if any. */
		log("not accepted, " + cands.size() + " candidates left");
		tryact(now);
	    }
	    break;
	case 3:
	    if(gui.hand.isEmpty()) {
		gui.error("Could not stack " + name + " (the stacks may be full).");
		done.add(key);
		phase = 0;
		wait = now + 0.3;
	    } else if(now > deadline) {
		finish("Could not put the item back; it is in your hand.");
	    }
	    break;
	}
    }

    /* Right-click the held item onto the next candidate, or, when out of
     * candidates, put it back. */
    private void tryact(double now) {
	WItem dst = cands.poll();
	while((dst != null) && (dst.parent == null))
	    dst = cands.poll();
	if(dst != null) {
	    log("itemact on " + (isstack(dst.item) ? "stack" : "loose item"));
	    dst.item.wdgmsg("itemact", UI.MOD_SHIFT | UI.MOD_CTRL);
	    deadline = now + acttimeout;
	    return;
	}
	Coord spot = freespot();
	log("giving up on " + name + ", dropping back at " + spot);
	if(spot == null) {
	    finish("Could not stack " + name + ", and there is no room to put it back; it is in your hand.");
	    return;
	}
	inv.wdgmsg("drop", spot);
	phase = 3;
	deadline = now + 2;
    }
}
