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

import java.awt.image.BufferedImage;

public class ICheckBox extends ACheckBox {
    public final Tex up, down, hoverup, hoverdown;
    private final BufferedImage img;
    public boolean h;

    @RName("ichk")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    Tex up = Loading.waitfor(ui.sess.getresv(args[0])).flayer(Resource.imgc).tex();
	    Tex down = Loading.waitfor(ui.sess.getresv(args[1])).flayer(Resource.imgc).tex();
	    Tex hoverup = (args.length > 2) ? Loading.waitfor(ui.sess.getresv(args[1])).flayer(Resource.imgc).tex() : up;
	    Tex hoverdown = (args.length > 3) ? Loading.waitfor(ui.sess.getresv(args[1])).flayer(Resource.imgc).tex() : down;
	    ICheckBox ret = new ICheckBox(up, down, hoverup, hoverdown);
	    ret.canactivate = true;
	    return(ret);
	}
    }

    public ICheckBox(Tex up, Tex down, Tex hoverup, Tex hoverdown) {
	super(up.sz());
	this.up = up;
	this.down = down;
	this.hoverup = hoverup;
	this.hoverdown = hoverdown;
	if(up instanceof TexI)
	    this.img = ((TexI)up).back;
	else
	    this.img = null;
    }

    public ICheckBox(Tex up, Tex down, Tex hover) {
	this(up, down, hover, down);
    }

    public ICheckBox(Tex up, Tex down) {
	this(up, down, up);
    }

    private static final java.util.Map<String, String> icons = new java.util.HashMap<>();
    static {
	icons.put("gfx/hud/mmap/mark", "flagplus"); icons.put("gfx/hud/mmap/hmark", "eye");
	icons.put("gfx/hud/mmap/wnd", "window"); icons.put("gfx/hud/mmap/prov", "rlm");
    }
    /* A line icon drawn in place of the art. */
    public String icon = null;
    private int[] box = null;

    public ICheckBox(String base, String up, String down, String hoverup, String hoverdown) {
	this(Resource.loadtex(base + up), Resource.loadtex(base + down), Resource.loadtex(base + hoverup), Resource.loadtex(base + hoverdown));
	this.icon = icons.get(base);
    }
    public ICheckBox(String base, String up, String down, String hover) {
	this(Resource.loadtex(base + up), Resource.loadtex(base + down), Resource.loadtex(base + hover));
    }
    public ICheckBox(String base, String up, String down) {
	this(Resource.loadtex(base + up), Resource.loadtex(base + down));
    }

    public void draw(GOut g) {
	if((icon != null) && (img != null)) {
	    if(box == null)
		box = HlIcons.bbox(img);
	    Coord c = Coord.of(box[0], box[1]);
	    int d = Math.max(box[2], UI.scale(18));
	    if(state()) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 70));
		g.fellipse(c, Coord.of(d / 2, d / 2));
		g.chcolor();
	    }
	    HlIcons.draw(g, icon, c, (int)(d * 0.7), state() ? HlTheme.hot : (h ? HlTheme.accent : HlTheme.text));
	    super.draw(g);
	    return;
	}
	if(!state())
	    g.image(h ? hoverup : up, Coord.z);
	else
	    g.image(h ? hoverdown : down, Coord.z);
        super.draw(g);
    }

    public boolean checkhit(Coord c) {
	if(!c.isect(Coord.z, sz))
	    return(false);
	if((img == null) || img.getRaster().getNumBands() < 4)
	    return(true);
	return(img.getRaster().getSample(c.x, c.y, 3) >= 128);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if((ev.b == 1) && checkhit(ev.c)) {
	    click();
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	this.h = checkhit(ev.c);
    }
}
