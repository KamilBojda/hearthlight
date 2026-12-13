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

public class VMeter extends LayerMeter {
    public static final Tex bg = Resource.loadtex("gfx/hud/vm-frame");
    public static final Tex fg = Resource.loadtex("gfx/hud/vm-tex");

    @RName("vm")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    return(new VMeter(decmeters(args, 0)));
	}
    }

    public VMeter(List<Meter> meters) {
	super(bg.sz());
	set(meters);
    }

    /* Hearthlight: a sunken field filled from the bottom in the meters'
     * colours (how full a compost bin, a trough... is). */
    public void draw(GOut g) {
	HlDraw.field(g, Coord.z, sz, HlTheme.slot, HlTheme.slotedge, 3);
	int in = UI.scale(3);
	int h = sz.y - (in * 2);
	for(Meter m : meters) {
	    int mh = (int)Math.round(h * Utils.clip(m.a, 0, 1));
	    if(mh <= 0)
		continue;
	    g.chcolor(m.c);
	    g.frect(Coord.of(in, sz.y - in - mh), Coord.of(sz.x - (in * 2), mh));
	    /* a lighter line on top of the fill */
	    g.chcolor(HlDraw.lighter(m.c, 0.35));
	    g.frect(Coord.of(in, sz.y - in - mh), Coord.of(sz.x - (in * 2), Math.min(mh, Math.max(1, UI.scale(1)))));
	}
	g.chcolor();
    }
}
