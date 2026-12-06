package haven;

import java.awt.Color;
import java.util.*;

/* Coloured discs on the ground under speed boost pads, rabbits and
 * critters that can be picked up, and the reach of beehives (pollination)
 * and troughs (feeding) as rings. */
public class Auras {
    public static volatile boolean speed = Utils.getprefb("aura-speed", false);
    public static volatile boolean rabbit = Utils.getprefb("aura-rabbit", false);
    public static volatile boolean critter = Utils.getprefb("aura-critter", false);
    public static volatile boolean radius = Utils.getprefb("aura-radius", false);

    public static void set(String what, boolean v) {
	Utils.setprefb("aura-" + what, v);
	switch(what) {
	case "speed": speed = v; break;
	case "rabbit": rabbit = v; break;
	case "radius": radius = v; break;
	default: critter = v; break;
	}
    }

    private static final String[] critters = {
	"/bayshrimp", "/bogturtle", "/brimstonebutterfly", "/bullfinch", "/cavecentipede", "/cavemoth", "/chicken", "/crab",
	"/cranefly", "/dragonfly", "/dumbledore", "/earthworm", "/firefly", "/forestlizard", "/forestsnail", "/frog",
	"/grasshopper", "/hedgehog", "/irrbloss", "/items/grub", "/items/hoppedcow", "/items/mandrakespirited", "/jellyfish",
	"/kritter/tick/tick", "/ladybug", "/lobster", "/magpie", "/mallard", "/mole", "/monarchbutterfly", "/moonmoth",
	"/opiumdragon", "/ptarmigan", "/quail", "/rabbit", "/rat/rat", "/rockdove", "/sandflea", "/seagull", "/silkmoth",
	"/springbumblebee", "/squirrel", "/stagbeetle", "/stalagoomba", "/toad", "/waterstrider", "/whirlingsnowflake",
	"/woodgrouse-f", "/woodworm"
    };

    /* Not creatures, but picked up like them (as KamiClient lists them). */
    private static final String[] likecritter = {
	"gfx/terobjs/items/hoppedcow", "gfx/terobjs/items/mandrakespirited", "gfx/terobjs/items/grub"
    };

    private static final int olid = Integer.MIN_VALUE + 80;
    private static final Color[] fills = {null, new Color(200, 255, 230, 140), new Color(0, 255, 119, 140), new Color(150, 230, 255, 140),
					  new Color(100, 242, 255, 45), new Color(100, 107, 214, 45)};
    private static final float[] radii = {0, 6, 10, 10, 150, 200};
    private static final Map<Gob, Integer> kinds = new WeakHashMap<>();
    private static boolean active = false;
    private static Resource ringres = null;

    private static int kind(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	if(d == null)
	    return(0);
	String nm;
	try {
	    Resource res = d.getres();
	    if(res == null)
		return(0);
	    nm = res.name;
	} catch(Loading l) {
	    return(0);
	}
	if(speed && nm.equals("gfx/terobjs/boostspeed"))
	    return(1);
	if(radius && nm.equals("gfx/terobjs/beehive"))
	    return(4);
	if(radius && nm.equals("gfx/terobjs/trough"))
	    return(5);
	boolean rab = nm.startsWith("gfx/kritter/") && nm.contains("/rabbit");
	/* Only creatures and the few items picked up like them: the names
	 * would also match items lying on the ground, e.g. "/toad" in
	 * toadflax or "/squirrel" in a squirrel tail. */
	boolean crit = false;
	if(critter && !rab) {
	    boolean like = false;
	    for(String c : likecritter) {
		if(nm.startsWith(c)) {like = true; break;}
	    }
	    if(like || nm.startsWith("gfx/kritter/")) {
		for(String c : critters) {
		    if(nm.contains(c)) {crit = true; break;}
		}
	    }
	}
	if(!(rab && rabbit) && !crit)
	    return(0);
	if(d instanceof Composite) {
	    Composite c = (Composite)d;
	    if(c.hasPose("/dead") || c.hasPose("/waterdead") || c.hasPose("/knock"))
		return(0);
	}
	return((rab && rabbit) ? 2 : 3);
    }

    public static void update(OCache oc, long plgob) {
	boolean want = speed || rabbit || critter || radius;
	if(!want && !active)
	    return;
	if(ringres == null)
	    ringres = Resource.local().loadwait("gfx/hud/prog");
	List<Gob> all = new ArrayList<>();
	synchronized(oc) {
	    for(Gob gob : oc)
		all.add(gob);
	}
	for(Gob gob : all) {
	    Gob.Overlay cur = gob.findol(olid);
	    int k = (want && (gob.id != plgob)) ? kind(gob) : 0;
	    Integer old = kinds.get(gob);
	    if((cur != null) && ((k == 0) || (old == null) || (old != k))) {
		cur.remove();
		kinds.remove(gob);
		cur = null;
		if(old != null && old != k && k != 0)
		    continue;	/* added again on a later frame */
	    }
	    if((cur == null) && (k != 0) && !kinds.containsKey(gob)) {
		final int fk = k;
		final float r = radii[k];
		if(r > 20) {
		    /* the reach of beehives and troughs: a ring like the
		     * dangerous animals' rings, not a filled disc, so that
		     * many close together stay readable (#49) */
		    Color c = fills[k];
		    kinds.put(gob, k);
		    gob.addol(new Gob.Overlay(gob, olid, owner -> new RangeRing(owner, ringres, gob, r, c)));
		    continue;
		}
		int seg = (r > 20) ? 72 : 24;
		Coord2d[][] disc = new Coord2d[1][seg];
		for(int i = 0; i < seg; i++) {
		    double a = Math.PI * 2 * i / seg;
		    disc[0][i] = new Coord2d(Math.cos(a) * r, Math.sin(a) * r);
		}
		Color f = fills[k];
		Color e = new Color(f.getRed(), f.getGreen(), f.getBlue(), 230);
		kinds.put(gob, k);
		gob.addol(new Gob.Overlay(gob, olid, owner -> new TreeHide.HitboxMark(owner, ringres, gob, disc, false, f, e)));
	    }
	}
	active = want;
    }
}
