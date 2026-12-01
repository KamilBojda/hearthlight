package haven;

/* A Hearthlight card: a wood panel around one content widget, with an
 * optional title. The card follows the size of its content. */
public class HlCard extends Widget {
    public final String title;
    private Text ttex;
    private final int pad = HlTheme.pad, th;
    public Widget cont;
    /* A card with a title can be folded to its title by clicking it. */
    public boolean folded;
    private final String foldpref;

    public HlCard(String title) {
	super(Coord.z);
	this.title = title;
	this.th = (title == null) ? 0 : UI.scale(18);
	this.foldpref = (title == null) ? null : ("hl-fold-" + title);
	this.folded = (foldpref != null) && Utils.getprefb(foldpref, false);
	if(title != null)
	    ttex = HlTheme.label.render(title, HlTheme.hot);
	resize(Coord.of(pad * 2, pad * 2 + th));
    }

    public <T extends Widget> T set(T w) {
	if(cont != null)
	    cont.reqdestroy();
	cont = add(w, Coord.of(pad, pad + th));
	pack2();
	return(w);
    }

    private Coord want() {
	if(cont == null)
	    return(sz);
	if(folded)
	    return(Coord.of(Math.max(ttex.sz().x + UI.scale(40), UI.scale(140)), th + pad));
	return(cont.sz.add(pad * 2, (pad * 2) + th));
    }

    private void pack2() {
	if(cont != null) {
	    cont.show(!folded);
	    resize(want());
	}
    }

    public void cresize(Widget ch) {
	if(ch == cont)
	    pack2();
    }

    public void cdestroy(Widget w) {
	if(w == cont) {
	    cont = null;
	    hide();
	}
    }

    public void tick(double dt) {
	super.tick(dt);
	if((cont != null) && !want().equals(sz))
	    pack2();
    }

    public void draw(GOut g) {
	if(cont == null)
	    return;
	HlDraw.card(g, Coord.z, sz);
	if(ttex != null) {
	    g.image(ttex.tex(), Coord.of(pad, pad - UI.scale(2)));
	    HlIcons.draw(g, folded ? "down" : "up", Coord.of(sz.x - pad - UI.scale(6), pad + UI.scale(5)), UI.scale(12), HlTheme.dim);
	}
	super.draw(g);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if((ttex != null) && (ev.b == 1) && (ev.c.y < pad + th)) {
	    folded = !folded;
	    Utils.setprefb(foldpref, folded);
	    pack2();
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public boolean checkhit(Coord c) {
	return((cont != null) && c.isect(Coord.z, sz));
    }
}
