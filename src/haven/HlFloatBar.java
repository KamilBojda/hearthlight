package haven;

import java.awt.event.KeyEvent;

/* An extra hotbar that floats over the game: twelve slots of a belt page
 * of its own choosing, laid out across or down. One bar uses the keys F1
 * to F12, the other has no keys. Drag it by its handle; the handle shows
 * the page (click for the next, right-click for the previous, or scroll). */
public class HlFloatBar extends GameUI.Belt {
    public static final int N = 12;
    private static final int[] fkeys = {KeyEvent.VK_F1, KeyEvent.VK_F2, KeyEvent.VK_F3, KeyEvent.VK_F4,
					KeyEvent.VK_F5, KeyEvent.VK_F6, KeyEvent.VK_F7, KeyEvent.VK_F8,
					KeyEvent.VK_F9, KeyEvent.VK_F10, KeyEvent.VK_F11, KeyEvent.VK_F12};
    private final GameUI gui;
    public final int id;
    public final boolean keys;
    private final String pref;
    public int page;
    private boolean vert;
    private final Coord sq = Inventory.invsq.sz();
    private final int pad = UI.scale(5), sgap = UI.scale(3), handle = UI.scale(18), rot = UI.scale(18);
    private UI.Grab dm = null;
    private Coord doff;
    private boolean moved = false;
    private Text pagetx = null;
    private int pagetxn = -1;

    public HlFloatBar(GameUI gui, int id, boolean keys, int defpage) {
	gui.super(Coord.z);
	this.gui = gui;
	this.id = id;
	this.keys = keys;
	this.pref = "hl-fbar" + id;
	this.page = Utils.clip(Utils.getprefi(pref + "-page", defpage), 0, 11);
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
	/* The handle with the page number. */
	Coord hc = along(0, 0), hs = handlesz();
	HlDraw.field(g, hc, hs, HlTheme.field, (dm != null) ? HlTheme.accent : HlTheme.slotedge, 3);
	if((pagetx == null) || (pagetxn != page)) {
	    pagetx = HlTheme.label.render(Integer.toString(page + 1), HlTheme.hot);
	    pagetxn = page;
	}
	g.aimage(pagetx.tex(), hc.add(hs.div(2)), 0.5, 0.5);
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
	HlIcons.draw(g, "rotate", rc.add(rs.div(2)), UI.scale(13), HlTheme.dim);
	super.draw(g);
    }

    private void setpage(int p) {
	page = Utils.floormod(p, 12);
	Utils.setprefi(pref + "-page", page);
    }

    private void rotate() {
	vert = !vert;
	Utils.setprefb(pref + "-vert", vert);
	layout();
	keepin();
    }

    /* Keep the bar on the screen. */
    public void keepin() {
	if(parent == null)
	    return;
	c = Coord.of(Utils.clip(c.x, 0, Math.max(0, parent.sz.x - sz.x)), Utils.clip(c.y, 0, Math.max(0, parent.sz.y - sz.y)));
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.c.isect(along(0, 0), handlesz())) {
	    if(ev.b == 1) {
		dm = ui.grabmouse(this);
		doff = ev.c;
		moved = false;
		raise();
		return(true);
	    } else if(ev.b == 3) {
		setpage(page - 1);
		return(true);
	    }
	}
	if(ev.c.isect(rotc(), rotsz())) {
	    if(ev.b == 1)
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
		Utils.setprefc(pref + "-c", c);
	    else
		setpage(page + 1);
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	if(ev.c.isect(along(0, 0), handlesz())) {
	    setpage(page + ev.a);
	    return(true);
	}
	return(super.mousewheel(ev));
    }

    public Object tooltip(Coord c, Widget prev) {
	if(c.isect(along(0, 0), handlesz()))
	    return("Page " + (page + 1) + " — drag to move, click for the next page, right-click for the previous");
	if(c.isect(rotc(), rotsz()))
	    return(vert ? "Lay the bar across" : "Stand the bar up");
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
