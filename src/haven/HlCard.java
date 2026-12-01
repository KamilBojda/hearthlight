package haven;

/* A Hearthlight card: a wood panel around one content widget, with an
 * optional title. The card follows the size of its content. */
public class HlCard extends Widget {
    public final String title;
    private Text ttex;
    private final int pad = HlTheme.pad, th;
    public Widget cont;

    public HlCard(String title) {
	super(Coord.z);
	this.title = title;
	this.th = (title == null) ? 0 : UI.scale(18);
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

    private void pack2() {
	if(cont != null)
	    resize(cont.sz.add(pad * 2, (pad * 2) + th));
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
	if((cont != null) && !cont.sz.add(pad * 2, (pad * 2) + th).equals(sz))
	    pack2();
    }

    public void draw(GOut g) {
	if(cont == null)
	    return;
	HlDraw.card(g, Coord.z, sz);
	if(ttex != null)
	    g.image(ttex.tex(), Coord.of(pad, pad - UI.scale(2)));
	super.draw(g);
    }
}
