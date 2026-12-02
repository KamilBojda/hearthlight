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

/* Puts a red ground ring (like the game's range rings) around the
 * creatures of a configurable list of species, matched against the name
 * of their resource, e.g. "gfx/kritter/bear/bear", so that they are easy
 * to spot. Only creatures that the client has already received and shows
 * are marked. */
public class MobRings {
    public static final String defspecies = "bear,boar,wolf,wolverine,lynx,badger,moose,mammoth,walrus,adder,bat,caveangler";
    public static volatile boolean enabled = Utils.getprefb("ui-mobrings", false);
    private static volatile String[] tokens = parse(Utils.getpref("ui-mobrings-species", defspecies));

    private static String[] parse(String list) {
	List<String> ret = new ArrayList<>();
	for(String s : list.split(",")) {
	    s = s.trim().toLowerCase();
	    if(!s.isEmpty())
		ret.add(s);
	}
	return(ret.toArray(new String[0]));
    }

    public static void enabled(boolean val) {
	enabled = val;
	Utils.setprefb("ui-mobrings", val);
    }

    public static String species() {
	return(Utils.getpref("ui-mobrings-species", defspecies));
    }

    public static void species(String list) {
	Utils.setpref("ui-mobrings-species", list);
	tokens = parse(list);
    }

    /* Parts of big animals that lie about as objects under gfx/kritter/
     * (as KamiClient lists them); not creatures. */
    private static final String[] bigparts = {
	"/orca/orcabeef", "/spermwhale/spermwhaleskull", "/spermwhale/spermwhalesteak",
	"/spermwhale/spermwhaleheart", "/spermwhale/spermwhaleskeleton", "/mammoth/mammothskull"
    };

    private static boolean matches(Gob g, String[] toks) {
	Drawable d = g.getattr(Drawable.class);
	if(d == null)
	    return(false);
	String nm;
	try {
	    Resource res = d.getres();
	    if(res == null)
		return(false);
	    nm = res.name;
	} catch(Loading l) {
	    return(false);
	}
	if(!nm.startsWith("gfx/kritter/") || nm.contains("dead") || nm.contains("body"))
	    return(false);
	for(String p : bigparts) {
	    if(nm.contains(p))
		return(false);
	}
	/* Not when dead or knocked out. */
	if(d instanceof Composite) {
	    Composite c = (Composite)d;
	    if(c.hasPose("/dead") || c.hasPose("/waterdead") || c.hasPose("/knock"))
		return(false);
	}
	String rest = nm.substring("gfx/kritter/".length());
	for(String t : toks) {
	    if(rest.startsWith(t))
		return(true);
	}
	return(false);
    }

    private static final int olid = Integer.MIN_VALUE + 77;
    private static boolean active = false;
    /* The ring radius in tiles, and a counter bumped when it changes so
     * that the rings already shown are rebuilt. */
    private static volatile double tiles = Utils.getprefd("ui-mobrings-radius", 1.0);
    private static volatile int rev = 0;
    private static int seenrev = 0;

    public static double radius() {
	return(tiles);
    }

    public static void radius(double val) {
	tiles = val;
	Utils.setprefd("ui-mobrings-radius", val);
	rev++;
    }
    private static Resource ringres = null;

    /* Attach a ring overlay to the matching creatures and take it off
     * the others (and from all when switched off). Called every frame. */
    public static void update(OCache oc, long plgob) {
	boolean want = enabled && (tokens.length > 0);
	if(!want && !active)
	    return;
	if(ringres == null)
	    ringres = Resource.local().loadwait("gfx/hud/prog");
	String[] toks = tokens;
	boolean rebuild = (seenrev != rev);
	seenrev = rev;
	final float ringr = (float)(tiles * 11.0);
	List<Gob> all = new ArrayList<>();
	synchronized(oc) {
	    for(Gob gob : oc)
		all.add(gob);
	}
	for(Gob gob : all) {
	    Gob.Overlay cur = gob.findol(olid);
	    boolean should = want && (gob.id != plgob) && matches(gob, toks);
	    if(should && (cur == null)) {
		gob.addol(new Gob.Overlay(gob, olid, owner -> new RangeRing(owner, ringres, gob, ringr)));
	    } else if((cur != null) && (!should || rebuild)) {
		/* Removed now; a rebuilt ring is added again with the new
		 * radius once the removal has gone through. */
		cur.remove();
	    }
	}
	active = want;
    }
}
