package haven;

import java.awt.event.KeyEvent;

/* An extra hotbar that floats over the game: the twelve slots of a belt
 * page, laid out across or down. The server keeps twelve belt pages; the
 * main bar reaches pages 1 to 10, so these bars use pages 12 (keys F1 to
 * F12) and 11 (no keys), as other clients do, and never share slots with
 * it. Drag a bar by its handle. */
public class HlFloatBar extends GameUI.Belt {
    public static final int N = 12;
    private static final int[] fkeys = {KeyEvent.VK_F1, KeyEvent.VK_F2, KeyEvent.VK_F3, KeyEvent.VK_F4,
					KeyEvent.VK_F5, KeyEvent.VK_F6, KeyEvent.VK_F7, KeyEvent.VK_F8,
					KeyEvent.VK_F9, KeyEvent.VK_F10, KeyEvent.VK_F11, KeyEvent.VK_F12};
    private final GameUI gui;
    public final int id;
    public final boolean keys;
    private final String pref;
    public final int page;
    private boolean vert;
    private final Coord sq = Inventory.invsq.sz();
    private final int pad = UI.scale(5), sgap = UI.scale(3), handle = UI.scale(18), rot = UI.scale(18);
    private UI.Grab dm = null;
    private Coord doff;
    private boolean moved = false;
    public HlFloatBar(GameUI gui, int id, boolean keys, int page) {
	gui.super(Coord.z);
	this.gui = gui;
	this.id = id;
	this.keys = keys;
	this.pref = "hl-fbar" + id;
	this.page = page;
	this.vert = Utils.getprefb(pref + "-vert", false);
	layout();
	settip(keys ? "Hotbar (F1–F12)" : "Hotbar");
    }

    private void layout() {
	int len = handle + sgap + (N * (sq.x + sgap)) + rot;
	int thick = sq.y;
	resize(vert ? Coord.of(thick + (pad * 2), len + (pad * 2)) : Coord.of(len + (pad * 2), thick + (pad * 2)));
    }

    /* Along the bar: the handle, the slots, then the rotate button. */
    private Coord along(int a, int w) {
	return(vert ? Coord.of(pad, pad + a) : Coord.of(pad + a, pad));
    }

    private Coord slotc(int i) {
	return(along(handle + sgap + (i * (sq.x + sgap)), 0));
    }

    private Coord handlesz() {
	return(vert ? Coord.of(sq.x, handle) : Coord.of(handle, sq.y));
    }

    private Coord rotc() {
	return(along(handle + sgap + (N * (sq.x + sgap)), 0));
    }

    private Coord rotsz() {
	return(vert ? Coord.of(sq.x, rot) : Coord.of(rot, sq.y));
    }

    public int beltslot(Coord c) {
	for(int i = 0; i < N; i++) {
	    if(c.isect(slotc(i), sq))
		return((page * 12) + i);
	}
	return(-1);
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	/* The handle: a grip of dots. */
	Coord hc = along(0, 0), hs = handlesz();
	HlDraw.field(g, hc, hs, HlTheme.field, (dm != null) ? HlTheme.accent : HlTheme.slotedge, 3);
	Coord mid = hc.add(hs.div(2));
	if(HlOpts.fbarlock) {
	    /* Locked: a padlock instead of the grip. */
	    HlIcons.draw(g, "lock", mid, UI.scale(13), HlTheme.dim);
	} else {
	    g.chcolor(HlTheme.dim);
	    int d = Math.max(2, UI.scale(2)), sp = UI.scale(5);
	    for(int a = -1; a <= 1; a++) {
		for(int b = -1; b <= 0; b++) {
		    Coord o = vert ? Coord.of((a * sp) - (d / 2), (b * sp) + (sp / 2) - (d / 2)) : Coord.of((b * sp) + (sp / 2) - (d / 2), (a * sp) - (d / 2));
		    g.frect(mid.add(o), Coord.of(d, d));
		}
	    }
	    g.chcolor();
	}
	for(int i = 0; i < N; i++) {
	    int slot = (page * 12) + i;
	    Coord c = slotc(i);
	    Inventory.drawsq(g, c);
	    try {
		if(gui.belt[slot] != null)
		    gui.belt[slot].draw(g.reclip(c.add(UI.scale(1), UI.scale(1)), sq.sub(UI.scale(2), UI.scale(2))));
	    } catch(Loading e) {}
	    if(keys) {
		g.chcolor(HlTheme.faint);
		FastText.aprintf(g, c.add(sq.sub(UI.scale(2), 0)), 1, 1, "F%d", i + 1);
		g.chcolor();
	    }
	}
	Coord rc = rotc(), rs = rotsz();
	HlIcons.draw(g, "rotate", rc.add(rs.div(2)), UI.scale(13), HlOpts.fbarlock ? HlTheme.faint : HlTheme.dim);
	super.draw(g);
    }

    private void rotate() {
	vert = !vert;
	Utils.setprefb(pref + "-vert", vert);
	layout();
	keepin();
	anchor(true);
    }

    /* Keep the bar on the screen. */
    public void keepin() {
	if(parent == null)
	    return;
	c = Coord.of(Utils.clip(c.x, 0, Math.max(0, parent.sz.x - sz.x)), Utils.clip(c.y, 0, Math.max(0, parent.sz.y - sz.y)));
    }

    /* Where the bar is kept: in each direction, from the side of the
     * screen it is nearest, or from the middle, so that it stays beside
     * the edge or the action bar when the game window changes size. Only
     * what is drawn is kept on the screen; where the bar belongs is not
     * changed by a window made small for a moment (#64). */
    static final int START = 0, MIDDLE = 1, END = 2;
    private int ax = -1, ay = -1;
    private Coord aoff = null;

    static int side(int pos, int len, int plen) {
	int mid = pos + (len / 2);
	return((mid < plen / 3) ? START : (mid > (plen * 2) / 3) ? END : MIDDLE);
    }

    static int off(int side, int pos, int len, int plen) {
	switch(side) {
	case START: return(pos);
	case MIDDLE: return(pos + (len / 2) - (plen / 2));
	default: return(plen - (pos + len));
	}
    }

    static int pos(int side, int off, int len, int plen) {
	switch(side) {
	case START: return(off);
	case MIDDLE: return(off + (plen / 2) - (len / 2));
	default: return(plen - len - off);
	}
    }

    /* Note where the bar is now, and keep it with save. */
    public void anchor(boolean save) {
	if((parent == null) || (parent.sz.x <= 0) || (parent.sz.y <= 0))
	    return;
	Coord ps = parent.sz;
	ax = side(c.x, sz.x, ps.x);
	ay = side(c.y, sz.y, ps.y);
	aoff = Coord.of(off(ax, c.x, sz.x, ps.x), off(ay, c.y, sz.y, ps.y));
	if(save) {
	    Utils.setprefi(pref + "-ax", ax);
	    Utils.setprefi(pref + "-ay", ay);
	    Utils.setprefc(pref + "-ao", aoff);
	}
    }

    /* Where the bar was kept, if it was. */
    public boolean load() {
	int x = Utils.getprefi(pref + "-ax", -1), y = Utils.getprefi(pref + "-ay", -1);
	Coord o = Utils.getprefc(pref + "-ao", null);
	if((x < START) || (x > END) || (y < START) || (y > END) || (o == null))
	    return(false);
	ax = x; ay = y; aoff = o;
	return(true);
    }

    /* Put the bar where it belongs for the size of the screen now. */
    public void place() {
	/* Being dragged: the hand has it, not the anchor. */
	if(dm != null)
	    return;
	if((parent == null) || (parent.sz.x <= 0) || (parent.sz.y <= 0))
	    return;
	if(aoff != null) {
	    Coord ps = parent.sz;
	    c = Coord.of(pos(ax, aoff.x, sz.x, ps.x), pos(ay, aoff.y, sz.y, ps.y));
	}
	keepin();
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.c.isect(along(0, 0), handlesz())) {
	    if(ev.b == 3) {
		/* Right-click the handle to lock or unlock the bars. */
		HlOpts.fbarlock(!HlOpts.fbarlock);
		return(true);
	    }
	    if((ev.b == 1) && !HlOpts.fbarlock) {
		dm = ui.grabmouse(this);
		doff = ev.c;
		moved = false;
		raise();
		return(true);
	    }
	    return(true);
	}
	if(ev.c.isect(rotc(), rotsz())) {
	    if((ev.b == 1) && !HlOpts.fbarlock)
		rotate();
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	if(dm != null) {
	    if(!moved && (ev.c.dist(doff) > UI.scale(4)))
		moved = true;
	    if(moved) {
		c = c.add(ev.c.sub(doff));
		keepin();
	    }
	}
	super.mousemove(ev);
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((dm != null) && (ev.b == 1)) {
	    dm.remove();
	    dm = null;
	    if(moved)
		anchor(true);
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public Object tooltip(Coord c, Widget prev) {
	if(c.isect(along(0, 0), handlesz()))
	    return(HlOpts.fbarlock ? ("Locked; right-click to unlock (belt page " + (page + 1) + ")")
		   : ("Drag to move; right-click to lock (belt page " + (page + 1) + ")"));
	if(c.isect(rotc(), rotsz()))
	    return(HlOpts.fbarlock ? "Locked" : vert ? "Lay the bar across" : "Stand the bar up");
	return(super.tooltip(c, prev));
    }

    public boolean globtype(GlobKeyEvent ev) {
	if(keys && visible() && (ev.mods == 0)) {
	    for(int i = 0; i < fkeys.length; i++) {
		if(ev.code == fkeys[i]) {
		    keyact((page * 12) + i);
		    return(true);
		}
	    }
	}
	return(super.globtype(ev));
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
