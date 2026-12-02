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

import haven.resutil.Curiosity;

import java.util.*;
import java.util.function.*;
import haven.render.*;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import haven.ItemInfo.AttrCache;
import static haven.ItemInfo.find;
import static haven.Inventory.sqsz;

public class WItem extends Widget implements DTarget {
    public static final Resource missing = Resource.local().loadwait("gfx/invobjs/missing");
    public final GItem item;
    private Resource cspr = null;
    private Message csdt = Message.nil;

    public WItem(GItem item) {
	super(sqsz);
	this.item = item;
    }

    public void drawmain(GOut g, GSprite spr) {
	spr.draw(g);
    }

    public class ItemTip implements Indir<Tex>, ItemInfo.InfoTip {
	private final List<ItemInfo> info;
	private final TexI tex;

	public ItemTip(List<ItemInfo> info, BufferedImage img) {
	    this.info = info;
	    if(img == null)
		throw(new Loading());
	    tex = new TexI(img);
	}

	public GItem item() {return(item);}
	public List<ItemInfo> info() {return(info);}
	public Tex get() {return(tex);}
    }

    public class ShortTip extends ItemTip {
	public ShortTip(List<ItemInfo> info) {super(info, ItemInfo.shorttip(info));}
    }

    public class LongTip extends ItemTip {
	public LongTip(List<ItemInfo> info) {super(info, ItemInfo.longtip(info));}
    }

    private double hoverstart, ttstamp = 0;
    private int ttcrev = 0;
    private String studystr = null;
    private Tex studytex = null;
    private ItemTip shorttip = null, longtip = null;
    private List<ItemInfo> ttinfo = null, ttshown = null;
    private boolean tthide = false;

    /* Stacks hold their items in a game-supplied ItemStack widget. */
    private boolean isstack() {
	Widget cont = item.contents;
	return((cont != null) && "haven.res.ui.stackinv.ItemStack".equals(cont.getClass().getName()));
    }

    public Object tooltip(Coord c, Widget prev) {
	double now = Utils.rtime();
	if(prev == this) {
	} else if(prev instanceof WItem) {
	    double ps = ((WItem)prev).hoverstart;
	    if(now - ps < 1.0)
		hoverstart = now;
	    else
		hoverstart = ps;
	} else {
	    hoverstart = now;
	}
	List<ItemInfo> info = item.info();
	if(info.size() < 1)
	    return(null);
	boolean hide = HlOpts.hidestackhelp && isstack();
	boolean stale = false;
	/* A curiosity's time left changes while it is studied. */
	if(HlOpts.curiorem && (ItemInfo.find(Curiosity.class, info) != null) && (now - ttstamp > 1.0)) {
	    ttstamp = now;
	    stale = true;
	}
	if(HlOpts.curiorev != ttcrev) {
	    ttcrev = HlOpts.curiorev;
	    stale = true;
	}
	if((info != ttinfo) || (hide != tthide) || stale) {
	    shorttip = longtip = null;
	    ttinfo = info;
	    tthide = hide;
	    ttshown = hide ? info.stream().filter(inf -> !((inf instanceof ItemInfo.Pagina) || "haven.res.ui.tt.keypag.KeyPagina".equals(inf.getClass().getName()))).collect(java.util.stream.Collectors.toList()) : info;
	}
	if(now - hoverstart < HlOpts.ttdelay(1.0)) {
	    if(shorttip == null)
		shorttip = new ShortTip(ttshown);
	    return(shorttip);
	} else {
	    if(longtip == null)
		longtip = new LongTip(ttshown);
	    return(longtip);
	}
    }

    private List<ItemInfo> info() {return(item.info());}
    public final AttrCache<Pipe.Op> rstate = new AttrCache<>(this::info, GItem.RStateInfo.combine);
    public final AttrCache<GItem.InfoOverlay<?>[]> itemols = new AttrCache<>(this::info, info -> {
	    ArrayList<GItem.InfoOverlay<?>> buf = new ArrayList<>();
	    for(ItemInfo inf : info) {
		if(inf instanceof GItem.OverlayInfo)
		    buf.add(GItem.InfoOverlay.create((GItem.OverlayInfo<?>)inf));
	    }
	    GItem.InfoOverlay<?>[] ret = buf.toArray(new GItem.InfoOverlay<?>[0]);
	    return(() -> ret);
	});
    public final AttrCache<Double> itemmeter = new AttrCache<>(this::info, AttrCache.map1(GItem.MeterInfo.class, minf -> minf::meter));

    private Widget contparent() {
	/* XXX: This is a bit weird, but I'm not sure what the alternative is... */
	Widget cont = getparent(GameUI.class);
	return((cont == null) ? cont = ui.root : cont);
    }

    private GSprite lspr = null;
    private Widget lcont = null;
    public void tick(double dt) {
	/* XXX: This is ugly and there should be a better way to
	 * ensure the resizing happens as it should, but I can't think
	 * of one yet. */
	GSprite spr = item.spr();
	if((spr != null) && (spr != lspr)) {
	    Coord sz = spr.sz();
	    resize(Coord.of(sqsz.x * ((sz.x + sqsz.x / 2) / sqsz.x),
			    sqsz.y * ((sz.y + sqsz.y / 2) / sqsz.y)));
	    lspr = spr;
	}
    }

    public void draw(GOut g) {
	GSprite spr = item.spr();
	if(spr != null) {
	    Coord sz = spr.sz();
	    g.defstate();
	    if(rstate.get() != null)
		g.usestate(rstate.get());
	    drawmain(g, spr);
	    g.defstate();
	    GItem.InfoOverlay<?>[] ols = itemols.get();
	    if(ols != null) {
		for(GItem.InfoOverlay<?> ol : ols)
		    ol.draw(g);
	    }
	    if(ItemQuality.show)
		ItemQuality.draw(g, sz, item);
	    Double meter = (item.meter > 0) ? Double.valueOf(item.meter / 100.0) : itemmeter.get();
	    if((meter != null) && (meter > 0)) {
		g.chcolor(255, 255, 255, 64);
		Coord half = sz.div(2);
		g.prect(half, half.inv(), half, meter * Math.PI * 2);
		g.chcolor();
		if(HlOpts.curiometer)
		    drawstudy(g, sz);
	    }
	} else {
	    g.image(missing.layer(Resource.imgc).tex(), Coord.z, sz);
	}
	if((parent instanceof Inventory) && !((Inventory)parent).matches(item)) {
	    g.chcolor(10, 7, 5, 175);
	    g.frect(Coord.z, sz);
	    g.chcolor();
	}
	if((parent instanceof Inventory) && (((Inventory)parent).highlight != null) && ((Inventory)parent).highlight.contains(item)) {
	    g.chcolor(HlTheme.alpha(HlTheme.hot, 220));
	    g.rect(Coord.z, sz.sub(1, 1));
	    g.chcolor();
	}
	double lit = HlPalette.litfor(item);
	if(lit > 0) {
	    /* Found through the palette: a pulsing amber outline. */
	    int al = (int)(140 + (100 * Math.sin(lit * Math.PI * 3)));
	    g.chcolor(HlTheme.alpha(HlTheme.hot, Utils.clip(al, 40, 255)));
	    g.rect(Coord.z, sz.sub(1, 1));
	    g.rect(Coord.of(1, 1), sz.sub(3, 3));
	    g.chcolor();
	}
    }

    /* The study time left, in real time, along the bottom of the icon. */
    private void drawstudy(GOut g, Coord sz) {
	Curiosity cur;
	try {
	    cur = ItemInfo.find(Curiosity.class, item.info());
	} catch(Loading l) {
	    return;
	}
	if(cur == null)
	    return;
	int rem = cur.remaining();
	if(rem < 0)
	    return;
	String str = Curiosity.shorttime(rem);
	if(!str.equals(studystr)) {
	    if(studytex != null)
		studytex.dispose();
	    studytex = new TexI(Utils.outline2(HlTheme.label.render(str, java.awt.Color.WHITE).img, java.awt.Color.BLACK));
	    studystr = str;
	}
	g.chcolor(8, 8, 8, 110);
	g.frect(Coord.of(0, sz.y - studytex.sz().y - 1), Coord.of(sz.x, studytex.sz().y + 1));
	g.chcolor();
	g.aimage(studytex, Coord.of(sz.x / 2, sz.y), 0.5, 1.0);
    }

    /* Stacks between the inventory and the container opened last (or
     * from a container to the inventory). Shift+click moves the whole stack
     * and keeps it stacked: it is picked up and put into a free place of
     * the other inventory, as a drag would. Ctrl+Shift+click moves one item
     * out of the stack ("invxf", the stack's own message behind
     * Shift+scroll). False if this is not a stack or there is nowhere to
     * move it. */
    private boolean transferstack(boolean whole, Coord c) {
	if(!isstack())
	    return(false);
	GameUI gui = getparent(GameUI.class);
	if((gui == null) || (gui.maininv == null))
	    return(false);
	Inventory target = null;
	if(parent == gui.maininv) {
	    for(Widget w = gui.child; w != null; w = w.next) {
		if((w.getClass() != Window.class) || !w.visible())
		    continue;
		for(Widget ch = w.child; ch != null; ch = ch.next) {
		    if(ch instanceof Inventory)
			target = (Inventory)ch;
		}
	    }
	} else if(parent instanceof Inventory) {
	    target = gui.maininv;
	}
	if(target == null)
	    return(false);
	if(!whole) {
	    item.contents.wdgmsg("invxf", target.wdgid(), 1);
	    return(true);
	}
	if(!gui.hand.isEmpty()) {
	    gui.error("Empty your hand to move a whole stack.");
	    return(true);
	}
	Coord spot = target.freespot(HlUtil.cells(this));
	if(spot == null) {
	    gui.error("There is no room for the stack.");
	    return(true);
	}
	item.wdgmsg("take", c);
	target.wdgmsg("drop", spot);
	return(true);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.b == 1) {
	    if(ui.modshift) {
		int n = ui.modctrl ? -1 : 1;
		if(!transferstack(!ui.modctrl, ev.c))
		    item.wdgmsg("transfer", ev.c, n);
	    } else if(ui.modctrl) {
		int n = ui.modmeta ? -1 : 1;
		item.wdgmsg("drop", ev.c, n);
	    } else {
		item.wdgmsg("take", ev.c);
	    }
	    return(true);
	} else if(ev.b == 3) {
	    item.wdgmsg("iact", ev.c, ui.modflags());
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public boolean drop(Coord cc, Coord ul) {
	return(false);
    }

    public boolean iteminteract(Coord cc, Coord ul) {
	item.wdgmsg("itemact", ui.modflags());
	return(true);
    }

    public boolean mousehover(MouseHoverEvent ev, boolean on) {
	if(on && (item.contents != null)) {
	    item.hovering(this);
	    return(true);
	}
	return(super.mousehover(ev, on));
    }
}
