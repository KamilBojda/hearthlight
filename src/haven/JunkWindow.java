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

/* The window for editing the junk list. */
public class JunkWindow extends Window {
    private static JunkWindow inst = null;
    private final GameUI gui;
    private final Label status;
    private final TypeList junkl, invl;
    private final Map<String, Junk.Entry> cache = new HashMap<>();
    private Map<String, Integer> counts = new HashMap<>();
    private List<Junk.Entry> junkshown = new ArrayList<>(), invshown = new ArrayList<>();
    private double last = 0;
    private static final Map<Integer, Tex> numtex = new HashMap<>();

    /* A scrolling list of kinds of items with how many of each are carried. */
    private class TypeList extends SListBox<Junk.Entry, Widget> {
	private final boolean junk;

	TypeList(Coord sz, boolean junk) {
	    super(sz, UI.scale(20));
	    this.junk = junk;
	}

	protected List<Junk.Entry> items() {
	    return(junk ? junkshown : invshown);
	}

	protected Widget makeitem(Junk.Entry e, int idx, Coord sz) {
	    return(new SListWidget.ItemWidget<Junk.Entry>(this, sz, e) {
		    public void draw(GOut g) {
			super.draw(g);
			Tex t = e.tex();
			g.image(t, Coord.of(UI.scale(4), (sz.y - t.sz().y) / 2));
			Integer n = counts.get(e.res);
			if((n != null) && (n > 0)) {
			    Tex nt;
			    synchronized(numtex) {
				nt = numtex.get(n);
				if(nt == null)
				    numtex.put(n, nt = Text.render("x" + n).tex());
			    }
			    g.image(nt, Coord.of(sz.x - nt.sz().x - UI.scale(6), (sz.y - nt.sz().y) / 2));
			}
		    }
		});
	}
    }

    private JunkWindow(GameUI gui) {
	super(Coord.z, "Junk items");
	this.gui = gui;
	int w = UI.scale(300), h = UI.scale(130);
	Widget prev = add(new Label("Junk list (removed by \"Drop junk\"):"), 0, 0);
	junkl = add(new TypeList(Coord.of(w, h), true), prev.pos("bl").adds(0, 3));
	prev = add(new Button(UI.scale(130), "Remove selected").action(() -> {
		    if(junkl.sel != null)
			Junk.remove(junkl.sel.res);
		    junkl.change(null);
		    refresh();
	}), junkl.pos("bl").adds(0, 4));
	status = add(new Label(""), prev.pos("ur").adds(10, 3));
	prev = add(new Label("Items in your inventory (select, then add):"), prev.pos("bl").adds(0, 10));
	invl = add(new TypeList(Coord.of(w, h), false), prev.pos("bl").adds(0, 3));
	prev = add(new Button(UI.scale(130), "Add to junk list").action(() -> {
		    if(invl.sel != null)
			Junk.add(invl.sel.res, invl.sel.name);
		    invl.change(null);
		    refresh();
	}), invl.pos("bl").adds(0, 4));
	add(new Button(UI.scale(130), "Drop junk now").action(() -> JunkDrop.run(gui)), prev.pos("ur").adds(10, 0));
	pack();
	refresh();
    }

    private void refresh() {
	Inventory inv = gui.maininv;
	Map<String, Integer> cnt = new HashMap<>();
	Map<String, String> nm = new LinkedHashMap<>();
	if(inv != null)
	    Junk.scan(inv, cnt, nm);
	counts = cnt;
	List<Junk.Entry> l = new ArrayList<>();
	for(Map.Entry<String, String> e : nm.entrySet()) {
	    if(!Junk.is(e.getKey()))
		l.add(cache.computeIfAbsent(e.getKey(), k -> new Junk.Entry(k, e.getValue())));
	}
	l.sort(Comparator.comparing((Junk.Entry e) -> e.name.toLowerCase()));
	invshown = l;
	junkshown = Junk.all();
	int total = 0;
	for(Junk.Entry e : junkshown)
	    total += cnt.getOrDefault(e.res, 0);
	status.settext("Junk carried: " + total);
    }

    public void tick(double dt) {
	super.tick(dt);
	double now = Utils.rtime();
	if(now - last > 0.5) {
	    last = now;
	    refresh();
	}
    }

    /* Show or hide the window. */
    public static void toggle(GameUI gui) {
	if((inst == null) || (inst.parent == null)) {
	    inst = gui.add(new JunkWindow(gui), Utils.getprefc("wndc-junk", new Coord(UI.scale(300), UI.scale(120))));
	    inst.reqclose(() -> {Utils.setprefc("wndc-junk", inst.c); inst.hide();});
	    inst.raise();
	    gui.setfocus(inst);
	    return;
	}
	if(inst.visible()) {
	    Utils.setprefc("wndc-junk", inst.c);
	    inst.hide();
	} else {
	    inst.show();
	    inst.raise();
	    gui.setfocus(inst);
	}
    }
}
