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
import java.awt.Font;

public class Charlist extends Widget {
    public static final Coord bsz = UI.scale(289, 96);
    private static final Text.Foundry nfnd = new Text.Foundry(Text.dfont.deriveFont(Font.BOLD), 18).aa(true);
    public static final Text.Furnace nf = new Text.Furnace() {
	    public Text render(String text) {return(nfnd.render(text, HlTheme.text));}
	};
    public static final Text.Furnace df = new Text.Furnace() {
	    public Text render(String text) {return(HlTheme.body.render(text, HlTheme.dim));}
	};
    public static final int margin = UI.scale(6);
    public static final int btnw = UI.scale(100);
    public final int height;
    public final IButton sau, sad;
    public final List<Char> chars = new ArrayList<Char>();
    public final Boxlist list;
    public Avaview avalink;
    private boolean dirty;
    private boolean showdisc;

    @RName("charlist")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    return(new Charlist(Utils.iv(args[0])));
	}
    }

    public Charlist(int height) {
	super(Coord.z);
	this.height = height;
	setcanfocus(true);
	sau = adda(new IButton("gfx/hud/buttons/csau", "u", "d", "o"), bsz.x / 2, 0, 0.5, 0)
	    .action(() -> scroll(-1));
	list = add(new Boxlist(height), 0, sau.c.y + sau.sz.y + margin);
	sad = adda(new IButton("gfx/hud/buttons/csad", "u", "d", "o"), bsz.x / 2, list.c.y + list.sz.y + margin, 0.5, 0)
	    .action(() -> scroll(1));
	sau.hide(); sad.hide();
	resize(new Coord(bsz.x, sad.c.y + sad.sz.y));
    }

    public static class Char {
	public final String name;
	public String disc;
	public Composited.Desc avadesc;
	public Resource.Resolver avamap;
	public Collection<ResData> avaposes;

	public Char(String name) {
	    this.name = name;
	}

	public void ava(Composited.Desc desc, Resource.Resolver resmap, Collection<ResData> poses) {
	    this.avadesc = desc;
	    this.avamap = resmap;
	    this.avaposes = poses;
	}
    }

    public class Charbox extends Widget {
	public final Char chr;
	public final Avaview ava;
	public final ILabel name, disc;

	public Charbox(Char chr) {
	    super(bsz);
	    this.chr = chr;
	    Widget avaf = adda(Frame.with(this.ava = new Avaview(Avaview.dasz, -1, "avacam"), false), Coord.of(sz.y / 2), 0.5, 0.5);
	    name = add(new ILabel(chr.name, nf), avaf.pos("ur").adds(5, 0));
	    disc = add(new ILabel("", df), name.pos("bl"));
	    adda(new Button(UI.scale(100), "Play"), pos("cbr").subs(10, 2), 1.0, 1.0).action(() -> Charlist.this.wdgmsg("play", chr.name));
	}

	public void tick(double dt) {
	    if(chr.avadesc != ava.avadesc)
		ava.pop(chr.avadesc, chr.avamap);
	    String sdisc = showdisc ? (chr.disc == null ? "" : chr.disc) : "";
	    if(!Utils.eq(sdisc, disc.text()))
		disc.settext(sdisc);
	}

	private boolean hover = false;

	public boolean mousehover(MouseHoverEvent ev, boolean on) {
	    hover = on;
	    return(super.mousehover(ev, on));
	}

	public void draw(GOut g) {
	    boolean sel = (list.sel == chr);
	    HlDraw.panel(g, Coord.z, sz, sel ? HlDraw.lighter(HlTheme.bg, 0.10) : (hover ? HlDraw.lighter(HlTheme.bg, 0.05) : HlTheme.bg),
			 HlTheme.bg2, sel ? HlTheme.accent : HlTheme.edge, HlTheme.radius, false);
	    if(sel) {
		g.chcolor(HlTheme.accent);
		g.frect(Coord.of(0, UI.scale(10)), Coord.of(UI.scale(3), sz.y - UI.scale(20)));
		g.chcolor();
	    }
	    super.draw(g);
	}

	public boolean mousedown(MouseDownEvent ev) {
	    list.change(chr);
	    return(super.mousedown(ev));
	}
    }

    public class Boxlist extends SListBox<Char, Charbox> {
	public Boxlist(int h) {
	    super(Coord.of(bsz.x, ((bsz.y + margin) * h) - margin), bsz.y, margin);
	}

	protected List<Char> items() {return(chars);}
	protected Charbox makeitem(Char chr, int idx, Coord sz) {return(new Charbox(chr));}

	protected void drawslot(GOut g, Char item, int idx, Area area) {}
	public boolean mousewheel(MouseWheelEvent ev) {return(false);}
	protected boolean unselect(int button) {return(false);}
	protected boolean autoscroll() {return(false);}

	public void change(Char chr) {
	    super.change(chr);
	    display(chr);
	    if((avalink != null) && (chr.avadesc != null)) {
		avalink.pop(chr.avadesc.clone(), chr.avamap);
		avalink.chposes(chr.avaposes, false);
	    }
	}
    }

    protected void added() {
	parent.setfocus(this);
    }

    private void checkdisc() {
	String one = null;
	boolean f = true;
	showdisc = false;
	synchronized(chars) {
	    for(Char c : chars) {
		if(f) {
		    one = c.disc;
		    f = false;
		} else {
		    if(!Utils.eq(one, c.disc)) {
			showdisc = true;
			break;
		    }
		}
	    }
	}
    }

    private int scrolltgt = -1;
    private double scrollval = -1;
    public void tick(double dt) {
	if(scrolltgt >= 0) {
	    if(scrollval < 0)
		scrollval = list.scrollval();
	    double d = scrollval - scrolltgt;
	    double nv = scrolltgt + (d * Math.pow(0.5, dt * 50));
	    if(Math.abs(nv - scrolltgt) < 1) {
		nv = scrolltgt;
		scrolltgt = -1;
		scrollval = -1;
	    }
	    list.scrollval((int)Math.round(scrollval = nv));
	}
	if(dirty) {
	    checkdisc();
	    dirty = false;
	}
	super.tick(dt);
    }

    public void scroll(int amount) {
	scrolltgt = Utils.clip(((scrolltgt < 0) ? list.scrollval() : scrolltgt) + ((bsz.y + margin) * amount), list.scrollmin(), list.scrollmax());
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	scroll(ev.a);
	return(true);
    }

    public void uimsg(String msg, Object... args) {
	if(msg == "add") {
	    Char c = new Char((String)args[0]);
	    if(args.length > 1) {
		Object[] rawdesc = (Object[])args[1];
		Collection<ResData> poses = new ArrayList<>();
		Composited.Desc desc = Composited.Desc.decode(ui.sess, rawdesc);
		Resource.Resolver map = new Resource.Resolver.ResourceMap(ui.sess, (Object[])args[2]);
		if(rawdesc.length > 3) {
		    Object[] rawposes = (Object[])rawdesc[3];
		    for(int i = 0; i < rawposes.length; i += 2)
			poses.add(new ResData(ui.sess.getresv(rawposes[i]), new MessageBuf((byte[])rawposes[i + 1])));
		}
		c.ava(desc, map, poses);
	    }
	    synchronized(chars) {
		chars.add(c);
		if(chars.size() > height) {
		    sau.show();
		    sad.show();
		}
		if(list.sel == null)
		    list.change(c);
	    }
	    dirty = true;
	} else if(msg == "ava") {
	    String cnm = (String)args[0];
	    Object[] rawdesc = (Object[])args[1];
	    Collection<ResData> poses = new ArrayList<>();
	    Composited.Desc ava = Composited.Desc.decode(ui.sess, rawdesc);
	    Resource.Resolver map = new Resource.Resolver.ResourceMap(ui.sess, (Object[])args[2]);
	    if(rawdesc.length > 3) {
		Object[] rawposes = (Object[])rawdesc[3];
		for(int i = 0; i < rawposes.length; i += 2)
		    poses.add(new ResData(ui.sess.getresv(rawposes[i]), new MessageBuf((byte[])rawposes[i + 1])));
	    }
	    synchronized(chars) {
		for(Char c : chars) {
		    if(c.name.equals(cnm)) {
			c.ava(ava, map, poses);
			dirty = true;
			break;
		    }
		}
	    }
	} else if(msg == "srv") {
	    String cnm = (String)args[0];
	    String disc = (String)args[1];
	    synchronized(chars) {
		for(Char c : chars) {
		    if(c.name.equals(cnm)) {
			c.disc = disc;
			dirty = true;
			break;
		    }
		}
	    }
	} else if(msg == "biggu") {
	    int id = Utils.iv(args[0]);
	    if(id < 0) {
		avalink = null;
	    } else {
		Widget tgt = ui.getwidget(id);
		if(tgt instanceof ProxyFrame)
		    avalink = (Avaview)((ProxyFrame)tgt).ch;
		else if(tgt instanceof Avaview)
		    avalink = (Avaview)tgt;
	    }
	} else {
	    super.uimsg(msg, args);
	}
    }

    public boolean keydown(KeyDownEvent ev) {
	if(ev.code == ev.awt.VK_UP) {
	    if(!chars.isEmpty())
		list.change(chars.get(Math.max(chars.indexOf(list.sel) - 1, 0)));
	    return(true);
	} else if(ev.code == ev.awt.VK_DOWN) {
	    if(!chars.isEmpty())
		list.change(chars.get(Math.min(chars.indexOf(list.sel) + 1, chars.size() - 1)));
	    return(true);
	} else if(ev.code == ev.awt.VK_ENTER) {
	    if(list.sel != null)
		wdgmsg("play", list.sel.name);
	    return(true);
	}
	return(super.keydown(ev));
    }
}
