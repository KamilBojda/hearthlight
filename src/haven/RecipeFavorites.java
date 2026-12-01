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
import java.awt.*;
import java.awt.image.BufferedImage;
import haven.MenuGrid.PagButton;

/* The set of actions and recipes the player has starred, kept in the
 * client preferences by resource name. */
public class RecipeFavorites {
    private static final String pref = "recipe-favorites";
    private static final Set<String> favs = new HashSet<>();
    public static volatile boolean only = Utils.getprefb("recipe-favonly", false);

    static {
	favs.addAll(Utils.getprefsl(pref, new String[0]));
    }

    public static boolean is(PagButton btn) {
	synchronized(favs) {
	    return(favs.contains(btn.res.name));
	}
    }

    public static void toggle(PagButton btn) {
	synchronized(favs) {
	    if(!favs.remove(btn.res.name))
		favs.add(btn.res.name);
	    Utils.setprefsl(pref, favs);
	}
    }

    public static java.util.List<String> all() {
	synchronized(favs) {
	    java.util.List<String> ret = new ArrayList<>(favs);
	    Collections.sort(ret);
	    return(ret);
	}
    }

    public static void only(boolean val) {
	only = val;
	Utils.setprefb("recipe-favonly", val);
    }

    private static Tex mkstar(Color fill, Color line) {
	int s = UI.scale(14);
	BufferedImage img = TexI.mkbuf(Coord.of(s, s));
	Graphics2D g = img.createGraphics();
	g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	Polygon p = new Polygon();
	double cx = s / 2.0, cy = s / 2.0 + 0.5, ro = s / 2.0 - 1, ri = ro * 0.4;
	for(int i = 0; i < 10; i++) {
	    double a = -Math.PI / 2 + (i * Math.PI / 5), r = ((i % 2) == 0) ? ro : ri;
	    p.addPoint((int)Math.round(cx + (r * Math.cos(a))), (int)Math.round(cy + (r * Math.sin(a))));
	}
	if(fill != null) {
	    g.setColor(fill);
	    g.fillPolygon(p);
	}
	g.setColor(line);
	g.drawPolygon(p);
	g.dispose();
	return(new TexI(img));
    }

    public static final Tex starOn = mkstar(new Color(255, 200, 48), new Color(120, 90, 0));
    public static final Tex starOff = mkstar(null, new Color(170, 170, 170));
}
