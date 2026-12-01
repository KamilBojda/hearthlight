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

/* "Drop junk": drops the items of the inventory that are on the junk list,
 * one item at a time, with the same message as Ctrl+clicking an item. */
public class JunkDrop {
    public static final String NAME = "Dropping junk";
    private static final int perframe = 3;
    private static Job job = null;

    private static final double stackwait = 0.8;	/* longest wait for a stack item to go */
    private static final double settle = 0.15;	/* pause for a stack to rebuild itself */

    /* The junk is looked up again after every drop: when an item leaves a
     * stack the server rebuilds the stack, so items found earlier may no
     * longer exist. */
    private static class Job {
	final GameUI gui;
	final int total;
	final double start = Utils.rtime();
	final Map<GItem, Double> sent = new IdentityHashMap<>();
	GItem cur = null;
	double curdeadline = 0, wait = 0;

	Job(GameUI gui, int total) {
	    this.gui = gui;
	    this.total = total;
	}

	void drop(GItem g) {
	    g.wdgmsg("drop", Coord.of(Inventory.sqsz.x / 2, Inventory.sqsz.y / 2), 1);
	}

	void tick() {
	    double now = Utils.rtime();
	    if(now < wait)
		return;
	    if(cur != null) {
		if(cur.parent == null) {
		    cur = null;
		    wait = now + settle;
		    return;
		}
		if(now <= curdeadline)
		    return;
		cur = null;
	    }
	    List<GItem> items = Junk.junkitems(gui.maininv);
	    HlTasks.status(items.size() + " left");
	    if(items.isEmpty()) {
		finish("Dropped " + total + ((total == 1) ? " junk item." : " junk items."));
		return;
	    }
	    if(now - start > 6 + (2.0 * total)) {
		int left = items.size();
		finish("Dropped " + (total - left) + " junk items; " + left + " could not be dropped.");
		return;
	    }
	    /* Loose items first, a few per frame, each only once for a while. */
	    int n = 0;
	    for(GItem g : items) {
		if((g.parent != gui.maininv) || (n >= perframe))
		    continue;
		Double at = sent.get(g);
		if((at != null) && (now - at < 1.0))
		    continue;
		sent.put(g, now);
		drop(g);
		n++;
	    }
	    if(n > 0)
		return;
	    /* Then the items of stacks, one at a time. */
	    for(GItem g : items) {
		if(g.parent == gui.maininv)
		    continue;
		cur = g;
		curdeadline = now + stackwait;
		drop(g);
		return;
	    }
	}

	void finish(String msg) {
	    job = null;
	    HlTasks.end(NAME);
	    gui.ui.msg(msg, Color.WHITE, null);
	}
    }

    public static void run(GameUI gui) {
	if(job != null) {
	    job.finish("Dropping stopped.");
	    return;
	}
	if(gui.maininv == null)
	    return;
	if(Junk.all().isEmpty()) {
	    gui.error("The junk list is empty. Open \"Junk list...\" to add items.");
	    return;
	}
	List<GItem> items = Junk.junkitems(gui.maininv);
	if(items.isEmpty()) {
	    gui.ui.msg("No junk in your inventory.", Color.WHITE, null);
	    return;
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.finish("Dropping stopped.");}))
	    return;
	job = new Job(gui, items.size());
    }

    /* Called every frame. */
    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }

}
