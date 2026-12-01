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

/* The list of items that count as junk, kept in the client preferences by
 * resource name, and helpers to look at the inventory. */
public class Junk {
    private static final String pref = "junk-items";
    private static final String stackcls = "haven.res.ui.stackinv.ItemStack";

    public static class Entry {
	public final String res, name;
	private Tex tex = null;

	public Entry(String res, String name) {
	    this.res = res;
	    this.name = name;
	}

	public Tex tex() {
	    if(tex == null)
		tex = Text.render(name).tex();
	    return(tex);
	}
    }

    private static final List<Entry> list = new ArrayList<>();

    static {
	for(String s : Utils.getprefsl(pref, new String[0])) {
	    int p = s.indexOf('\t');
	    if(p > 0)
		list.add(new Entry(s.substring(0, p), s.substring(p + 1)));
	}
    }

    private static void save() {
	List<String> out = new ArrayList<>();
	for(Entry e : list)
	    out.add(e.res + "\t" + e.name);
	Utils.setprefsl(pref, out);
    }

    public static synchronized List<Entry> all() {
	return(new ArrayList<>(list));
    }

    public static synchronized boolean is(String res) {
	for(Entry e : list) {
	    if(e.res.equals(res))
		return(true);
	}
	return(false);
    }

    public static synchronized void add(String res, String name) {
	if(!is(res)) {
	    list.add(new Entry(res, name));
	    save();
	}
    }

    public static synchronized void remove(String res) {
	if(list.removeIf(e -> e.res.equals(res)))
	    save();
    }

    /* The display name of an item, without the "stack of" suffix. */
    public static String nameof(GItem g) {
	try {
	    ItemInfo.Name nm = ItemInfo.find(ItemInfo.Name.class, g.info());
	    String n = (nm == null) ? g.resource().name : nm.str.text;
	    if(n.endsWith(", stack of"))
		n = n.substring(0, n.length() - ", stack of".length());
	    return(n);
	} catch(Loading l) {
	    return(null);
	}
    }

    /* The single items in an inventory: the items in a stack count one by one. */
    public static List<GItem> singles(Inventory inv) {
	List<GItem> ret = new ArrayList<>();
	for(WItem w : new ArrayList<>(inv.wmap.values())) {
	    GItem g = w.item;
	    Widget c = g.contents;
	    if((c != null) && stackcls.equals(c.getClass().getName())) {
		Set<GItem> subs = Collections.newSetFromMap(new IdentityHashMap<>());
		for(Widget ch : c.children()) {
		    if(ch instanceof GItem)
			subs.add((GItem)ch);
		    else if(ch instanceof WItem)
			subs.add(((WItem)ch).item);
		}
		ret.addAll(subs);
	    } else {
		ret.add(g);
	    }
	}
	return(ret);
    }

    /* How many of each kind are in the inventory (resource -> count), and their names. */
    public static void scan(Inventory inv, Map<String, Integer> counts, Map<String, String> names) {
	for(GItem g : singles(inv)) {
	    try {
		String res = g.resource().name;
		counts.merge(res, 1, Integer::sum);
		if(!names.containsKey(res)) {
		    String n = nameof(g);
		    if(n != null)
			names.put(res, n);
		}
	    } catch(Loading l) {
	    }
	}
    }

    /* The items in the inventory that are on the junk list. */
    public static List<GItem> junkitems(Inventory inv) {
	List<GItem> ret = new ArrayList<>();
	for(GItem g : singles(inv)) {
	    try {
		if(is(g.resource().name))
		    ret.add(g);
	    } catch(Loading l) {
	    }
	}
	return(ret);
    }
}
