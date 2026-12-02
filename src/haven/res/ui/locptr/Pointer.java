package haven.res.ui.locptr;

import haven.*;
import haven.render.*;
import java.awt.Color;
import static java.lang.Math.*;

/* The arrow at the edge of the screen that points to a quest target (the
 * server's "ui/locptr" widget, replaced by this one in Hearthlight).
 *
 * Besides drawing the arrow, it tells the distance in its tooltip. For a
 * target far away the server only gives a point in its direction (about a
 * thousand tiles out), so the target is looked up among the map markers by
 * name, or else estimated: two lines from where the player stood toward
 * the pointed point cross at the target. The estimate is marked "[?]"
 * until the second line is in, and dropped if it strays more than 60
 * degrees from the server's direction. */
@FromResource(name = "ui/locptr", version = 23, override = true)
public class Pointer extends Widget {
    public static final BaseColor col = new BaseColor(new Color(250, 199, 117, 255));
    public static final BaseColor estcol = new BaseColor(new Color(170, 160, 140, 255));
    public Indir<Resource> icon;
    public Coord2d tc;		/* what the server points at */
    public Coord2d mc;		/* where the target is believed to be */
    public Coord lc;
    public long gobid = -1;
    private Tex licon;
    private String tip = null;
    private boolean estimating = false;
    private Coord2d line1a, line1b;
    private long line1seg = -1, lastseg = -1;
    private Coord lastsegtc = null;

    public Pointer(Indir<Resource> icon) {
	super(Coord.z);
	this.icon = icon;
    }

    public static Widget mkwidget(UI ui, Object... args) {
	Indir<Resource> icon = ui.sess.getresv(args[0]);
	return(new Pointer(icon));
    }

    public void presize() {
	resize(parent.sz);
    }

    protected void added() {
	presize();
	super.added();
    }

    private GameUI gui() {
	return(getparent(GameUI.class));
    }

    private static int signum(int a) {
	return((a < 0) ? -1 : ((a > 0) ? 1 : 0));
    }

    /* The arrow's point on the screen edge and its direction. */
    private void drawarrow(GOut g, Coord tc) {
	Coord hsz = sz.div(2);
	tc = tc.sub(hsz);
	if(tc.equals(Coord.z))
	    tc = new Coord(1, 1);
	double d = Coord.z.dist(tc);
	Coord sc = tc.mul((d - 25.0) / d);
	float ak = ((float)hsz.y) / ((float)hsz.x);
	if((abs(sc.x) > hsz.x) || (abs(sc.y) > hsz.y)) {
	    if(abs(sc.x) * ak < abs(sc.y))
		sc = new Coord((sc.x * hsz.y) / sc.y, hsz.y).mul(signum(sc.y));
	    else
		sc = new Coord(hsz.x, (sc.y * hsz.x) / sc.x).mul(signum(sc.x));
	}
	Coord ad = sc.sub(tc).norm(UI.scale(30.0));
	sc = sc.add(hsz);
	g.usestate(estimating ? estcol : col);
	Coord p = sc.add(g.tx);
	g.drawp(Model.Mode.TRIANGLES, new float[] {
		p.x, p.y,
		p.x + ad.x - (ad.y / 3), p.y + ad.y + (ad.x / 3),
		p.x + ad.x + (ad.y / 3), p.y + ad.y - (ad.x / 3),
	    });
	g.defstate();
	sc = sc.add(ad);
	if(icon != null) {
	    try {
		if(licon == null)
		    licon = icon.get().layer(Resource.imgc).tex();
		if(estimating)
		    g.chcolor(200, 200, 200, 200);
		g.aimage(licon, sc, 0.5, 0.5);
		g.chcolor();
	    } catch(Loading l) {
	    }
	}
	this.lc = sc;
    }

    public void draw(GOut g) {
	this.lc = null;
	GameUI gui = gui();
	if((gui == null) || (gui.map == null))
	    return;
	MiniMap.Location loc = HlUtil.sessloc(gui);
	if((loc != null) && ((lastseg != loc.seg.id) || !loc.tc.equals(lastsegtc))) {
	    /* A new map segment: earlier lines are in other coordinates. */
	    lastseg = loc.seg.id;
	    lastsegtc = loc.tc;
	    line1a = line1b = null;
	    mc = null;
	}
	Coord2d t = target();
	if(t == null)
	    return;
	Gob gob = (gobid < 0) ? null : ui.sess.glob.oc.getgob(gobid);
	MapView mv = gui.map;
	HomoCoord4f sl;
	try {
	    if(gob != null)
		sl = mv.clipxf(gob.getc(), true);
	    else
		sl = mv.clipxf(Coord3f.of((float)t.x, (float)t.y, mv.getcc().z), true);
	} catch(Loading l) {
	    return;
	}
	drawarrow(g, new Coord(sl.toview(Area.sized(mv.sz))));
    }

    /* Where the target is believed to be: the server's point when it is
     * near, else a map marker of the same name, else the estimate. */
    public Coord2d target() {
	if(tc == null) {
	    estimating = false;
	    return(null);
	}
	GameUI gui = gui();
	Gob pl = ((gui == null) || (gui.map == null)) ? null : gui.map.player();
	if((pl == null) || (HlUtil.tiles(pl.rc, tc) < 990)) {
	    estimating = false;
	    return(tc);
	}
	Coord2d m = HlUtil.markerpos(gui, tip);
	if(m != null) {
	    estimating = false;
	    return(m);
	}
	if(mc != null) {
	    estimating = false;
	    return(mc);
	}
	estimating = true;
	return(tc);
    }

    /* Two lines from where the player stood toward the pointed point. */
    private void estimate() {
	GameUI gui = gui();
	if((tc == null) || (gui == null) || (gui.map == null)) {
	    line1a = line1b = null;
	    return;
	}
	Gob pl = gui.map.player();
	MiniMap.Location loc = HlUtil.sessloc(gui);
	if((pl == null) || (loc == null) || (HlUtil.tiles(pl.rc, tc) < 990))
	    return;
	if((line1a == null) || (line1seg != loc.seg.id)) {
	    line1a = pl.rc;
	    line1b = tc;
	    line1seg = loc.seg.id;
	    return;
	}
	/* The lines need some distance between the two places to cross well. */
	if(HlUtil.tiles(line1a, pl.rc) < 15)
	    return;
	Coord2d x = intersect(line1a, line1b, pl.rc, tc);
	if((x != null) && (abs(Utils.cangle(pl.rc.angle(x) - pl.rc.angle(tc))) <= PI / 3))
	    mc = x;
    }

    private static Coord2d intersect(Coord2d a1, Coord2d a2, Coord2d b1, Coord2d b2) {
	double ea = a2.y - a1.y, eb = a1.x - a2.x, ec = (ea * a1.x) + (eb * a1.y);
	double fa = b2.y - b1.y, fb = b1.x - b2.x, fc = (fa * b1.x) + (fb * b1.y);
	double det = (ea * fb) - (fa * eb);
	if(abs(det) < 1e-9)
	    return(null);
	return(Coord2d.of(((fb * ec) - (eb * fc)) / det, ((ea * fc) - (fa * ec)) / det));
    }

    public void uimsg(String name, Object... args) {
	if(name == "upd") {
	    tc = (args[0] == null) ? null : ((Coord)args[0]).mul(OCache.posres);
	    gobid = (args[1] == null) ? -1 : Utils.uiv(args[1]);
	    estimate();
	} else if(name == "icon") {
	    this.icon = ui.sess.getresv(args[0]);
	    licon = null;
	} else if(name == "tip") {
	    if(args[0] instanceof String)
		tip = (String)args[0];
	    else
		super.uimsg(name, args);
	} else {
	    super.uimsg(name, args);
	}
    }

    public boolean checkhit(Coord c) {
	return((lc != null) && (lc.dist(c) < 20));
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(checkhit(ev.c) && (ev.b == 1)) {
	    /* Walk toward the target. */
	    GameUI gui = gui();
	    Coord2d t = target();
	    if((gui != null) && (gui.map != null) && (t != null))
		gui.map.wdgmsg("click", HlUtil.screen(gui, t), t.floor(OCache.posres), 1, 0);
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public Object tooltip(Coord c, Widget prev) {
	if(!checkhit(c))
	    return(null);
	GameUI gui = gui();
	Gob pl = ((gui == null) || (gui.map == null)) ? null : gui.map.player();
	Coord2d t = target();
	String name = (tip != null) ? tip : "Quest target";
	if((pl == null) || (t == null))
	    return(name);
	Gob gob = (gobid < 0) ? null : ui.sess.glob.oc.getgob(gobid);
	if(gob != null)
	    t = gob.rc;
	return(String.format("%s (%.0f m %s%s)", name, HlUtil.tiles(pl.rc, t), HlUtil.compass(pl.rc, t),
			     estimating ? ", estimating" : ""));
    }
}
