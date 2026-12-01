package haven;

import java.awt.Color;

/* The Hearthlight window frame: a wood card with a slim title bar, the
 * title on the left and a close button on the right. */
public class HlDeco extends Window.DragDeco {
    private static final int th = UI.scale(24), pad = UI.scale(8), bw = Math.max(1, UI.scale(1));
    public boolean dragsize;
    private Area aa = Area.sized(Coord.z);
    private final Close cbtn;
    private Text cap = null;
    private String capstr = null;
    private boolean cfocus;
    private UI.Grab szdrag;
    private Coord szdragc;

    public HlDeco(boolean dragsize) {
	this.dragsize = dragsize;
	this.cbtn = add(new Close());
    }

    public HlDeco() {
	this(false);
    }

    private class Close extends Widget {
	private boolean hover = false;

	Close() {
	    super(Coord.of(th, th));
	}

	public void draw(GOut g) {
	    if(hover) {
		g.chcolor(HlTheme.danger);
		g.fellipse(sz.div(2), sz.div(2).sub(UI.scale(4), UI.scale(4)));
		g.chcolor();
	    }
	    HlIcons.draw(g, "x", sz.div(2), UI.scale(12), hover ? Color.WHITE : HlTheme.dim);
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b == 1) {
		((Window)HlDeco.this.parent).reqclose();
		return(true);
	    }
	    return(super.mousedown(ev));
	}

	public boolean mousehover(MouseHoverEvent ev, boolean on) {
	    hover = on;
	    return(super.mousehover(ev, on));
	}
    }

    public void iresize(Coord isz) {
	Coord off = Coord.of(pad, th + pad / 2);
	resize(isz.add(off).add(pad, pad));
	aa = Area.sized(off, isz);
	cbtn.c = Coord.of(sz.x - cbtn.sz.x - UI.scale(2), 0);
    }

    public Area contarea() {
	return(aa);
    }

    protected void cdraw(GOut g) {
	((Window)parent).cdraw(g);
    }

    public void draw(GOut g) {
	Window wnd = (Window)parent;
	HlDraw.card(g, Coord.z, sz);
	g.chcolor(HlTheme.alpha(HlTheme.edge, 160));
	g.frect(Coord.of(pad, th - bw), Coord.of(sz.x - (pad * 2), bw));
	g.chcolor();
	cdraw(g.reclip(aa.ul, aa.sz()));
	if((cap == null) || !Utils.eq(capstr, wnd.cap) || (cfocus != wnd.hasfocus)) {
	    cfocus = wnd.hasfocus;
	    capstr = wnd.cap;
	    cap = (wnd.cap == null) ? null : HlTheme.title.render(wnd.cap, cfocus ? HlTheme.hot : HlTheme.dim);
	}
	if(cap != null) {
	    int avail = cbtn.c.x - pad - UI.scale(4);
	    g.reclip(Coord.of(pad, 0), Coord.of(Math.max(0, avail), th)).image(cap.tex(), Coord.of(0, (th - cap.sz().y) / 2));
	}
	if(dragsize) {
	    g.chcolor(HlTheme.edge);
	    Coord br = sz.sub(UI.scale(4), UI.scale(4));
	    for(int i = 1; i <= 3; i++)
		g.line(br.sub(UI.scale(i * 4), 0), br.sub(0, UI.scale(i * 4)), 1.5);
	    g.chcolor();
	}
	super.draw(g);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(dragsize && (ev.b == 1)) {
	    Coord c = ev.c;
	    if((c.x < sz.x) && (c.y < sz.y) && (c.x >= sz.x - UI.scale(16)) && (c.y >= sz.y - UI.scale(16))) {
		szdrag = ui.grabmouse(this);
		szdragc = aa.sz().sub(c);
		return(true);
	    }
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	if(szdrag != null)
	    ((Window)parent).resize(ev.c.add(szdragc));
	super.mousemove(ev);
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((ev.b == 1) && (szdrag != null)) {
	    szdrag.remove();
	    szdrag = null;
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
