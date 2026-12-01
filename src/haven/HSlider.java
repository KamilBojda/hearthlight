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

public class HSlider extends Widget {
    static final Tex sflarp = Resource.loadtex("gfx/hud/sflarp");
    static final Tex schain;
    static final int chcut = UI.scale(7);
    public int val, min, max;
    private UI.Grab drag = null;

    static {
	BufferedImage vc = Resource.loadsimg("gfx/hud/schain");
	BufferedImage hc = TexI.mkbuf(new Coord(vc.getHeight(), vc.getWidth()));
	for(int y = 0; y < vc.getHeight(); y++) {
	    for(int x = 0; x < vc.getWidth(); x++)
		hc.setRGB(y, x, vc.getRGB(x, y));
	}
	schain = new TexI(hc);
    }

    public HSlider(int w, int min, int max, int val) {
	super(new Coord(w, sflarp.sz().y));
	this.val = val;
	this.min = min;
	this.max = max;
    }

    public void draw(GOut g) {
	int th = Math.max(2, UI.scale(4)), hw = UI.scale(9);
	int fx = ((sz.x - hw) * (val - min)) / Math.max(1, max - min);
	int cy = (sz.y - th) / 2;
	HlDraw.field(g, Coord.of(0, cy), Coord.of(sz.x, th), HlTheme.slot, HlTheme.slotedge, 2);
	g.chcolor(HlTheme.alpha(HlTheme.accent, 200));
	g.frect(Coord.of(1, cy + 1), Coord.of(Math.max(0, fx + (hw / 2)), Math.max(1, th - 2)));
	g.chcolor();
	HlDraw.panel(g, Coord.of(fx, 0), Coord.of(hw, sz.y), HlTheme.hot, HlTheme.accent, HlDraw.darker(HlTheme.accent, 0.4), 4, false);
    }
    
    private void update(Coord c) {
	double a = (double)(c.x - (sflarp.sz().x / 2)) / (double)(sz.x - sflarp.sz().x);
	if(a < 0)
	    a = 0;
	if(a > 1)
	    a = 1;
	int nval = (int)Math.round(a * (max - min)) + min;
	if(val != nval) {
	    val = nval;
	    changed();
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.b != 1)
	    return(super.mousedown(ev));
	drag = ui.grabmouse(this);
	update(ev.c);
	return(true);
    }
    
    public void mousemove(MouseMoveEvent ev) {
	super.mousemove(ev);
	if(drag != null)
	    update(ev.c);
    }
    
    public boolean mouseup(MouseUpEvent ev) {
	if(ev.b != 1)
	    return(super.mouseup(ev));
	if(drag == null)
	    return(super.mouseup(ev));
	drag.remove();
	drag = null;
	fchanged();
	return(true);
    }

    public void changed() {}
    public void fchanged() {}
    
    public void resize(int w) {
	super.resize(new Coord(w, sflarp.sz().y));
    }
}
