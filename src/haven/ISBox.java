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

public class ISBox extends Widget implements DTarget {
    public static final Color bgcol = new Color(43, 51, 44, 127);
    public static final IBox box = new IBox.Scaled("gfx/hud/bosq", "tl", "tr", "bl", "br", "el", "er", "et", "eb") {
	    public void draw(GOut g, Coord tl, Coord sz) {
		super.draw(g, tl, sz);
		g.chcolor(bgcol);
		g.frect(tl.add(ctloff()), sz.sub(cisz()));
		g.chcolor();
	    }
	};
    public static final Coord defsz = UI.scale(145, 42);
    public static final Text.Foundry lf = new Text.Foundry(Text.fraktur, 22, Color.WHITE).aa(true);
    private final Indir<Resource> res;
    private Text label;
    /* Hearthlight: the number of items in the pile, and a field to take a
     * given number of them (one at a time, as the scroll wheel does). */
    private int rem = -1;
    private TextEntry nentry;
    private int want = 0, taken = 0, lastrem = -1;
    private double lastsend = 0;
    private static final int rowh = UI.scale(28);

    @RName("isbox")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    Indir<Resource> res;
	    if(args[0] instanceof String)
		res = Resource.remote().load((String)args[0]);
	    else
		res = ui.sess.getresv(args[0]);
	    return(new ISBox(res, Utils.iv(args[1]), Utils.iv(args[2]), Utils.iv(args[3])));
	}
    }

    private void setlabel(int rem, int av, int bi) {
	this.rem = rem;
	if(bi < 0)
	    label = lf.renderf("%d/%d", rem, av);
	else
	    label = lf.renderf("%d/%d/%d", rem, av, bi);
    }

    public ISBox(Indir<Resource> res, int rem, int av, int bi) {
	super(Coord.of(Math.max(defsz.x, UI.scale(44 + 4 + 56 + 4 + 44)), defsz.y + rowh));
	this.res = res;
	setlabel(rem, av, bi);
	tooltip = new PaginaTip(res, true);
	nentry = add(new TextEntry(UI.scale(44), "") {
		public void activate(String text) {
		    take();
		}
	    }, Coord.of(0, defsz.y + UI.scale(4)));
	nentry.settip("How many to take");
	Widget tb = add(new Button(UI.scale(56), "Take", false, this::take), nentry.pos("ur").adds(UI.scale(4), 0)).settip("Take this many from the pile (Esc in the field stops)");
	add(new Button(UI.scale(44), "All", false, () -> {nentry.settext(Integer.toString(Math.max(0, this.rem))); take();}), tb.pos("ur").adds(UI.scale(4), 0)).settip("Take everything from the pile");
    }

    private void take() {
	int n;
	try {
	    n = Integer.parseInt(nentry.text().trim());
	} catch(NumberFormatException e) {
	    n = 0;
	}
	if(n <= 0) {
	    ui.error("Enter how many to take.");
	    return;
	}
	want = n;
	taken = 0;
	lastrem = -1;
	lastsend = 0;
    }

    public void tick(double dt) {
	super.tick(dt);
	if(want <= 0)
	    return;
	double now = Utils.rtime();
	if(lastrem >= 0) {
	    if(rem < lastrem) {
		taken += lastrem - rem;
		lastrem = -1;
	    } else if(now - lastsend > 1.0) {
		/* Nothing came: the pile is empty or the inventory is full. */
		want = 0;
		return;
	    } else {
		return;
	    }
	}
	if((taken >= want) || (rem == 0)) {
	    want = 0;
	    return;
	}
	lastrem = rem;
	lastsend = now;
	wdgmsg("xfer2", -1, 0);
    }

    public boolean keydown(KeyDownEvent ev) {
	if((want > 0) && (ev.code == java.awt.event.KeyEvent.VK_ESCAPE)) {
	    want = 0;
	    return(true);
	}
	return(super.keydown(ev));
    }

    public void draw(GOut g) {
	Coord sz = Coord.of(this.sz.x, defsz.y);
	box.draw(g, Coord.z, sz);
	try {
            Tex t = res.get().flayer(Resource.imgc).tex();
            Coord dc = Coord.of(UI.scale(6), (sz.y - t.sz().y) / 2);
            g.image(t, dc);
        } catch(Loading e) {}
        g.image(label.tex(), new Coord(UI.scale(40), (sz.y - label.sz().y) / 2));
	super.draw(g);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.propagate(this))
	    return(true);
	if(ev.c.y >= defsz.y)
	    return(super.mousedown(ev));
        if(ev.b == 1) {
            if(ui.modshift)
                wdgmsg("xfer");
            else
                wdgmsg("click");
            return(true);
        }
        return(super.mousedown(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	if(ev.c.y >= defsz.y)
	    return(super.mousewheel(ev));
	if(ev.a < 0)
	    wdgmsg("xfer2", -1, ui.modflags());
	if(ev.a > 0)
	    wdgmsg("xfer2", 1, ui.modflags());
	return(true);
    }

    public boolean drop(Coord cc, Coord ul) {
        wdgmsg("drop");
        return(true);
    }

    public boolean iteminteract(Coord cc, Coord ul) {
        wdgmsg("iact");
        return(true);
    }

    public void uimsg(String msg, Object... args) {
        if(msg == "chnum") {
            setlabel(Utils.iv(args[0]), Utils.iv(args[1]), Utils.iv(args[2]));
        } else {
            super.uimsg(msg, args);
        }
    }
}
