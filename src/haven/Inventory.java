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
	
    /* Sorts the single-slot items by name in one go, the way KamiClient
     * does: the whole layout is planned once, then each misplaced item is
     * taken and dropped on its place. Dropping on an occupied slot swaps,
     * so the item that comes back into the hand goes on to its own place,
     * and so on. The server handles the messages in order, so nothing
     * needs to wait. Larger items stay where they are. */
    public void sort() {
	GameUI gui = getparent(GameUI.class);
	if((gui == null) || !gui.hand.isEmpty()) {
	    if(gui != null)
		gui.error("Put down the item in your hand before sorting.");
	    return;
	}
	boolean[][] grid = new boolean[isz.x][isz.y];
	if(sqmask != null) {
	    int mo = 0;
	    for(int y = 0; y < isz.y; y++) {
		for(int x = 0; x < isz.x; x++)
		    grid[x][y] = sqmask[mo++];
	    }
	}
	List<Object[]> items = new ArrayList<>();
	for(WItem w : wmap.values()) {
	    Coord lsz = Coord.of(Math.max(1, (w.sz.x + 2) / sqsz.x), Math.max(1, (w.sz.y + 2) / sqsz.y));
	    Coord loc = w.c.sub(1, 1).div(sqsz);
	    if((lsz.x * lsz.y) == 1) {
		String nm, rn;
		try {
		    ItemInfo.Name inf = ItemInfo.find(ItemInfo.Name.class, w.item.info());
		    rn = w.item.getres().name;
		    nm = (inf != null) ? inf.str.text.toLowerCase() : rn;
		} catch(Loading l) {
		    gui.error("Some items are still loading; try again in a moment.");
		    return;
		}
		items.add(new Object[] {w, loc, null, nm, rn});
	    } else {
		for(int x = 0; x < lsz.x; x++) {
		    for(int y = 0; y < lsz.y; y++) {
			if((loc.x + x < isz.x) && (loc.y + y < isz.y))
			    grid[loc.x + x][loc.y + y] = true;
		    }
		}
	    }
	}
	items.sort(Comparator.comparing((Object[] a) -> (String)a[3]).thenComparing(a -> (String)a[4]));
	int cx = -1, cy = 0;
	for(Object[] a : items) {
	    while(true) {
		if(++cx == isz.x) {
		    cx = 0;
		    if(++cy == isz.y)
			break;
		}
		if(!grid[cx][cy]) {
		    a[2] = Coord.of(cx, cy);
		    break;
		}
	    }
	    if(cy == isz.y)
		break;
	}
	for(Object[] a : items) {
	    if((a[2] == null) || a[1].equals(a[2]))
		continue;
	    ((WItem)a[0]).item.wdgmsg("take", sqsz.div(2));
	    Object[] hand = a;
	    int guard = items.size() + 1;
	    while((hand != null) && (guard-- > 0)) {
		wdgmsg("drop", (Coord)hand[2]);
		Object[] next = null;
		for(Object[] b : items) {
		    if((b != hand) && b[1].equals(hand[2])) {
			next = b;
			break;
		    }
		}
		hand[1] = hand[2];
		hand = next;
	    }
	}
    }

    public boolean sorting() {
	return(false);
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
