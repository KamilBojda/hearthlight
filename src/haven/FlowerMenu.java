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
import java.awt.Font;
import static java.lang.Math.PI;

public class FlowerMenu extends Widget {
    public static final Color pink = new Color(255, 0, 128);
    public static final Color ptc = HlTheme.text;
    public static final Text.Foundry ptf = new Text.Foundry(Text.dfont, 12);
    public static final IBox pbox = Window.wbox;
    public static final Tex pbg = Window.bg;
    public static final int ph = UI.scale(30), ppl = 8;
    public Petal[] opts;
    private UI.Grab mg, kg;
    /* Hearthlight: the options as a numbered list at the cursor instead
     * of the flower (HlOpts.flowerlist). */
    private final boolean list = HlOpts.flowerlist;
    private static final Text.Foundry numf = new Text.Foundry(Text.dfont, 11);

    @RName("sm")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    String[] opts = new String[args.length];
	    for(int i = 0; i < args.length; i++)
		opts[i] = (String)args[i];
	    return(new FlowerMenu(opts));
	}
    }

    public class Petal extends Widget {
	public String name;
	public double ta, tr;
	public int num;
	private Text text;
	private double a = 1;

	private Text numt = null;

	public Petal(String name) {
	    super(Coord.z);
	    this.name = name;
	    text = ptf.render(name, ptc);
	    resize(text.sz().x + UI.scale(25), ph);
	}

	public void draw(GOut g) {
	    if(list) {
		drawrow(g);
		return;
	    }
	    g.chcolor(new Color(255, 255, 255, (int)(255 * a)));
	    HlDraw.panel(g, Coord.z, sz, HlDraw.lighter(HlTheme.bg, 0.06), HlTheme.bg2, HlTheme.edge, 5, false);
	    g.image(text.tex(), sz.div(2).sub(text.sz().div(2)));
	    g.chcolor();
	}

	/* A row of the list: the key, then the name; lit under the mouse. */
	private void drawrow(GOut g) {
	    boolean hover = (ui != null) && ui.mc.sub(rootpos()).isect(Coord.z, sz);
	    g.chcolor(hover ? HlDraw.lighter(HlTheme.bg2, 0.12) : HlTheme.bg2);
	    g.frect(Coord.z, sz);
	    g.chcolor();
	    if(num < 10) {
		if(numt == null)
		    numt = numf.render(Integer.toString((num + 1) % 10), HlTheme.hot);
		g.image(numt.tex(), Coord.of(UI.scale(7), (sz.y - numt.sz().y) / 2));
	    }
	    g.image(text.tex(), Coord.of(UI.scale(22), (sz.y - text.sz().y) / 2));
	    /* The list's frame: the sides, the top of the first row and the
	     * bottom of the last. */
	    g.chcolor(HlTheme.edge);
	    g.line(Coord.z, Coord.of(0, sz.y), 1);
	    g.line(Coord.of(sz.x - 1, 0), Coord.of(sz.x - 1, sz.y), 1);
	    if(num == 0)
		g.line(Coord.z, Coord.of(sz.x, 0), 1);
	    if(num == opts.length - 1)
		g.line(Coord.of(0, sz.y - 1), Coord.of(sz.x, sz.y - 1), 1);
	    g.chcolor();
	}

	public void move(Coord c) {
	    this.c = c.sub(sz.div(2));
	}

	public void move(double a, double r) {
	    move(Coord.sc(a, r));
	}

	public boolean mousedown(MouseDownEvent ev) {
	    choose(this);
	    return(true);
	}

	public Area ta(Coord tc) {
	    return(Area.sized(tc.sub(sz.div(2)), sz));
	}

	public Area ta(double a, double r) {
	    return(ta(Coord.sc(a, r)));
	}
    }

    private static double nxf(double a) {
	return(-1.8633 * a * a + 2.8633 * a);
    }

    public class Opening extends NormAnim {
	Opening() {super(0.25);}
	
	public void ntick(double s) {
	    double ival = 0.8;
	    double off = (opts.length == 1) ? 0.0 : ((1.0 - ival) / (opts.length - 1));
	    for(int i = 0; i < opts.length; i++) {
		Petal p = opts[i];
		double a = Utils.clip((s - (off * i)) * (1.0 / ival), 0, 1);
		double b = nxf(a);
		p.move(p.ta + ((1 - b) * PI), p.tr * b);
		p.a = a;
	    }
	}
    }

    public class Chosen extends NormAnim {
	Petal chosen;
		
	Chosen(Petal c) {
	    super(0.75);
	    chosen = c;
	}
		
	public void ntick(double s) {
	    double ival = 0.8;
	    double off = ((1.0 - ival) / (opts.length - 1));
	    for(int i = 0; i < opts.length; i++) {
		Petal p = opts[i];
		if(p == chosen) {
		    if(s > 0.6) {
			p.a = 1 - ((s - 0.6) / 0.4);
		    } else if(s < 0.3) {
			double a = nxf(s / 0.3);
			p.move(p.ta, p.tr * (1 - a));
		    }
		} else {
		    if(s > 0.3) {
			p.a = 0;
		    } else {
			double a = s / 0.3;
			a = Utils.clip((a - (off * i)) * (1.0 / ival), 0, 1);
			p.a = 1 - a;
		    }
		}
	    }
	    if(s == 1.0)
		ui.destroy(FlowerMenu.this);
	}
    }

    public class Cancel extends NormAnim {
	Cancel() {super(0.25);}

	public void ntick(double s) {
	    double ival = 0.8;
	    double off = (opts.length == 1) ? 0.0 : ((1.0 - ival) / (opts.length - 1));
	    for(int i = 0; i < opts.length; i++) {
		Petal p = opts[i];
		double a = Utils.clip((s - (off * i)) * (1.0 / ival), 0, 1);
		double b = 1.0 - nxf(1.0 - a);
		p.move(p.ta + (b * PI), p.tr * (1 - b));
		p.a = 1 - a;
	    }
	    if(s == 1.0)
		ui.destroy(FlowerMenu.this);
	}
    }

    private void organize(Petal[] opts) {
	Area bounds = parent.area().xl(c.inv());
	int l = 1, p = 0, i = 0, mp = 0, ml = 1, t = 0, tt = -1;
	boolean muri = false;
	while(i < opts.length) {
	    place: {
		double ta = (PI / 2) - (p * (2 * PI / (l * ppl)));
		double tr = UI.scale(75) + (UI.scale(50) * (l - 1));
		if(!muri && !bounds.contains(opts[i].ta(ta, tr))) {
		    if(tt < 0) {
			tt = ppl * l;
			t = 1;
			mp = p;
			ml = l;
		    } else if(++t >= tt) {
			muri = true;
			p = mp;
			l = ml;
			continue;
		    }
		    break place;
		}
		tt = -1;
		opts[i].ta = ta;
		opts[i].tr = tr;
		i++;
	    }
	    if(++p >= (ppl * l)) {
		l++;
		p = 0;
	    }
	}
    }

    /* Hearthlight: Ctrl+right-click on an object or an item is sent as a
     * plain right-click, and the menu it opens is chosen at once when it
     * has only one option (#62). Every right-click sets this anew, so a
     * menu that comes from another click is never chosen. */
    private static double pickuntil = 0;

    /* At a right-click: the modifiers to send with it. */
    public static int rclick(UI ui, int mods) {
	if(HlOpts.ctrlpick && pickmods(mods)) {
	    pickuntil = Utils.rtime() + 2.0;
	    return(mods & ~UI.MOD_CTRL);
	}
	pickuntil = 0;
	return(mods);
    }

    /* A right-click sent by the client's own tools: what it opens is theirs. */
    public static void nopick() {
	pickuntil = 0;
    }

    /* Only Ctrl on its own: Shift+Ctrl and Alt+Ctrl right-clicks are the
     * game's own (Shift+Ctrl+right-click empties or makes item stacks), so
     * they reach the game as they are. */
    static boolean pickmods(int mods) {
	return(mods == UI.MOD_CTRL);
    }

    /* Whether a menu with these options is chosen at once. */
    static boolean autopick(int nopts, double now, double until) {
	return((nopts == 1) && (now < until));
    }

    public FlowerMenu(String... options) {
	super(Coord.z);
	opts = new Petal[options.length];
	for(int i = 0; i < options.length; i++) {
	    add(opts[i] = new Petal(options[i]));
	    opts[i].num = i;
	}
    }

    protected void added() {
	if(c.equals(-1, -1))
	    c = parent.ui.lcc;
	mg = ui.grabmouse(this);
	kg = ui.grabkeys(this);
	boolean pick = autopick(opts.length, Utils.rtime(), pickuntil);
	pickuntil = 0;
	if(pick) {
	    /* not shown: the server closes it once chosen */
	    hide();
	    picked = Utils.rtime();
	    wdgmsg("cl", 0, ui.modflags() & ~UI.MOD_CTRL);
	    return;
	}
	lay();
    }

    /* Chosen at once, and when; shown after all should the server not
     * close it, so that a hidden menu never keeps the mouse. */
    private double picked = -1;

    public void tick(double dt) {
	super.tick(dt);
	if((picked >= 0) && (Utils.rtime() - picked > 1.0)) {
	    picked = -1;
	    show();
	    lay();
	}
    }

    private void lay() {
	if(list) {
	    layoutlist();
	    return;
	}
	organize(opts);
	new Opening().ntick(0);
    }

    /* The rows under and to the right of the cursor, kept on the screen. */
    private void layoutlist() {
	int w = 0, rh = UI.scale(24);
	for(Petal p : opts)
	    w = Math.max(w, p.text.sz().x + UI.scale(32));
	int h = rh * opts.length;
	int off = UI.scale(4);
	int x = off, y = off;
	if(c.x + x + w > parent.sz.x)
	    x = Math.max(-c.x, parent.sz.x - c.x - w);
	if(c.y + y + h > parent.sz.y)
	    y = Math.max(-c.y, parent.sz.y - c.y - h);
	for(int i = 0; i < opts.length; i++) {
	    opts[i].resize(Coord.of(w, rh));
	    opts[i].c = Coord.of(x, y + (i * rh));
	    opts[i].a = 1;
	}
    }

    /* Done with the list: no closing animation. */
    private void closelist() {
	mg.remove();
	kg.remove();
	ui.destroy(this);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(!anims.isEmpty())
	    return(true);
	if(!ev.propagate(this))
	    choose(null);
	return(true);
    }

    public void uimsg(String msg, Object... args) {
	if(list && ((msg == "cancel") || (msg == "act"))) {
	    closelist();
	} else if(msg == "cancel") {
	    new Cancel();
	    mg.remove();
	    kg.remove();
	} else if(msg == "act") {
	    new Chosen(opts[Utils.iv(args[0])]);
	    mg.remove();
	    kg.remove();
	}
    }

    public void draw(GOut g) {
	super.draw(g, false);
    }

    public boolean keydown(KeyDownEvent ev) {
	if((ev.c >= '0') && (ev.c <= '9')) {
	    int opt = (ev.c == '0') ? 9 : (ev.c - '1');
	    if(opt < opts.length) {
		choose(opts[opt]);
		kg.remove();
	    }
	    return(true);
	} else if(key_esc.match(ev)) {
	    choose(null);
	    kg.remove();
	    return(true);
	}
	return(super.keydown(ev));
    }

    public void choose(Petal option) {
	if(option == null) {
	    wdgmsg("cl", -1);
	} else {
	    wdgmsg("cl", option.num, ui.modflags());
	}
    }
}
