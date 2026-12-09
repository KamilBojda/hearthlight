package haven;

/* Names for what the game leaves unnamed on hover: the rock a mining
 * cursor points at, and objects without a map icon (crops, logs, stumps)
 * when inspecting. */
public class HlNames {
    /* "gfx/terobjs/trees/oaklog" -> "Oak log", "gfx/terobjs/plants/carrot"
     * -> "Carrot crop", "gfx/terobjs/bushes/arrowwood" -> "Arrowwood bush". */
    public static String objname(String res) {
	if(res == null)
	    return(null);
	String last = res.substring(res.lastIndexOf('/') + 1);
	if(last.isEmpty())
	    return(null);
	if(res.contains("/terobjs/plants/"))
	    return(pretty(last) + " crop");
	if(res.contains("/terobjs/trees/")) {
	    for(String part : new String[] {"log", "stump"}) {
		if(last.endsWith(part) && (last.length() > part.length()))
		    return(pretty(last.substring(0, last.length() - part.length())) + " " + part);
	    }
	    return(pretty(last) + " tree");
	}
	if(res.contains("/terobjs/bushes/"))
	    return(pretty(last) + " bush");
	return(pretty(last));
    }

    /* "wild_onion" -> "Wild onion" */
    static String pretty(String s) {
	s = s.replace('_', ' ').replace('-', ' ').trim();
	if(s.isEmpty())
	    return(s);
	return(Character.toUpperCase(s.charAt(0)) + s.substring(1));
    }

    /* An object's name: its resource's own tooltip if it has one, else one
     * made from the resource's name. Null while it loads. */
    public static String gobname(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	if(d == null)
	    return(null);
	if(HlStrangers.player(g)) {
	    String kn = HlUtil.kinname(g);
	    if(kn != null)
		return(kn);
	    return(HlUtil.villager(g) ? "Village mate" : "Unknown player");
	}
	try {
	    Resource r = d.getres();
	    if(r == null)
		return(null);
	    Resource.Tooltip tt = r.layer(Resource.tooltip);
	    return((tt != null) ? tt.t : objname(r.name));
	} catch(Loading l) {
	    return(null);
	}
    }

    /* The name of the ground or rock at a map position, as the game's
     * inspect tooltip gives it. */
    public static String tilename(MCache map, Coord2d mc) {
	try {
	    int tid = map.gettile(mc.floor(MCache.tilesz));
	    Resource tile = map.tileset(tid).getres();
	    Resource.Tooltip name = tile.layer(Resource.tooltip);
	    return((name == null) ? null : name.t);
	} catch(RuntimeException e) {	/* loading, or no such tile yet */
	    return(null);
	}
    }

    /* While the mining cursor is up: what the map view's tooltip shows,
     * the rock under the cursor. */
    public static class MineTip {
	public static final String CURSOR = "gfx/hud/curs/mine";
	private final MapView mv;
	private volatile String last = null;
	private volatile boolean busy = false;
	private double started = 0;

	public MineTip(MapView mv) {this.mv = mv;}

	public Object tooltip(Coord c) {
	    GameUI gui = mv.getparent(GameUI.class);
	    if((gui == null) || !CURSOR.equals(HlUtil.cursor(gui))) {
		last = null;
		return(null);
	    }
	    double now = Utils.rtime();
	    if(!busy || (now - started > 1.0)) {	/* a lost answer must not stop it */
		busy = true;
		started = now;
		mv.new Hittest(c) {
		    protected void hit(Coord pc, Coord2d mc, ClickData inf) {
			last = tilename(mv.ui.sess.glob.map, mc);
			busy = false;
		    }
		    protected void nohit(Coord pc) {
			last = null;
			busy = false;
		    }
		}.run();
	    }
	    return(last);
	}
    }
}
