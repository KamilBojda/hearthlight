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
    /* Hearthlight: in stockpile windows, a field to take a given number of
     * items (focused when the window opens), with Take and All. Taking is
     * the Shift+scroll transfer, one message per item (as KamiClient does). */
    private int rem = -1;
    private TextEntry nentry = null;
    private static final int rowh = UI.scale(28);
    private boolean row = false;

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
	super(defsz);
	this.res = res;
	setlabel(rem, av, bi);
	tooltip = new PaginaTip(res, true);
    }

    protected void added() {
	super.added();
	if(!(parent instanceof Window) || !"Stockpile".equals(((Window)parent).cap) || row)
	    return;
	row = true;
	resize(Coord.of(Math.max(defsz.x, UI.scale(44 + 4 + 56 + 4 + 44)), defsz.y + rowh));
	nentry = add(new TextEntry(UI.scale(44), "") {
		public void activate(String text) {
		    take(false);
		}
	    }, Coord.of(0, defsz.y + UI.scale(4)));
	nentry.settip("How many to take (Enter takes them)");
	Widget tb = add(new Button(UI.scale(56), "Take", false, () -> take(false)), nentry.pos("ur").adds(UI.scale(4), 0)).settip("Take this many from the pile");
	add(new Button(UI.scale(44), "All", false, () -> take(true)), tb.pos("ur").adds(UI.scale(4), 0)).settip("Take everything from the pile");
	parent.pack();
	/* Focus the field, and the window in the game screen. */
	setfocus(nentry);
	for(Widget w = this; w.parent != null; w = w.parent)
	    w.parent.setfocus(w);
    }

    private void take(boolean all) {
	int n;
	if(all) {
	    n = rem;
	} else {
	    try {
		n = Integer.parseInt(nentry.text().trim());
	    } catch(NumberFormatException e) {
		n = 0;
	    }
	    if(n <= 0) {
		ui.error("Enter how many to take.");
		return;
	    }
	}
	n = Math.min(n, rem);
	for(int i = 0; i < n; i++)
	    wdgmsg("xfer2", -1, KeyMatch.S);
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
