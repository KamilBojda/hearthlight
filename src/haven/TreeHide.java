package haven;

import haven.render.*;
import haven.render.Model.Indices;
import java.nio.*;
import java.awt.Color;
import java.util.*;

/* Hides the models of trees and shows only their hitboxes as marks on
 * the ground. The marks belong to the tree objects, so a tree can still
 * be clicked through its hitbox. */
public class TreeHide {
    public static volatile boolean enabled = false;
    private static final int olid = Integer.MIN_VALUE + 78;
    private static final Set<Gob> hidden = Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean active = false;
    private static Resource ringres = null;

    public static void toggle() {
	enabled = !enabled;
    }

    /* Showing the hitboxes of all objects: 0 hidden, 1 shown, 2 shown over objects. */
    public static volatile int hbmode = 0;
    private static final int hbolid = Integer.MIN_VALUE + 79;
    private static int hbseen = 0;
    private static boolean hbactive = false;

    public static String hbname() {
	return((hbmode == 0) ? "hidden" : (hbmode == 1) ? "shown" : "shown over objects");
    }

    public static void cyclehb() {
	hbmode = (hbmode + 1) % 3;
    }

    private static void updatehb(List<Gob> all, long plgob) {
	boolean rebuild = (hbseen != hbmode);
	hbseen = hbmode;
	final boolean over = (hbmode == 2);
	for(Gob gob : all) {
	    Gob.Overlay cur = gob.findol(hbolid);
	    Coord2d[][] box = null;
	    /* Not on what is carried, or loaded on a cart or boat: those
	     * are placed by what holds them, so the mark would show at the
	     * carrier's feet and turn with it (#48). */
	    if((hbmode != 0) && (gob.findol(olid) == null) && (gob.getattr(Following.class) == null)) {
		Drawable d = gob.getattr(Drawable.class);
		if(d != null) {
		    try {
			Resource res = d.getres();
			/* The ghost for putting down a carried object is a copy
			 * of it (ui/gobcp), with no hitbox of its own: take the
			 * carried one's (#48). */
			if((res != null) && res.name.equals("ui/gobcp") && (gob instanceof MapView.Plob))
			    res = carried(all, plgob);
			if(res != null) {
			    box = hitbox(res);
			    if((box != null) && (box.length == 0))
				box = null;
			}
		    } catch(Loading l) {
		    }
		}
	    }
	    if((box != null) && (cur == null)) {
		final Coord2d[][] fbox = box;
		gob.addol(new Gob.Overlay(gob, hbolid, owner -> new HitboxMark(owner, ringres, gob, fbox, over)));
	    } else if((cur != null) && ((box == null) || rebuild)) {
		cur.remove();
	    }
	}
	hbactive = (hbmode != 0);
    }

    /* What the player carries: the object that follows the player. */
    private static Resource carried(List<Gob> all, long plgob) {
	for(Gob g : all) {
	    Following f = g.getattr(Following.class);
	    if((f == null) || (f.tgt != plgob))
		continue;
	    Drawable d = g.getattr(Drawable.class);
	    if(d != null)
		return(d.getres());
	}
	return(null);
    }

    private static boolean istree(String nm) {
	if(!nm.startsWith("gfx/terobjs/trees/"))
	    return(false);
	return(!nm.contains("stump") && !nm.contains("log") && !nm.contains("trunk") && !nm.contains("fall"));
    }

    private static Coord2d[][] hitbox(Resource res) {
	Resource.Obstacle o = res.layer(Resource.obst, "");
	if(o == null) {
	    for(Resource.Obstacle l : res.layers(Resource.obst)) {
		o = l;
		break;
	    }
	}
	return((o == null) ? null : o.p);
    }

    /* Called every frame. */
    public static void update(OCache oc, long plgob, Gob extra) {
	if(!enabled && !active && (hbmode == 0) && !hbactive)
	    return;
	if(ringres == null)
	    ringres = Resource.local().loadwait("gfx/hud/prog");
	List<Gob> all = new ArrayList<>();
	synchronized(oc) {
	    for(Gob gob : oc)
		all.add(gob);
	}
	if(extra != null)
	    all.add(extra);
	updatehb(all, plgob);
	for(Gob gob : all) {
	    if(gob == extra)
		continue;
	    Gob.Overlay cur = gob.findol(olid);
	    Drawable d = gob.getattr(Drawable.class);
	    boolean tree = false;
	    Coord2d[][] box = null;
	    if(enabled && (d != null) && (gob.id != plgob)) {
		try {
		    Resource res = d.getres();
		    if((res != null) && istree(res.name)) {
			box = hitbox(res);
			tree = (box != null) && (box.length > 0);
		    }
		} catch(Loading l) {
		}
	    }
	    if(tree) {
		if(cur == null) {
		    final Coord2d[][] fbox = box;
		    gob.addol(new Gob.Overlay(gob, olid, owner -> new HitboxMark(owner, ringres, gob, fbox, false)));
		}
		if((d.slots != null) && !d.slots.isEmpty())
		    RUtils.multirem(new ArrayList<>(d.slots));
		hidden.add(gob);
	    } else {
		if(cur != null)
		    cur.remove();
		if(hidden.remove(gob) && (d != null) && ((d.slots == null) || d.slots.isEmpty()))
		    RUtils.multiadd(gob.slots, d);
	    }
	}
	active = enabled;
    }

    static final Pipe.Op deffill = new BaseColor(new Color(192, 0, 0, 110));
    static final Pipe.Op defedge = Pipe.Op.compose(new BaseColor(new Color(255, 40, 40)), new States.LineWidth(3));

    /* A hitbox drawn flat on the terrain. */
    public static class HitboxMark extends Sprite {
	private final Gob gob;
	private final boolean over;
	private Pipe.Op fillmat = deffill, edgemat = defedge;
	private final Coord2d[][] box;
	private final VertexBuf.VertexData posa;
	private final VertexBuf vbuf;
	private final Model fill, edge;
	private final int nv;
	private Coord2d last = null;
	private double lasta = Double.NaN;

	public HitboxMark(Owner owner, Resource res, Gob gob, Coord2d[][] box, boolean over, Color fill, Color edge) {
	    this(owner, res, gob, box, over);
	    fillmat = new BaseColor(fill);
	    edgemat = Pipe.Op.compose(new BaseColor(edge), new States.LineWidth(2));
	}

	public HitboxMark(Owner owner, Resource res, Gob gob, Coord2d[][] box, boolean over) {
	    super(owner, res);
	    this.over = over;
	    this.gob = gob;
	    this.box = box;
	    int n = 0;
	    for(Coord2d[] p : box)
		n += p.length;
	    nv = n;
	    FloatBuffer posb = Utils.wfbuf(Math.max(1, n) * 3);
	    FloatBuffer nrmb = Utils.wfbuf(Math.max(1, n) * 3);
	    for(int i = 0; i < n; i++)
		nrmb.put(i * 3, 0).put(i * 3 + 1, 0).put(i * 3 + 2, 1);
	    VertexBuf.VertexData posa = new VertexBuf.VertexData(posb);
	    VertexBuf.NormalData nrma = new VertexBuf.NormalData(nrmb);
	    VertexBuf vbuf = new VertexBuf(posa, nrma);
	    int tris = 0, lines = 0;
	    for(Coord2d[] p : box) {
		if(p.length >= 3)
		    tris += p.length - 2;
		lines += p.length;
	    }
	    final int ft = tris, fl = lines;
	    this.fill = new Model(Model.Mode.TRIANGLES, vbuf.data(), new Indices(Math.max(3, ft * 3), NumberFormat.UINT16, DataBuffer.Usage.STATIC, this::fillidx));
	    this.edge = new Model(Model.Mode.LINES, vbuf.data(), new Indices(Math.max(2, fl * 2), NumberFormat.UINT16, DataBuffer.Usage.STATIC, this::edgeidx));
	    this.posa = posa;
	    this.vbuf = vbuf;
	}

	private FillBuffer fillidx(Indices dst, Environment env) {
	    FillBuffer ret = env.fillbuf(dst);
	    ShortBuffer buf = ret.push().asShortBuffer();
	    int b = 0, base = 0;
	    for(Coord2d[] p : box) {
		for(int i = 1; i + 1 < p.length; i++) {
		    buf.put(b++, (short)base).put(b++, (short)(base + i)).put(b++, (short)(base + i + 1));
		}
		base += p.length;
	    }
	    while(b < dst.n)
		buf.put(b++, (short)0);
	    return(ret);
	}

	private FillBuffer edgeidx(Indices dst, Environment env) {
	    FillBuffer ret = env.fillbuf(dst);
	    ShortBuffer buf = ret.push().asShortBuffer();
	    int b = 0, base = 0;
	    for(Coord2d[] p : box) {
		for(int i = 0; i < p.length; i++)
		    buf.put(b++, (short)(base + i)).put(b++, (short)(base + ((i + 1) % p.length)));
		base += p.length;
	    }
	    while(b < dst.n)
		buf.put(b++, (short)0);
	    return(ret);
	}

	private void setpos(Render g, Coord2d c, double a) {
	    FloatBuffer posb = posa.data;
	    double s = Math.sin(a), co = Math.cos(a);
	    try {
		MCache map = gob.glob.map;
		float bz = (float)map.getcz(c.x, c.y);
		int i = 0;
		for(Coord2d[] p : box) {
		    for(Coord2d v : p) {
			double dx = (v.x * co) - (v.y * s), dy = (v.y * co) + (v.x * s);
			float z = (float)map.getcz(c.x + dx, c.y + dy) - bz;
			posb.put(i * 3, (float)dx).put(i * 3 + 1, (float)-dy).put(i * 3 + 2, z + 0.25f);
			i++;
		    }
		}
	    } catch(Loading e) {
		return;
	    }
	    vbuf.update(g);
	    last = c;
	    lasta = a;
	}

	public void gtick(Render g) {
	    Coord2d c = gob.rc;
	    if((last == null) || !last.equals(c) || (lasta != gob.a))
		setpos(g, c, gob.a);
	}

	public void added(RenderTree.Slot slot) {
	    slot.ostate(Pipe.Op.compose(over ? Rendered.last : Rendered.postpfx,
					/* On the ground, pulled forward the way the
					 * game's own ground marks are, so it does not
					 * flicker into the terrain. */
					over ? States.Depthtest.none : new States.DepthBias(-1, -1),
					new States.Facecull(States.Facecull.Mode.NONE),
					Location.goback("gobx")));
	    slot.add(fill, fillmat);
	    slot.add(edge, edgemat);
	}
    }
}
