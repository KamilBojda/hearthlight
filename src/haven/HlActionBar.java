package haven;

import java.awt.event.KeyEvent;

/* The action bar at the bottom center: the hand slots, ten belt slots
 * (keys 1 to 0, Alt+number switches the page) and the prompt that opens
 * the command palette. */
public class HlActionBar extends GameUI.Belt {
    private final GameUI gui;
    public final HlHands hands;
    public int curbelt = 0;
    private final int pad = HlTheme.pad, sgap = UI.scale(3);
    /* The gap between the hands and the belt, with a divider and, on
     * another page than the first, the page number at its top. */
    private final int divw = UI.scale(18);
    private final Coord sq = Inventory.invsq.sz();
    private int beltx;
    private final int prompth = UI.scale(22);
    private Text prompt, ptext;
    private boolean phover = false;

    public HlActionBar(GameUI gui) {
	gui.super(Coord.z);
	this.gui = gui;
	hands = add(new HlHands(), Coord.of(pad, pad));
	layout();
	prompt = HlTheme.small.render("Space  —  search actions, recipes, windows and commands", HlTheme.dim);
    }

    /* The belt slots start after the equipment slots, which vary. */
    private void layout() {
	beltx = pad + hands.sz.x + divw;
	resize(Coord.of(beltx + (10 * (sq.x + sgap)) - sgap + pad, pad + sq.y + UI.scale(6) + prompth + pad));
    }

    public void tick(double dt) {
	super.tick(dt);
	if(beltx != pad + hands.sz.x + divw)
	    layout();
    }

    private Coord beltc(int i) {
	return(Coord.of(beltx + (i * (sq.x + sgap)), pad));
    }

    private Coord promptul() {
	return(Coord.of(pad, pad + sq.y + UI.scale(6)));
    }

    private Coord promptsz() {
	return(Coord.of(sz.x - (pad * 2), prompth));
    }

    public int beltslot(Coord c) {
	for(int i = 0; i < 10; i++) {
	    if(c.isect(beltc(i), sq))
		return(i + (curbelt * 12));
	}
	return(-1);
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	int dx = beltx - (divw / 2), top = pad + UI.scale(4);
	if(curbelt != 0) {
	    g.chcolor(HlTheme.hot);
	    FastText.aprintf(g, Coord.of(dx, pad), 0.5, 0, "%d", curbelt + 1);
	    top = pad + FastText.h + UI.scale(2);
	}
	g.chcolor(HlTheme.alpha(HlTheme.edge, 140));
	g.frect(Coord.of(dx, top), Coord.of(Math.max(1, UI.scale(1)), pad + sq.y - UI.scale(4) - top));
	g.chcolor();
	for(int i = 0; i < 10; i++) {
	    int slot = i + (curbelt * 12);
	    Coord c = beltc(i);
	    Inventory.drawsq(g, c);
	    try {
		if(gui.belt[slot] != null)
		    gui.belt[slot].draw(g.reclip(c.add(UI.scale(1), UI.scale(1)), sq.sub(UI.scale(2), UI.scale(2))));
	    } catch(Loading e) {}
	    g.chcolor(HlTheme.faint);
	    FastText.aprintf(g, c.add(sq.sub(UI.scale(2), 0)), 1, 1, "%d", (i + 1) % 10);
	    g.chcolor();
	}
	Coord pu = promptul(), ps = promptsz();
	HlDraw.field(g, pu, ps, HlTheme.field, phover ? HlTheme.accent : HlTheme.slotedge, 4);
	HlIcons.draw(g, "search", pu.add(UI.scale(12), ps.y / 2), UI.scale(13), phover ? HlTheme.hot : HlTheme.dim);
	g.image(prompt.tex(), pu.add(UI.scale(24), (ps.y - prompt.sz().y) / 2));
	super.draw(g);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if((ev.b == 1) && ev.c.isect(promptul(), promptsz())) {
	    gui.palette(true);
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	phover = ev.c.isect(promptul(), promptsz());
	super.mousemove(ev);
    }

    public boolean mousehover(MouseHoverEvent ev, boolean on) {
	if(!on)
	    phover = false;
	return(super.mousehover(ev, on));
    }

    public boolean globtype(GlobKeyEvent ev) {
	if((ev.code < KeyEvent.VK_0) || (ev.code > KeyEvent.VK_9))
	    return(super.globtype(ev));
	int i = Utils.floormod(ev.code - KeyEvent.VK_0 - 1, 10);
	boolean M = (ev.mods & KeyMatch.M) != 0;
	if(M)
	    curbelt = i;
	else
	    keyact(i + (curbelt * 12));
	return(true);
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
