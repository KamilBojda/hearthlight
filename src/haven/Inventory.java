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
import java.awt.image.WritableRaster;

public class Inventory extends Widget implements DTarget {
    public static final Coord sqsz = UI.scale(new Coord(32, 32)).add(1, 1);
    public static final Tex invsq;

    /* An item slot in the Hearthlight style: a dark sunken square. */
    public static void drawsq(GOut g, Coord c) {
	HlDraw.slot(g, c, invsq.sz());
    }
    public boolean dropul = true;
    public Coord isz;
    public boolean[] sqmask = null;
    Map<GItem, WItem> wmap = new HashMap<GItem, WItem>();

    static {
	Coord sz = sqsz.add(1, 1);
	WritableRaster buf = PUtils.imgraster(sz);
	for(int i = 1, y = sz.y - 1; i < sz.x - 1; i++) {
	    buf.setSample(i, 0, 0, 20); buf.setSample(i, 0, 1, 28); buf.setSample(i, 0, 2, 21); buf.setSample(i, 0, 3, 167);
	    buf.setSample(i, y, 0, 20); buf.setSample(i, y, 1, 28); buf.setSample(i, y, 2, 21); buf.setSample(i, y, 3, 167);
	}
	for(int i = 1, x = sz.x - 1; i < sz.y - 1; i++) {
	    buf.setSample(0, i, 0, 20); buf.setSample(0, i, 1, 28); buf.setSample(0, i, 2, 21); buf.setSample(0, i, 3, 167);
	    buf.setSample(x, i, 0, 20); buf.setSample(x, i, 1, 28); buf.setSample(x, i, 2, 21); buf.setSample(x, i, 3, 167);
	}
	for(int y = 1; y < sz.y - 1; y++) {
	    for(int x = 1; x < sz.x - 1; x++) {
		buf.setSample(x, y, 0, 36); buf.setSample(x, y, 1, 52); buf.setSample(x, y, 2, 38); buf.setSample(x, y, 3, 125);
	    }
	}
	invsq = new TexI(PUtils.rasterimg(buf));
    }

    @RName("inv")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    return(new Inventory((Coord)args[0]));
	}
    }

    public void draw(GOut g) {
	Coord c = new Coord();
	int mo = 0;
	for(c.y = 0; c.y < isz.y; c.y++) {
	    for(c.x = 0; c.x < isz.x; c.x++) {
		if((sqmask != null) && sqmask[mo++]) {
		    g.chcolor(64, 64, 64, 255);
		    drawsq(g, c.mul(sqsz));
		    g.chcolor();
		} else {
		    drawsq(g, c.mul(sqsz));
		}
	    }
	}
	super.draw(g);
    }
	
    public class Sorter {
	private class Entry {
	    final WItem w;
	    final Coord size, cur;
	    final String name;
	    final double q;

	    Entry(WItem w) {
		this.w = w;
		this.size = Coord.of(Math.max(1, w.sz.x / sqsz.x), Math.max(1, w.sz.y / sqsz.y));
		this.cur = w.c.sub(1, 1).div(sqsz);
		String nm = "";
		try {
		    ItemInfo.Name inf = ItemInfo.find(ItemInfo.Name.class, w.item.info());
		    nm = (inf != null) ? inf.str.text : "";
		} catch(Loading l) {
		}
		this.name = nm.toLowerCase();
		this.q = 0;
	    }
	}

	private class Move {
	    final Entry e;
	    final Coord to;
	    Move(Entry e, Coord to) {this.e = e; this.to = to;}
	}

	private int phase = 0, steps = 0, total;
	private double deadline = 0, wait = 0;
	private Coord target;

	private boolean[][] occupancy(Collection<Entry> es, Entry skip) {
	    boolean[][] o = new boolean[isz.x][isz.y];
	    if(sqmask != null) {
		for(int y = 0; y < isz.y; y++) {
		    for(int x = 0; x < isz.x; x++)
			o[x][y] = sqmask[y * isz.x + x];
		}
	    }
	    for(Entry e : es) {
		if(e != skip)
		    mark(o, e.cur, e.size);
	    }
	    return(o);
	}

	private void mark(boolean[][] o, Coord p, Coord sz) {
	    for(int y = p.y; (y < p.y + sz.y) && (y < isz.y); y++) {
		for(int x = p.x; (x < p.x + sz.x) && (x < isz.x); x++)
		    o[x][y] = true;
	    }
	}

	private boolean fits(boolean[][] o, Coord p, Coord sz) {
	    if((p.x < 0) || (p.y < 0) || (p.x + sz.x > isz.x) || (p.y + sz.y > isz.y))
		return(false);
	    for(int y = p.y; y < p.y + sz.y; y++) {
		for(int x = p.x; x < p.x + sz.x; x++) {
		    if(o[x][y])
			return(false);
		}
	    }
	    return(true);
	}

	/* Every item must show and have its name known; a freshly dropped
	 * item has its information loading for a moment, and sorting on a
	 * stand-in name would plan a different layout every other step. */
	private boolean ready() {
	    for(WItem w : wmap.values()) {
		if(w.item.spr() == null)
		    return(false);
		try {
		    if(ItemInfo.find(ItemInfo.Name.class, w.item.info()) == null)
			return(false);
		} catch(Loading l) {
		    return(false);
		}
	    }
	    return(true);
	}

	/* The layouts seen so far; seeing one again means going in circles. */
	private final Set<String> seen = new HashSet<>();

	private String layoutkey() {
	    List<String> l = new ArrayList<>();
	    for(WItem w : wmap.values())
		l.add(w.item.getres().name + "@" + w.c);
	    Collections.sort(l);
	    return(String.join(";", l));
	}

	/* The next single move toward the sorted layout, null if sorted
	 * or if there is no way to proceed. */
	private Move next(boolean[] stuck) {
	    List<Entry> es = new ArrayList<>();
	    for(WItem w : wmap.values())
		es.add(new Entry(w));
	    List<Entry> order = new ArrayList<>(es);
	    /* Ties keep a fixed order (by resource), not the current place,
	     * so that the plan does not change as items move. */
	    order.sort(Comparator.<Entry, String>comparing(e -> e.name)
		       .thenComparing(e -> e.w.item.getres().name)
		       .thenComparing(e -> e.cur.y).thenComparing(e -> e.cur.x));
	    Map<Entry, Coord> plan = new HashMap<>();
	    boolean[][] pocc = occupancy(Collections.<Entry>emptyList(), null);
	    for(Entry e : order) {
		Coord at = null;
		search: for(int y = 0; y < isz.y; y++) {
		    for(int x = 0; x < isz.x; x++) {
			if(fits(pocc, Coord.of(x, y), e.size)) {
			    at = Coord.of(x, y);
			    break search;
			}
		    }
		}
		if(at == null) {
		    stuck[0] = true;
		    return(null);
		}
		mark(pocc, at, e.size);
		plan.put(e, at);
	    }
	    Entry blocked = null;
	    for(Entry e : order) {
		Coord t = plan.get(e);
		if(e.cur.equals(t))
		    continue;
		if(fits(occupancy(es, e), t, e.size))
		    return(new Move(e, t));
		if(blocked == null)
		    blocked = e;
	    }
	    if(blocked == null)
		return(null);
	    /* Everything misplaced is blocked: park an obstacle in a free
	     * spot, searching from the far corner. */
	    Coord t = plan.get(blocked);
	    for(Entry o : order) {
		if((o == blocked) || (o.cur.x >= t.x + blocked.size.x) || (t.x >= o.cur.x + o.size.x) ||
		   (o.cur.y >= t.y + blocked.size.y) || (t.y >= o.cur.y + o.size.y))
		    continue;
		boolean[][] occ = occupancy(es, o);
		for(int y = isz.y - 1; y >= 0; y--) {
		    for(int x = isz.x - 1; x >= 0; x--) {
			Coord at = Coord.of(x, y);
			if(!at.equals(o.cur) && fits(occ, at, o.size))
			    return(new Move(o, at));
		    }
		}
	    }
	    stuck[0] = true;
	    return(null);
	}

	private void finish(String err) {
	    sorter = null;
	    GameUI gui = getparent(GameUI.class);
	    if((err != null) && (gui != null))
		gui.error(err);
	}

	void start() {
	    GameUI gui = getparent(GameUI.class);
	    if((gui == null) || !gui.hand.isEmpty()) {
		finish("Put down the item in your hand before sorting.");
		return;
	    }
	    total = wmap.size();
	}

	void tick() {
	    GameUI gui = getparent(GameUI.class);
	    if(gui == null)
		return;
	    double now = Utils.rtime();
	    switch(phase) {
	    case 0: {
		if(now < wait)
		    return;
		if(!gui.hand.isEmpty()) {
		    finish("Sorting stopped: you picked up an item.");
		    return;
		}
		if(wmap.size() != total) {
		    if(deadline == 0)
			deadline = now + 3;
		    else if(now > deadline)
			finish("Sorting stopped: the inventory changed.");
		    return;
		}
		deadline = 0;
		if(!ready())
		    return;
		if(steps++ > (4 * total) + 10) {
		    finish("Sorting stopped: could not finish.");
		    return;
		}
		if(!seen.add(layoutkey())) {
		    finish("Sorting stopped: it was going in circles.");
		    return;
		}
		boolean[] stuck = {false};
		Move m = next(stuck);
		if(m == null) {
		    finish(stuck[0] ? "Not enough free space to sort." : null);
		    return;
		}
		target = m.to;
		m.e.w.item.wdgmsg("take", Coord.of(sqsz.x / 2, sqsz.y / 2));
		phase = 1;
		deadline = now + 3;
		break;
	    }
	    case 1:
		if(!gui.hand.isEmpty()) {
		    Inventory.this.wdgmsg("drop", target);
		    phase = 2;
		    deadline = now + 3;
		} else if(now > deadline) {
		    finish("Sorting stopped: the server did not respond.");
		}
		break;
	    case 2:
		if(gui.hand.isEmpty()) {
		    phase = 0;
		    deadline = 0;
		    wait = now + 0.1;
		} else if(now > deadline) {
		    finish("Sorting stopped: could not place an item.");
		}
		break;
	    }
	}
    }

    private Sorter sorter = null;
    public void sort() {
	if(sorter != null) {
	    sorter = null;
	    return;
	}
	sorter = new Sorter();
	sorter.start();
    }

    public boolean sorting() {
	return(sorter != null);
    }

    public void tick(double dt) {
	super.tick(dt);
	Sorter s = sorter;
	if(s != null)
	    s.tick();
    }

    /* Lowercased search text; items whose name does not contain it are dimmed. */
    public String filter = "";
    public HlInvBar bar = null;

    public boolean matches(GItem item) {
	if(filter.isEmpty())
	    return(true);
	try {
	    ItemInfo.Name inf = ItemInfo.find(ItemInfo.Name.class, item.info());
	    String nm = (inf != null) ? inf.str.text : item.getres().name;
	    return(nm.toLowerCase().contains(filter));
	} catch(Loading l) {
	    return(true);
	}
    }

    /* The search and sort bar under the inventory, in the same window. */
    public void addbar() {
	if((bar != null) || (parent == null))
	    return;
	bar = parent.add(new HlInvBar(this), c.add(0, sz.y + UI.scale(4)));
	parent.pack();
    }

    protected void added() {
	super.added();
	/* Containers arrive in plain server-made windows. */
	if((parent != null) && (parent.getClass() == Window.class))
	    addbar();
    }

    public void resize(Coord sz) {
	super.resize(sz);
	if(bar != null) {
	    bar.fit();
	    bar.c = c.add(0, this.sz.y + UI.scale(4));
	    if(parent != null)
		parent.pack();
	}
    }

    public Inventory(Coord sz) {
	super(sqsz.mul(sz).add(1, 1));
	isz = sz;
    }
    
    public boolean mousewheel(MouseWheelEvent ev) {
	if(ui.modshift) {
	    Inventory minv = getparent(GameUI.class).maininv;
	    if(minv != this) {
		if(ev.a < 0)
		    wdgmsg("invxf", minv.wdgid(), 1);
		else if(ev.a > 0)
		    minv.wdgmsg("invxf", this.wdgid(), 1);
	    }
	}
	return(true);
    }
    
    public void addchild(Widget child, Object... args) {
	add(child);
	Coord c = (Coord)args[0];
	if(child instanceof GItem) {
	    GItem i = (GItem)child;
	    wmap.put(i, add(new WItem(i), c.mul(sqsz).add(1, 1)));
	}
    }
    
    public void cdestroy(Widget w) {
	super.cdestroy(w);
	if(w instanceof GItem) {
	    GItem i = (GItem)w;
	    ui.destroy(wmap.remove(i));
	}
    }
    
    public boolean drop(Coord cc, Coord ul) {
	Coord dc;
	if(dropul)
	    dc = ul.add(sqsz.div(2)).div(sqsz);
	else
	    dc = cc.div(sqsz);
	wdgmsg("drop", dc);
	return(true);
    }
	
    public boolean iteminteract(Coord cc, Coord ul) {
	return(false);
    }
	
    public void uimsg(String msg, Object... args) {
	if(msg == "sz") {
	    isz = (Coord)args[0];
	    resize(invsq.sz().add(UI.scale(new Coord(-1, -1))).mul(isz).add(UI.scale(new Coord(1, 1))));
	    sqmask = null;
	} else if(msg == "mask") {
	    boolean[] nmask;
	    if(args[0] == null) {
		nmask = null;
	    } else {
		nmask = new boolean[isz.x * isz.y];
		byte[] raw = (byte[])args[0];
		for(int i = 0; i < isz.x * isz.y; i++)
		    nmask[i] = (raw[i >> 3] & (1 << (i & 7))) != 0;
	    }
	    this.sqmask = nmask;
	} else if(msg == "mode") {
	    dropul = !Utils.bv(args[0]);
	} else {
	    super.uimsg(msg, args);
	}
    }
}
