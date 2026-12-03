package haven;

import haven.render.*;
import java.util.*;

/* Smaller objects, as KamiClient shrinks them: cupboards and walls
 * (palisades, brick walls) lower, trees and bushes smaller all round.
 * Each object carries one of these as a setup modifier; it gives the
 * object a scaling for its kind, the same op for the same size. Also the
 * parchment decals of cupboards set on top of the cupboard instead of
 * its door. */
public class HlScale implements Gob.SetupMod {
    public static final String CUPBOARD = "gfx/terobjs/cupboard";
    public static final String DECAL = "gfx/terobjs/items/parchment-decal";
    private static final List<String> walls = Arrays.asList("gfx/terobjs/arch/palisadeseg", "gfx/terobjs/arch/palisadecp",
							    "gfx/terobjs/arch/brickwallseg", "gfx/terobjs/arch/brickwallcp");
    public static final String[] kinds = {"cupboard", "wall", "tree", "bush"};
    public static final String[] kindnames = {"Cupboard height", "Wall height (palisades, brick walls)", "Tree size", "Bush size"};
    private static final boolean[] flat = {true, true, false, false};
    private static final int[] pct = new int[kinds.length];
    static {
	for(int i = 0; i < kinds.length; i++)
	    pct[i] = Utils.getprefi("hl-scale-" + kinds[i], 100);
    }
    private static final Map<Integer, Location> ops = new HashMap<>();

    /* Decals on top of cupboards; new decals and cupboards follow it. */
    public static volatile boolean decaltop = Utils.getprefb("hl-decaltop", false);
    public static void decaltop(boolean v) {decaltop = v; Utils.setprefb("hl-decaltop", v);}

    public static int pct(int kind) {return(pct[kind]);}
    public static void pct(int kind, int v) {
	pct[kind] = Utils.clip(v, 10, 100);
	Utils.setprefi("hl-scale-" + kinds[kind], pct[kind]);
    }

    private static Location op(int kind, int p) {
	if(p >= 100)
	    return(null);
	int key = (kind * 1000) + p;
	synchronized(ops) {
	    Location ret = ops.get(key);
	    if(ret == null) {
		float s = p / 100f;
		ops.put(key, ret = flat[kind] ? Location.scale(1, 1, s) : Location.scale(s));
	    }
	    return(ret);
	}
    }

    private static int kind(String res) {
	if(res.equals(CUPBOARD))
	    return(0);
	if(walls.contains(res))
	    return(1);
	if(res.startsWith("gfx/terobjs/trees/") && !res.endsWith("log"))
	    return(2);
	if(res.startsWith("gfx/terobjs/bushes/"))
	    return(3);
	return(-1);
    }

    private final Gob gob;
    private Resource lres = null;
    private int lkind = -1;

    public HlScale(Gob gob) {
	this.gob = gob;
    }

    public Pipe.Op gobstate() {
	Drawable d = gob.getattr(Drawable.class);
	if(!(d instanceof ResDrawable))
	    return(null);
	Resource res = ((ResDrawable)d).rres;
	if(res == null)
	    return(null);
	if(res != lres) {
	    lres = res;
	    lkind = kind(res.name);
	}
	return((lkind < 0) ? null : op(lkind, pct[lkind]));
    }

    /* A parchment decal on a cupboard, set on the top: the cupboard's
     * "decal" bone (on its door) is left out and the decal moved up. */
    public static void decaladded(StaticSprite spr, RenderTree.Slot slot) {
	if(!decaltop || !DECAL.equals(spr.res.name) || !(spr.owner instanceof Gob.Overlay))
	    return;
	if(CUPBOARD.equals(HlUtil.resname(((Gob.Overlay)spr.owner).gob)))
	    slot.cstate(Location.xlate(new Coord3f(-5, -5, 17.5f)));
    }

    /* Clicks on a cupboard's parchment go to the cupboard, so it is not
     * taken off by mistake; Shift+right-click still takes it. */
    public static volatile boolean keepdecals = Utils.getprefb("hl-keepdecals", true);
    public static void keepdecals(boolean v) {keepdecals = v; Utils.setprefb("hl-keepdecals", v);}

    public static boolean keepdecal(ClickData inf, int button, boolean shift) {
	if(!keepdecals || ((button == 3) && shift))
	    return(false);
	for(Object o : inf.array()) {
	    if(o instanceof Gob.Overlay) {
		Gob.Overlay ol = (Gob.Overlay)o;
		return((ol.spr != null) && (ol.spr.res != null) && DECAL.equals(ol.spr.res.name) && CUPBOARD.equals(HlUtil.resname(ol.gob)));
	    }
	}
	return(false);
    }

    public static boolean skipbone(Resource res, Class<?> cl, Object id) {
	return(decaltop && (cl == Skeleton.BoneOffset.class) && "decal".equals(id) && CUPBOARD.equals(res.name));
    }
}
