package haven;

/* A small card above the action bar that says which category of the
 * action menu its hotkeys are in, while that is not the top level. Only
 * when the menu grid itself is not shown. */
public class HlMenuPath extends Widget {
    private final GameUI gui;
    private MenuGrid.Pagina lcur = null;
    private boolean lshown = false;
    private Text path, hint;

    public HlMenuPath(GameUI gui) {
	super(Coord.z);
	this.gui = gui;
	hint = HlTheme.small.render("Backspace: back", HlTheme.faint);
    }

    private static String pathstr(MenuGrid.Pagina p) {
	StringBuilder b = new StringBuilder();
	try {
	    for(MenuGrid.Pagina c = p; c != null; c = c.parent()) {
		if(b.length() > 0)
		    b.insert(0, "  ›  ");
		b.insert(0, c.button().name());
	    }
	} catch(Loading l) {
	    return(null);
	}
	return("Actions  ›  " + b);
    }

    public void tick(double dt) {
	super.tick(dt);
	MenuGrid m = gui.menu;
	MenuGrid.Pagina cur = (m == null) ? null : m.cur;
	boolean want = HlOpts.menupath && !HlOpts.showgrid && (cur != null);
	if((cur != lcur) || (want != lshown) || (want && (path == null))) {
	    lcur = cur;
	    lshown = want;
	    String s = want ? pathstr(cur) : null;
	    if(s == null) {
		path = null;
		resize(Coord.z);
	    } else {
		path = HlTheme.bold.render(s, HlTheme.hot);
		resize(Coord.of(path.sz().x + hint.sz().x + UI.scale(48), UI.scale(26)));
	    }
	}
    }

    public void draw(GOut g) {
	if(path == null)
	    return;
	HlDraw.card(g, Coord.z, sz);
	HlIcons.draw(g, "list", Coord.of(UI.scale(14), sz.y / 2), UI.scale(13), HlTheme.dim);
	g.image(path.tex(), Coord.of(UI.scale(26), (sz.y - path.sz().y) / 2));
	g.image(hint.tex(), Coord.of(sz.x - hint.sz().x - UI.scale(10), (sz.y - hint.sz().y) / 2));
    }

    public boolean checkhit(Coord c) {
	return(false);
    }
}
