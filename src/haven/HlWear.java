package haven;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.*;

/* The wear bar on item icons: the durability left, as a bar down the left
 * edge of the icon, green when new through yellow and orange to red (as
 * KamiClient draws it). The Wear info class comes from the game's
 * resources, so its fields are read reflectively. */
public class HlWear {
    public static volatile boolean show = Utils.getprefb("hl-wearbar", true);
    public static void show(boolean v) {show = v; Utils.setprefb("hl-wearbar", v);}
    /* A red border round items worn through. */
    public static volatile boolean broken = Utils.getprefb("hl-brokenitems", true);
    public static void broken(boolean v) {broken = v; Utils.setprefb("hl-brokenitems", v);}

    public static void drawbroken(GOut g, Coord sz, GItem item) {
	double a = left(item);
	if(Double.isNaN(a) || (a > 0))
	    return;
	g.chcolor(230, 40, 40, 255);
	g.rect(Coord.z, sz.sub(1, 1));
	g.rect(Coord.of(1, 1), sz.sub(3, 3));
	g.chcolor();
    }

    private static final String wclass = "haven.res.ui.tt.wear.Wear";
    private static final Map<Class<?>, Field[]> fields = new HashMap<>();
    private static final Color[] cols = {
	new Color(220, 48, 40), new Color(240, 140, 30), new Color(236, 216, 48), new Color(80, 200, 72)
    };

    /* The share of the durability left (0..1), or NaN when the item does
     * not wear. */
    public static double left(GItem item) {
	List<ItemInfo> info;
	try {
	    info = item.info();
	} catch(Loading l) {
	    return(Double.NaN);
	}
	for(ItemInfo inf : info) {
	    Class<?> cl = inf.getClass();
	    if(!wclass.equals(cl.getName()))
		continue;
	    try {
		Field[] f;
		synchronized(fields) {
		    f = fields.get(cl);
		    if(f == null)
			fields.put(cl, f = new Field[] {cl.getField("d"), cl.getField("m")});
		}
		int d = f[0].getInt(inf), m = f[1].getInt(inf);
		if(m <= 0)
		    return(Double.NaN);
		return(Utils.clip((double)(m - d) / m, 0.0, 1.0));
	    } catch(ReflectiveOperationException | RuntimeException e) {
		return(Double.NaN);
	    }
	}
	return(Double.NaN);
    }

    public static Color color(double a) {
	double p = a * (cols.length - 1);
	int i = Math.min((int)p, cols.length - 2);
	return(Utils.blendcol(cols[i], cols[i + 1], p - i));
    }

    public static void draw(GOut g, Coord sz, GItem item) {
	double a = left(item);
	if(Double.isNaN(a))
	    return;
	int w = UI.scale(3), h = (int)Math.round(sz.y * a);
	g.chcolor(0, 0, 0, 110);
	g.frect(Coord.z, Coord.of(w, sz.y));
	g.chcolor(color(a));
	g.frect(Coord.of(0, sz.y - h), Coord.of(w, h));
	g.chcolor();
    }
}
