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
import java.lang.reflect.Field;
import java.util.*;

/* Client-side option to show item quality on inventory icons. */
public class ItemQuality {
    public static final String pref = "ui-itemquality";
    public static volatile boolean show = Utils.getprefb(pref, false);

    private static final String qclass = "haven.res.ui.tt.q.quality.Quality";
    private static final Map<Class<?>, Field> qfields = new HashMap<>();
    private static final Map<Integer, Tex> texts = new HashMap<>();

    public static void set(boolean val) {
	show = val;
	Utils.setprefb(pref, val);
    }

    /* Tier colors: white, green, blue, purple, gold. thr[i] is the
     * quality at which tier i + 1 begins. */
    public static final Color[] tiers = {
	new Color(255, 255, 255), new Color(96, 224, 96), new Color(64, 168, 255),
	new Color(192, 96, 255), new Color(255, 200, 48)
    };
    public static final String[] tiernames = {"White", "Green", "Blue", "Purple", "Gold"};
    public static final int[] defthr = {20, 40, 60, 80};
    public static final int[] thr = new int[defthr.length];
    public static volatile boolean colored = Utils.getprefb("ui-qcolor", true);
    /* Bumped whenever the color settings change, so cached text is rebuilt. */
    public static volatile int rev = 0;

    static {
	for(int i = 0; i < thr.length; i++)
	    thr[i] = Utils.getprefi("ui-qthr" + i, defthr[i]);
	for(int i = 1; i < thr.length; i++)
	    thr[i] = Math.max(thr[i], thr[i - 1]);
    }

    public static void colored(boolean val) {
	colored = val;
	Utils.setprefb("ui-qcolor", val);
	changed();
    }

    /* Set where tier i + 1 begins; keeps the tiers in order by moving
     * the neighbors that would otherwise cross it. */
    public static void threshold(int i, int val) {
	synchronized(thr) {
	    thr[i] = val;
	    for(int j = 0; j < i; j++)
		thr[j] = Math.min(thr[j], val);
	    for(int j = i + 1; j < thr.length; j++)
		thr[j] = Math.max(thr[j], val);
	    save();
	}
	changed();
    }

    public static void resetthresholds() {
	synchronized(thr) {
	    System.arraycopy(defthr, 0, thr, 0, thr.length);
	    save();
	}
	changed();
    }

    private static void save() {
	for(int i = 0; i < thr.length; i++)
	    Utils.setprefi("ui-qthr" + i, thr[i]);
    }

    private static void changed() {
	synchronized(texts) {
	    texts.clear();
	}
	rev++;
    }

    public static Color color(int q) {
	if(!colored)
	    return(tiers[2]);
	int t = 0;
	for(int i = 0; i < thr.length; i++) {
	    if(q >= thr[i])
		t = i + 1;
	}
	return(tiers[t]);
    }

    /* The quality value of an info list, or NaN if it has none. The
     * Quality class is loaded from game resources, so read its field
     * reflectively. */
    private static double quality(List<ItemInfo> info) {
	for(ItemInfo inf : info) {
	    Class<?> cl = inf.getClass();
	    if(!qclass.equals(cl.getName()))
		continue;
	    try {
		Field f;
		synchronized(qfields) {
		    f = qfields.get(cl);
		    if(f == null)
			qfields.put(cl, f = cl.getField("q"));
		}
		return(f.getDouble(inf));
	    } catch(ReflectiveOperationException | RuntimeException e) {
		return(Double.NaN);
	    }
	}
	return(Double.NaN);
    }

    /* An item's own quality, NaN if it has none. */
    public static double own(GItem item) {
	try {
	    return(quality(item.info()));
	} catch(Loading l) {
	    return(Double.NaN);
	}
    }

    /* Quality to display for an item: its own or, for an item without
     * one that holds other items (a stack), the average over those.
     * NaN if there is none. */
    public static double of(GItem item) {
	try {
	    double own = quality(item.info());
	    if(!Double.isNaN(own) || (item.contents == null))
		return(own);
	    double sum = 0;
	    int n = 0;
	    Set<GItem> subs = Collections.newSetFromMap(new IdentityHashMap<>());
	    for(Widget ch : item.contents.children()) {
		if(ch instanceof GItem)
		    subs.add((GItem)ch);
		else if(ch instanceof WItem)
		    subs.add(((WItem)ch).item);
	    }
	    for(GItem sub : subs) {
		double q = quality(sub.info());
		if(!Double.isNaN(q)) {
		    sum += q;
		    n++;
		}
	    }
	    return((n > 0) ? (sum / n) : Double.NaN);
	} catch(Loading l) {
	    return(Double.NaN);
	}
    }

    public static Tex tex(int q) {
	synchronized(texts) {
	    Tex ret = texts.get(q);
	    if(ret == null)
		texts.put(q, ret = new TexI(GItem.NumberInfo.numrender(q, color(q))));
	    return(ret);
	}
    }

    /* Hearthlight: containers holding something (water in a jug or a
     * waterskin) show the quality of what they hold instead of their own,
     * as KamiClient does; a switch of its own, so it shows even with the
     * quality of items off. */
    public static volatile boolean contq = Utils.getprefb("hl-contq", true);
    public static void contq(boolean v) {contq = v; Utils.setprefb("hl-contq", v);}

    /* The quality of what an item holds, NaN if it holds nothing with one. */
    @SuppressWarnings("unchecked")
    public static double contents(GItem item) {
	try {
	    List<ItemInfo> info = item.info();
	    ItemInfo.Contents c = ItemInfo.find(ItemInfo.Contents.class, info);
	    if(c != null)
		return(quality(c.sub));
	    /* Named contents ("ui/tt/ncont", loaded from the game's
	     * resources) carry theirs in a field of the same name. */
	    for(ItemInfo inf : info) {
		if(!inf.getClass().getName().endsWith(".NamedContents"))
		    continue;
		Object sub = inf.getClass().getField("sub").get(inf);
		if(sub instanceof List)
		    return(quality((List<ItemInfo>)sub));
	    }
	    return(Double.NaN);
	} catch(Loading l) {
	    return(Double.NaN);
	} catch(ReflectiveOperationException | RuntimeException e) {
	    return(Double.NaN);
	}
    }

    /* Draw the quality in the top-right corner of an item icon. */
    public static void draw(GOut g, Coord isz, GItem item) {
	double q = contq ? contents(item) : Double.NaN;
	if(Double.isNaN(q) && show)
	    q = of(item);
	if(Double.isNaN(q))
	    return;
	Tex t = tex((int)Math.round(q));
	Coord c = Coord.of(isz.x - t.sz().x, 0);
	g.chcolor(0, 0, 0, 128);
	g.frect(c, t.sz());
	g.chcolor();
	g.image(t, c);
    }
}
