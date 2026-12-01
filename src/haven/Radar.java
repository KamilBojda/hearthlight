package haven;

import java.util.*;

/* Extra minimap icons for objects that the server gives no icon of its own
 * (some animals, kelp, boats and carts). The icons are ordinary game
 * images, and each shows up in the icon settings list like any other, so it
 * can be switched off there. */
public class Radar {
    /* the resource of the object -> the resource of the image to use */
    private static final Map<String, String> extra = new LinkedHashMap<>();

    static {
	extra.put("gfx/kritter/bogturtle/bogturtle", "gfx/invobjs/bogturtle");
	extra.put("gfx/kritter/chicken/chick", "gfx/kritter/chicken/icon-chick");
	extra.put("gfx/kritter/magpie/magpie", "gfx/invobjs/magpie");
	extra.put("gfx/kritter/rabbit/rabbit", "gfx/invobjs/rabbit");
	extra.put("gfx/kritter/rockdove/rockdove", "gfx/invobjs/rockdove");
	extra.put("gfx/kritter/ptarmigan/ptarmigan", "gfx/invobjs/ptarmigan");
	extra.put("gfx/kritter/squirrel/squirrel", "gfx/kritter/squirrel/icon");
	extra.put("gfx/kritter/bat/bat", "gfx/kritter/bat/icon");
	extra.put("gfx/terobjs/herbs/brownkelp", "gfx/invobjs/brownkelp");
	extra.put("gfx/terobjs/map/cavepuddle", "gfx/invobjs/clay-cave");
	extra.put("gfx/terobjs/items/arrow", "gfx/invobjs/arrow");
	extra.put("gfx/terobjs/vehicle/cart", "paginae/bld/cart");
	extra.put("gfx/terobjs/vehicle/skis-wilderness", "paginae/craft/wskisitem");
	extra.put("gfx/terobjs/vehicle/wreckingball", "paginae/bld/wball");
    }

    public static volatile boolean enabled = Utils.getprefb("ui-radarextra", true);

    public static void enabled(boolean val) {
	enabled = val;
	Utils.setprefb("ui-radarextra", val);
    }

    private static final Set<GobIcon> custom = Collections.newSetFromMap(new WeakHashMap<>());
    private static GobIcon.Settings registered = null;
    private static double last = 0;

    /* Put the extra icons into the settings list (once for each settings object). */
    private static void register(GobIcon.Settings conf) {
	GobIcon.Settings.Loader l = conf.new Loader(false);
	for(String ires : new LinkedHashSet<>(extra.values())) {
	    Resource.Saved spec = new Resource.Saved(Resource.remote(), ires, -1);
	    GobIcon.Settings.ResID id = new GobIcon.Settings.ResID(spec, new byte[0]);
	    GobIcon.Setting def = new GobIcon.Setting(spec, GobIcon.Icon.nilid);
	    def.show = def.defshow = true;
	    l.load.add(id);
	    l.defaults.put(id, def);
	}
	l.submit();
    }

    /* Called every frame. */
    public static void tick(GameUI gui) {
	GobIcon.Settings conf = gui.iconconf;
	if(conf == null)
	    return;
	if(registered != conf) {
	    registered = conf;
	    register(conf);
	}
	double now = Utils.rtime();
	if(now - last < 1.0)
	    return;
	last = now;
	OCache oc = gui.ui.sess.glob.oc;
	List<Gob> all = new ArrayList<>();
	synchronized(oc) {
	    for(Gob g : oc)
		all.add(g);
	}
	for(Gob g : all) {
	    GobIcon cur = g.getattr(GobIcon.class);
	    if(cur != null) {
		/* take our icons off again when switched off */
		if(!enabled && custom.remove(cur))
		    g.delattr(GobIcon.class);
		continue;
	    }
	    if(!enabled)
		continue;
	    Drawable d = g.getattr(Drawable.class);
	    if(d == null)
		continue;
	    try {
		Resource r = d.getres();
		String ires = (r == null) ? null : extra.get(r.name);
		if(ires != null) {
		    GobIcon icon = new GobIcon(g, Resource.remote().load(ires), new byte[0]);
		    custom.add(icon);
		    g.setattr(icon);
		}
	    } catch(Loading l) {
	    }
	}
    }
}
