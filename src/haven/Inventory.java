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
import static haven.PType.*;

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
    List<Pair<String, String>> orders = null;

    static {
	/* The Hearthlight slot, also for the game's own code that draws
	 * slots with this texture (sheds, granaries, tables...). */
	invsq = new TexI(HlDraw.fieldimg(sqsz.add(1, 1), HlTheme.slot, HlTheme.slotedge, 3));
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
	
    /* Sorting. The target layout puts the larger items first in reading
     * order and fills the single-slot items around them by name. The moves
     * are planned on a local copy of the grid and sent in bursts: taking an
     * item and dropping it on free space places it; dropping it on exactly
     * one other item swaps them, and the item that comes into the hand goes
     * on to its own place. A drop that would cover two or more items is
     * never sent; the item is put on free space instead. An item that has
     * been moved gets a new identity on the server, so it is not taken
     * again in the same burst; after each burst the sorter waits for the
     * inventory to settle and plans again from what it shows. */
    private class SortItem {
	final WItem w;
	final Coord sz;
	Coord cur, tgt;
	final String name, res;
	final double q;

	SortItem(WItem w, Coord sz, Coord cur, String name, String res) {
	    this.w = w; this.sz = sz; this.cur = cur; this.name = name; this.res = res;
	    double q = ItemQuality.of(w.item);
	    this.q = Double.isNaN(q) ? -1 : q;
	}
    }

    private class Sorter {
	private int bursts = 0, lastn = -1;
	/* With no free space to move the larger items, only the single-slot
	 * items are sorted, among the places they fill; they can always be
	 * swapped with each other. */
	private boolean smallonly = false;
	private double settle = 0, waitstart = 0;

	private Coord slots(WItem w) {
	    return(Coord.of(Math.max(1, (w.sz.x + 2) / sqsz.x), Math.max(1, (w.sz.y + 2) / sqsz.y)));
	}

	/* The items, or null while one of them is still loading. */
	private List<SortItem> items() {
	    List<SortItem> ret = new ArrayList<>();
	    for(WItem w : wmap.values()) {
		try {
		    if(w.item.spr() == null)
			return(null);
		    ItemInfo.Name inf = ItemInfo.find(ItemInfo.Name.class, w.item.info());
		    if(inf == null)
			return(null);
		    ret.add(new SortItem(w, slots(w), w.c.sub(1, 1).div(sqsz), inf.str.text.toLowerCase(), w.item.getres().name));
		} catch(Loading l) {
		    return(null);
		}
	    }
	    return(ret);
	}

	private boolean[][] blank() {
	    boolean[][] o = new boolean[isz.x][isz.y];
	    if(sqmask != null) {
		int mo = 0;
		for(int y = 0; y < isz.y; y++) {
		    for(int x = 0; x < isz.x; x++)
			o[x][y] = sqmask[mo++];
		}
	    }
	    return(o);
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

	private void mark(boolean[][] o, Coord p, Coord sz, boolean v) {
	    for(int y = p.y; y < p.y + sz.y; y++) {
		for(int x = p.x; x < p.x + sz.x; x++)
		    o[x][y] = v;
	    }
	}

	private Comparator<SortItem> order() {
	    return(Comparator.comparing((SortItem a) -> a.name).thenComparing(a -> a.res)
		   .thenComparing(a -> -a.q)
		   .thenComparing(a -> a.cur.y).thenComparing(a -> a.cur.x));
	}

	/* First fit in reading order; false if something does not fit. */
	private boolean pack(List<SortItem> l, boolean[][] o) {
	    for(SortItem it : l) {
		it.tgt = null;
		search: for(int y = 0; y < isz.y; y++) {
		    for(int x = 0; x < isz.x; x++) {
			Coord p = Coord.of(x, y);
			if(fits(o, p, it.sz)) {
			    it.tgt = p;
			    mark(o, p, it.sz, true);
			    break search;
			}
		    }
		}
		if(it.tgt == null)
		    return(false);
	    }
	    return(true);
	}

	private void plan(List<SortItem> all) {
	    List<SortItem> big = new ArrayList<>(), small = new ArrayList<>();
	    for(SortItem it : all)
		(((it.sz.x * it.sz.y) > 1) ? big : small).add(it);
	    big.sort(order());
	    small.sort(order());
	    List<SortItem> l = new ArrayList<>(big);
	    l.addAll(small);
	    if(!smallonly && pack(l, blank()))
		return;
	    /* Fall back to leaving the larger items where they are. */
	    boolean[][] o = blank();
	    for(SortItem it : big) {
		it.tgt = it.cur;
		mark(o, it.cur, it.sz, true);
	    }
	    if(!pack(small, o)) {
		for(SortItem it : all)
		    it.tgt = it.cur;
	    }
	}

	private boolean overlaps(SortItem it, Coord p, Coord sz) {
	    return((it.cur.x < p.x + sz.x) && (p.x < it.cur.x + it.sz.x) && (it.cur.y < p.y + sz.y) && (p.y < it.cur.y + it.sz.y));
	}

	/* The moves of one burst, as {"take", item} and {"drop", coord}. */
	private List<Object[]> burst(List<SortItem> all) {
	    List<Object[]> msgs = new ArrayList<>();
	    List<SortItem> placed = new ArrayList<>(all);
	    Set<SortItem> moved = new HashSet<>();
	    List<SortItem> todo = new ArrayList<>(all);
	    todo.sort(Comparator.comparing((SortItem a) -> a.tgt.y).thenComparing(a -> a.tgt.x));
	    for(SortItem first : todo) {
		if(first.cur.equals(first.tgt) || moved.contains(first))
		    continue;
		placed.remove(first);
		msgs.add(new Object[] {"take", first});
		SortItem hand = first;
		while(hand != null) {
		    List<SortItem> under = new ArrayList<>();
		    for(SortItem it : placed) {
			if(overlaps(it, hand.tgt, hand.sz))
			    under.add(it);
		    }
		    if(under.size() <= 1) {
			msgs.add(new Object[] {"drop", hand.tgt});
			hand.cur = hand.tgt;
			placed.add(hand);
			moved.add(hand);
			if(under.isEmpty()) {
			    hand = null;
			} else {
			    hand = under.get(0);
			    placed.remove(hand);
			}
		    } else {
			/* Put it on free space, away from the places still to fill. */
			boolean[][] o = blank();
			for(SortItem it : placed)
			    mark(o, it.cur, it.sz, true);
			boolean[][] pref = new boolean[isz.x][isz.y];
			for(int x = 0; x < isz.x; x++)
			    pref[x] = o[x].clone();
			for(SortItem it : all) {
			    if(!it.cur.equals(it.tgt) && (it != hand))
				mark(pref, it.tgt, it.sz, true);
			}
			Coord at = null;
			for(boolean[][] grid : new boolean[][][] {pref, o}) {
			    for(int y = isz.y - 1; (y >= 0) && (at == null); y--) {
				for(int x = isz.x - 1; (x >= 0) && (at == null); x--) {
				    if(fits(grid, Coord.of(x, y), hand.sz))
					at = Coord.of(x, y);
				}
			    }
			    if(at != null)
				break;
			}
			if(at == null)
			    return(null);
			msgs.add(new Object[] {"drop", at});
			hand.cur = at;
			placed.add(hand);
			moved.add(hand);
			hand = null;
		    }
		}
	    }
	    return(msgs);
	}

	private void finish(String err) {
	    sorter = null;
	    HlTasks.end("Sorting");
	    GameUI gui = getparent(GameUI.class);
	    if((err != null) && (gui != null))
		gui.error(err);
	}

	void tick() {
	    GameUI gui = getparent(GameUI.class);
	    if(gui == null)
		return;
	    double now = Utils.rtime();
	    /* Wait until the hand is empty and the inventory has stopped changing. */
	    if(waitstart == 0)
		waitstart = now;
	    if(now - waitstart > 6) {
		finish("Sorting stopped: the inventory did not settle.");
		return;
	    }
	    if(!gui.hand.isEmpty() || (wmap.size() != lastn)) {
		lastn = wmap.size();
		settle = now + 0.3;
		return;
	    }
	    if(now < settle)
		return;
	    if(HlUtil.cursor(gui) != null) {
		/* a click on an item would now eat it, study it ... */
		finish("Sorting stopped: the cursor changed.");
		return;
	    }
	    List<SortItem> all = items();
	    if(all == null)
		return;
	    plan(all);
	    boolean done = true;
	    for(SortItem it : all) {
		if(!it.cur.equals(it.tgt))
		    done = false;
	    }
	    if(done) {
		finish(null);
		return;
	    }
	    if(++bursts > 12) {
		finish("Sorting stopped: could not finish.");
		return;
	    }
	    List<Object[]> msgs = burst(all);
	    if((msgs == null) && !smallonly) {
		smallonly = true;
		gui.ui.msg("No free space: sorting only the single-slot items.", java.awt.Color.WHITE, null);
		/* The failed plan moved the items on its copy; read them again. */
		all = items();
		if(all == null)
		    return;
		plan(all);
		boolean left = false;
		for(SortItem it : all) {
		    if(!it.cur.equals(it.tgt))
			left = true;
		}
		if(!left) {
		    finish(null);
		    return;
		}
		msgs = burst(all);
	    }
	    if((msgs == null) || msgs.isEmpty()) {
		finish("Not enough free space to sort.");
		return;
	    }
	    for(Object[] m : msgs) {
		if(m[0] == "take")
		    ((SortItem)m[1]).w.item.wdgmsg("take", sqsz.div(2));
		else
		    wdgmsg("drop", (Coord)m[1]);
	    }
	    lastn = -1;
	    settle = now + 0.3;
	    waitstart = 0;
	}
    }

    private Sorter sorter = null;

    public void sort() {
	GameUI gui = getparent(GameUI.class);
	if(gui == null)
	    return;
	if(sorter != null) {
	    sorter.finish(null);
	    return;
	}
	if(!HlUtil.plainhand(gui, "sorting"))
	    return;
	if(HlTasks.begin(gui, "Sorting", () -> {Sorter s = sorter; if(s != null) s.finish("Sorting stopped.");}))
	    sorter = new Sorter();
    }

    public boolean sorting() {
	return(sorter != null);
    }

    public void tick(double dt) {
	super.tick(dt);
	Sorter s = sorter;
	if(s != null)
	    s.tick();
	if(bar != null)
	    clearbelow();
    }

    /* What the server puts in the window under the inventory (a table's
     * hunger modifier and food event bonus) would lie under the search
     * bar: it is moved down, below the bar, once. */
    private final Set<Widget> movedbelow = Collections.newSetFromMap(new WeakHashMap<>());

    private void clearbelow() {
	if((parent == null) || (bar.parent != parent))
	    return;
	int bot = c.y + sz.y;
	int dy = bar.sz.y + UI.scale(4);
	boolean moved = false;
	for(Widget w = parent.child; w != null; w = w.next) {
	    if((w == this) || (w == bar) || (w == list) || !w.visible() || movedbelow.contains(w))
		continue;
	    /* below the inventory, and across the bar's width */
	    if((w.c.y >= bot) && (w.c.y < bar.c.y + bar.sz.y) && (w.c.x < bar.c.x + bar.sz.x) && (w.c.x + w.sz.x > bar.c.x)) {
		w.c = w.c.add(0, dy);
		movedbelow.add(w);
		moved = true;
	    }
	}
	if(moved) {
	    /* what was under those comes down with them */
	    for(Widget w = parent.child; w != null; w = w.next) {
		if((w != this) && (w != bar) && (w != list) && !movedbelow.contains(w) && (w.c.y >= bar.c.y + bar.sz.y)) {
		    w.c = w.c.add(0, dy);
		    movedbelow.add(w);
		}
	    }
	    parent.pack();
	}
    }

    /* A container closed while it is sorted: end the task, or
     * it would stay "running" and keep every other one from starting. */
    public void destroy() {
	Sorter s = sorter;
	if(s != null)
	    s.finish(null);
	super.destroy();
    }

    /* Lowercased search text; items whose name does not contain it are dimmed. */
    public String filter = "";
    public HlInvBar bar = null;
    /* The list of what the inventory holds, beside it; and the items that
     * a hovered row of the list outlines. */
    public HlInvList list = null;
    public volatile Set<GItem> highlight = null;
    public static volatile boolean showlist = Utils.getprefb("hl-invlist", false);

    public void togglelist() {
	showlist = (list == null);
	Utils.setprefb("hl-invlist", showlist);
	setlist(showlist);
    }

    public void setlist(boolean on) {
	if(on && (list == null) && (parent != null)) {
	    list = parent.add(new HlInvList(this, sz.y), c.add(sz.x + UI.scale(6), 0));
	} else if(!on && (list != null)) {
	    ui.destroy(list);
	    list = null;
	    highlight = null;
	}
	layoutextras();
    }

    /* Place the list beside and the bar under the inventory, and fit the window. */
    private void layoutextras() {
	if(list != null) {
	    list.c = c.add(sz.x + UI.scale(6), 0);
	    list.resize(Coord.of(HlInvList.width, sz.y));
	}
	if(bar != null) {
	    bar.fit();
	    bar.c = c.add(0, this.sz.y + UI.scale(4));
	}
	if(parent != null)
	    parent.pack();
    }

    public boolean matches(GItem item) {
	/* the palette's fep:/att: search shows its matches in place */
	java.util.function.Predicate<GItem> sf = HlPalette.statfilter;
	if((sf != null) && !sf.test(item))
	    return(false);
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

    /* Containers with fewer slots than this get no button row. */
    public static final int SMALLINV = 12;

    /* The search and sort bar under the inventory, in the same window. */
    public void addbar() {
	if((bar != null) || (parent == null))
	    return;
	bar = parent.add(new HlInvBar(this), c.add(0, sz.y + UI.scale(4)));
	if(showlist)
	    setlist(true);
	else
	    layoutextras();
    }

    protected void added() {
	super.added();
	/* Containers arrive in plain server-made windows. Stations such as
	 * drying frames, fireplaces or kilns have only a few slots and do not
	 * need the search, list and sort buttons. */
	if((parent != null) && (parent.getClass() == Window.class) && (HlOpts.smallinvbar || ((isz.x * isz.y) >= SMALLINV)))
	    addbar();
    }

    public void resize(Coord sz) {
	super.resize(sz);
	if((bar != null) || (list != null))
	    layoutextras();
    }

    public Inventory(Coord sz) {
	super(sqsz.mul(sz).add(1, 1));
	isz = sz;
    }
    
    private Coord ccc = null;
    private void compactmenu(Coord c) {
	if(!orders.isEmpty()) {
	    SListMenu.of(UI.scale(250, 120), orders, o -> o.b, o -> wdgmsg("compact", o.a))
		.addat(this, c.add(UI.scale(5, 5))).tick(0);
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	if((ev.b == 3) && ui.modshift) {
	    if(ev.propagate(this))
		return(true);
	    if(orders == null) {
		ccc = ev.c;
		wdgmsg("compact");
	    } else {
		compactmenu(ev.c);
	    }
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	if(ui.modshift) {
	    Inventory minv = getparent(GameUI.class).maininv;
	    if(minv != this) {
		if((ev.a < 0) && HlOpts.studylock && (parent instanceof SAttrWnd))
		    ui.error("The study is locked. Untick \"Lock study\" to take curiosities out.");
		else if(ev.a < 0)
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
	    isz = COORD.of(args[0]);
	    resize(invsq.sz().add(UI.scale(new Coord(-1, -1))).mul(isz).add(UI.scale(new Coord(1, 1))));
	    sqmask = null;
	} else if(msg == "mask") {
	    boolean[] nmask;
	    if(args[0] == null) {
		nmask = null;
	    } else {
		nmask = new boolean[isz.x * isz.y];
		byte[] raw = BYTES.of(args[0]);
		for(int i = 0; i < isz.x * isz.y; i++)
		    nmask[i] = (raw[i >> 3] & (1 << (i & 7))) != 0;
	    }
	    this.sqmask = nmask;
	} else if(msg == "mode") {
	    dropul = !BOOL.of(args[0]);
	} else if(msg == "orders") {
	    List<Pair<String, String>> orders = new ArrayList<>();
	    for(int i = 0; i < args.length; i += 2)
		orders.add(new Pair<>(STR.of(args[i + 0]), STR.of(args[i + 1])));
	    Collections.sort(orders, (a, b) -> a.b.compareTo(b.b));
	    this.orders = orders;
	    if(ccc != null) {
		compactmenu(ccc);
		ccc = null;
	    }
	} else {
	    super.uimsg(msg, args);
	}
    }
}
