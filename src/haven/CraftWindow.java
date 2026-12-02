package haven;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;
import haven.MenuGrid.Pagina;
import haven.MenuGrid.PagButton;

/* One window for all crafting: the recipes to pick from on the left (the
 * craft menu, favourites, history and the recipe book) and the crafting
 * panel of the chosen recipe on the right. */
public class CraftWindow extends Window {
    private static CraftWindow inst = null;
    public static final int TAB_CRAFT = 0, TAB_FAV = 1, TAB_HIST = 2, TAB_BOOK = 3;
    private static final String[] tabnames = {"Craft", "Favourites", "History", "Recipe book"};
    private static final int lw = UI.scale(340);

    private final GameUI gui;
    private int tab = Utils.getprefi("craftwin-tab", 0);
    public Makewindow mk = null;
    private final Tabs tabs;
    private final Widget leftcont;
    private final TextEntry search;
    private final Crumbs crumbs;
    private final RecipeList list;
    private final RecipeBookPanel book;
    private final Header header;
    private List<Entry> shown = new ArrayList<>();
    private final ArrayList<PagButton> path = new ArrayList<>();
    private Map<Pagina, List<PagButton>> tree = new HashMap<>();
    private double lastbuild = -10;
    private int builttab = -1, builtfavrev = -1, builthist = -1, builtpath = -1;
    private String builtsearch = null;
    private int builtsize = -1;
    private int favrev = 0;

    private static class Entry {
	final PagButton btn;
	final boolean folder, back;
	final String name;

	Entry(PagButton btn, boolean folder, boolean back, String name) {
	    this.btn = btn;
	    this.folder = folder;
	    this.back = back;
	    this.name = name;
	}
    }

    /* The tab headers. */
    private class Tabs extends Widget {
	private final Text[] on = new Text[tabnames.length], off = new Text[tabnames.length];
	private final int[] x = new int[tabnames.length + 1];

	Tabs(int w) {
	    super(Coord.of(w, UI.scale(26)));
	    int px = UI.scale(10);
	    for(int i = 0; i < tabnames.length; i++) {
		on[i] = HlTheme.title.render(tabnames[i], HlTheme.hot);
		off[i] = HlTheme.title.render(tabnames[i], HlTheme.dim);
		x[i + 1] = x[i] + on[i].sz().x + (px * 2);
	    }
	}

	/* The recipe book tab only with the experimental feature turned on. */
	private int count() {
	    return(HlOpts.expbook ? tabnames.length : TAB_BOOK);
	}

	public void draw(GOut g) {
	    for(int i = 0; i < count(); i++) {
		Text tx = (i == tab) ? on[i] : off[i];
		g.image(tx.tex(), Coord.of(x[i] + ((x[i + 1] - x[i] - tx.sz().x) / 2), (sz.y - tx.sz().y) / 2 - 1));
		if(i == tab) {
		    g.chcolor(HlTheme.accent);
		    g.frect(Coord.of(x[i], sz.y - UI.scale(2)), Coord.of(x[i + 1] - x[i], UI.scale(2)));
		    g.chcolor();
		}
	    }
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b == 1) {
		for(int i = 0; i < count(); i++) {
		    if((ev.c.x >= x[i]) && (ev.c.x < x[i + 1])) {
			settab(i);
			return(true);
		    }
		}
	    }
	    return(super.mousedown(ev));
	}
    }

    /* The path of categories of the craft tab. The texts are made again
     * only when the path changes. */
    private class Crumbs extends Widget {
	Crumbs(int w) {
	    super(Coord.of(w, UI.scale(24)));
	}

	private int[] xs = new int[0];
	private List<PagButton> items = new ArrayList<>();
	private final List<Text> texts = new ArrayList<>();
	private final List<Integer> tx = new ArrayList<>();
	private int rootw = 0;

	private void build() {
	    items = new ArrayList<>(path);
	    texts.clear();
	    tx.clear();
	    xs = new int[items.size() + 1];
	    int x = UI.scale(2);
	    Text root = HlTheme.bold.render("Craft", items.isEmpty() ? HlTheme.hot : HlTheme.dim);
	    texts.add(root); tx.add(x);
	    x += root.sz().x;
	    rootw = x;
	    for(int i = 0; i < items.size(); i++) {
		Text sep = HlTheme.bold.render("  \u203a  ", HlTheme.faint);
		texts.add(sep); tx.add(x);
		x += sep.sz().x;
		xs[i] = x;
		Text t;
		try {
		    t = HlTheme.bold.render(items.get(i).name(), (i == items.size() - 1) ? HlTheme.hot : HlTheme.dim);
		} catch(Loading l) {
		    t = HlTheme.bold.render("...", HlTheme.dim);
		}
		texts.add(t); tx.add(x);
		x += t.sz().x;
	    }
	    xs[items.size()] = x;
	}

	public void draw(GOut g) {
	    if(!items.equals(path))
		build();
	    if(texts.isEmpty())
		build();
	    for(int i = 0; i < texts.size(); i++)
		g.image(texts.get(i).tex(), Coord.of(tx.get(i), (sz.y - texts.get(i).sz().y) / 2));
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b != 1)
		return(super.mousedown(ev));
	    if(ev.c.x < rootw) {
		path.clear();
		return(true);
	    }
	    for(int i = items.size() - 1; i >= 0; i--) {
		if(ev.c.x >= xs[i]) {
		    while(path.size() > i + 1)
			path.remove(path.size() - 1);
		    return(true);
		}
	    }
	    return(true);
	}
    }

    private class RecipeList extends SListBox<Entry, Widget> {
	RecipeList(Coord sz) {
	    super(sz, UI.scale(28));
	}

	protected List<Entry> items() {return(shown);}

	protected Widget makeitem(Entry e, int idx, Coord sz) {
	    return(new Row(e, sz));
	}
    }

    /* Icons of the recipes, scaled to the rows; made once per recipe. */
    private static final Map<PagButton, Tex> icons = new WeakHashMap<>();

    private class Row extends Widget {
	final Entry e;
	private boolean hover = false;
	private Text nt = null;

	Row(Entry e, Coord sz) {
	    super(sz);
	    this.e = e;
	}

	private Tex icon(int isz) {
	    synchronized(icons) {
		Tex t = icons.get(e.btn);
		if(t == null) {
		    try {
			BufferedImage img = e.btn.img();
			if(img != null)
			    icons.put(e.btn, t = new TexI(PUtils.uiscale(img, Coord.of(isz, isz))));
		    } catch(Loading l) {
		    }
		}
		return(t);
	    }
	}

	public void draw(GOut g) {
	    boolean cur = (mk != null) && !e.folder && !e.back && (e.btn != null) && e.btn.res.name.equals(mk.pagres);
	    if(cur) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 60));
		g.frect(Coord.z, sz);
		g.chcolor(HlTheme.accent);
		g.frect(Coord.z, Coord.of(UI.scale(2), sz.y));
		g.chcolor();
	    } else if(hover) {
		g.chcolor(255, 255, 255, 18);
		g.frect(Coord.z, sz);
		g.chcolor();
	    }
	    int isz = sz.y - UI.scale(4), x = UI.scale(4);
	    if(!e.back && (e.btn != null)) {
		Tex t = icon(isz);
		if(t != null)
		    g.image(t, Coord.of(x, (sz.y - isz) / 2));
	    } else if(e.back) {
		HlIcons.draw(g, "back", Coord.of(x + (isz / 2), sz.y / 2), UI.scale(14), HlTheme.dim);
	    }
	    x += isz + UI.scale(6);
	    if(nt == null)
		nt = HlTheme.body.render(e.back ? "Back" : e.name, e.folder ? HlTheme.hot : HlTheme.text);
	    int right = UI.scale(26);
	    g.reclip(Coord.of(x, 0), Coord.of(Math.max(0, sz.x - x - right), sz.y)).image(nt.tex(), Coord.of(0, (sz.y - nt.sz().y) / 2));
	    if(e.folder) {
		HlIcons.draw(g, "next", Coord.of(sz.x - UI.scale(12), sz.y / 2), UI.scale(12), HlTheme.dim);
	    } else if(!e.back && (e.btn != null)) {
		g.image(RecipeFavorites.is(e.btn) ? RecipeFavorites.starOn : RecipeFavorites.starOff,
			Coord.of(sz.x - UI.scale(22), (sz.y - RecipeFavorites.starOn.sz().y) / 2));
	    }
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b != 1)
		return(super.mousedown(ev));
	    if(e.back) {
		if(!path.isEmpty())
		    path.remove(path.size() - 1);
		return(true);
	    }
	    if(e.folder) {
		path.add(e.btn);
		search.settext("");
		return(true);
	    }
	    if(ev.c.x >= sz.x - UI.scale(26)) {
		RecipeFavorites.toggle(e.btn);
		favrev++;
		return(true);
	    }
	    open(e.btn);
	    return(true);
	}

	public boolean mousehover(MouseHoverEvent ev, boolean on) {
	    hover = on;
	    return(super.mousehover(ev, on));
	}
    }

    /* The name of the open recipe, with its favourite star. */
    private class Header extends Widget {
	private Text nt = null, hint = null;
	private String nn = null;

	Header(Coord sz) {
	    super(sz);
	}

	private PagButton btn() {
	    if(mk == null)
		return(null);
	    Pagina p = HlUtil.pagina(gui, mk.pagres);
	    try {
		return((p == null) ? null : p.button());
	    } catch(Loading l) {
		return(null);
	    }
	}

	public void draw(GOut g) {
	    if(mk == null) {
		if(hint == null)
		    hint = HlTheme.body.render("Choose a recipe on the left.", HlTheme.dim);
		g.image(hint.tex(), Coord.of(UI.scale(4), (sz.y - hint.sz().y) / 2));
		return;
	    }
	    String name = mk.rcpnm;
	    if((nt == null) || !name.equals(nn)) {
		nt = new Text.Foundry(Text.dfont.deriveFont(java.awt.Font.BOLD), 20).aa(true).render(name, HlTheme.hot);
		nn = name;
	    }
	    PagButton b = btn();
	    int x = UI.scale(4);
	    if(b != null) {
		g.image(RecipeFavorites.is(b) ? RecipeFavorites.starOn : RecipeFavorites.starOff, Coord.of(x, (sz.y - RecipeFavorites.starOn.sz().y) / 2));
		x += RecipeFavorites.starOn.sz().x + UI.scale(8);
	    }
	    g.image(nt.tex(), Coord.of(x, (sz.y - nt.sz().y) / 2));
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if((ev.b == 1) && (ev.c.x < UI.scale(28))) {
		PagButton b = btn();
		if(b != null) {
		    RecipeFavorites.toggle(b);
		    favrev++;
		    return(true);
		}
	    }
	    return(super.mousedown(ev));
	}
    }

    private static final Coord rightsz = UI.scale(470, 230);

    private CraftWindow(GameUI gui) {
	super(Coord.z, "Crafting", true);
	this.gui = gui;
	int lh = UI.scale(400);
	tabs = add(new Tabs(lw), Coord.z);
	leftcont = add(new Widget(Coord.of(lw, lh)), tabs.pos("bl").adds(0, 6));
	crumbs = leftcont.add(new Crumbs(lw), Coord.z);
	search = leftcont.add(new TextEntry(lw, "") {
		protected void changed() {
		    lastbuild = -10;
		}
	    }, crumbs.pos("bl").adds(0, 2));
	list = leftcont.add(new RecipeList(Coord.of(lw, lh - UI.scale(24) - search.sz.y - UI.scale(8))), search.pos("bl").adds(0, 4));
	book = leftcont.add(new RecipeBookPanel(gui, lw, this::openbook), Coord.z);
	header = add(new Header(Coord.of(rightsz.x, UI.scale(34))), tabs.pos("ur").adds(UI.scale(14), 6));
	pack();
	settab(tab);
    }

    private void openbook(RecipeBook.Recipe r) {
	if((r == null) || r.pag.isEmpty())
	    return;
	Pagina p = HlUtil.pagina(gui, r.pag);
	if(p != null)
	    p.button().use(new MenuGrid.Interaction(1, 0));
    }

    private void open(PagButton b) {
	b.use(new MenuGrid.Interaction(1, ui.modflags()));
    }

    public void settab(int t) {
	if((t == TAB_BOOK) && !HlOpts.expbook)
	    t = TAB_CRAFT;
	tab = t;
	Utils.setprefi("craftwin-tab", t);
	boolean isbook = (t == TAB_BOOK);
	book.visible = isbook;
	crumbs.visible = (t == TAB_CRAFT);
	search.visible = (t == TAB_CRAFT);
	list.visible = !isbook;
	lastbuild = -10;
    }

    /* Put a crafting panel that the server opened into the window. */
    public void setmake(Makewindow m) {
	if((mk != null) && (mk != m))
	    ui.destroy(mk);
	mk = m;
	m.embed();
	add(m, header.pos("bl").adds(0, 4));
	RecipeBook.opened(m.pagres);
	pack();
    }

    public void cdestroy(Widget w) {
	super.cdestroy(w);
	if(w == mk) {
	    mk = null;
	    pack();
	}
    }

    public void cresize(Widget ch) {
	if(ch == mk)
	    pack();
	super.cresize(ch);
    }

    public void wdgmsg(Widget sender, String msg, Object... args) {
	if((sender == this) && msg.equals("close")) {
	    if(mk != null)
		mk.wdgmsg("close");
	    hide();
	    return;
	}
	super.wdgmsg(sender, msg, args);
    }

    /* The "Craft" category: a top level one if there is, otherwise any with that name. */
    private Pagina craftroot() {
	List<PagButton> top = tree.get(null);
	Pagina any = null;
	for(List<PagButton> l : tree.values()) {
	    for(PagButton b : l) {
		if(b.name().equalsIgnoreCase("craft") && tree.containsKey(b.pag)) {
		    if((top != null) && top.contains(b))
			return(b.pag);
		    if(any == null)
			any = b.pag;
		}
	    }
	}
	if(System.getProperty("haven.dbgcraft") != null) {
	    StringBuilder sb = new StringBuilder("craft root not at top; top level:");
	    if(top != null) {
		for(PagButton b : top)
		    sb.append(' ').append(b.name());
	    }
	    System.err.println(sb);
	}
	return(any);
    }

    private void leaves(Pagina p, String needle, List<Entry> out, Set<Pagina> seen) {
	List<PagButton> kids = tree.get(p);
	if(kids == null)
	    return;
	for(PagButton b : kids) {
	    if(!seen.add(b.pag))
		continue;
	    if(tree.containsKey(b.pag)) {
		leaves(b.pag, needle, out, seen);
	    } else if(b.name().toLowerCase().contains(needle)) {
		out.add(new Entry(b, false, false, b.name()));
	    }
	}
    }

    private void rebuild() {
	if(gui.menu == null)
	    return;
	int msize;
	synchronized(gui.menu.paginae) {
	    msize = gui.menu.paginae.size();
	}
	List<String> hist = RecipeBook.history();
	String needle = search.text().trim().toLowerCase();
	double now = Utils.rtime();
	if((tab == builttab) && (favrev == builtfavrev) && (hist.size() == builthist) && (path.size() == builtpath) &&
	   needle.equals(builtsearch) && (msize == builtsize) && (now - lastbuild < 3.0))
	    return;
	builttab = tab;
	builtfavrev = favrev;
	builthist = hist.size();
	builtpath = path.size();
	builtsearch = needle;
	builtsize = msize;
	lastbuild = now;
	tree = gui.menu.tree();
	List<Entry> out = new ArrayList<>();
	try {
	    if(tab == TAB_CRAFT) {
		Pagina root = craftroot();
		if(!needle.isEmpty()) {
		    leaves(root, needle, out, new HashSet<>());
		    out.sort(Comparator.comparing(e -> e.name.toLowerCase()));
		} else {
		    Pagina cur = path.isEmpty() ? root : path.get(path.size() - 1).pag;
		    if(!path.isEmpty())
			out.add(new Entry(null, false, true, "..."));
		    List<PagButton> kids = tree.get(cur);
		    if(kids != null) {
			for(PagButton b : kids)
			    out.add(new Entry(b, tree.containsKey(b.pag), false, b.name()));
		    }
		}
	    } else if(tab == TAB_FAV) {
		for(List<PagButton> l : tree.values()) {
		    for(PagButton b : l) {
			if(!tree.containsKey(b.pag) && RecipeFavorites.is(b))
			    out.add(new Entry(b, false, false, b.name()));
		    }
		}
		out.sort(Comparator.comparing(e -> e.name.toLowerCase()));
	    } else if(tab == TAB_HIST) {
		for(String r : hist) {
		    Pagina p = HlUtil.pagina(gui, r);
		    if(p != null)
			out.add(new Entry(p.button(), false, false, p.button().name()));
		}
	    }
	} catch(Loading l) {
	    lastbuild = -10;
	}
	shown = out;
    }

    public void tick(double dt) {
	super.tick(dt);
	if((tab == TAB_BOOK) && !HlOpts.expbook)
	    settab(TAB_CRAFT);
	if(tab != TAB_BOOK)
	    rebuild();
    }

    /* Open the window (on the given tab, if not negative). */
    public static CraftWindow open(GameUI gui, int tab) {
	if((inst == null) || (inst.parent == null)) {
	    inst = new CraftWindow(gui);
	    gui.add(inst, Utils.getprefc("craftwinc", new Coord(UI.scale(120), UI.scale(80))));
	    inst.reqclose(() -> inst.wdgmsg(inst, "close"));
	} else if(!inst.visible()) {
	    inst.show();
	}
	if(tab >= 0)
	    inst.settab(tab);
	inst.raise();
	return(inst);
    }

    public static CraftWindow get() {
	return(((inst != null) && (inst.parent != null)) ? inst : null);
    }

    public static void toggle(GameUI gui) {
	if((inst != null) && (inst.parent != null) && inst.visible()) {
	    inst.wdgmsg(inst, "close");
	} else {
	    open(gui, -1);
	}
    }

    public void destroy() {
	Utils.setprefc("craftwinc", this.c);
	super.destroy();
    }
}
