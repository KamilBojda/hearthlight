package haven;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.*;

/* The command palette: one search over actions and recipes, windows and
 * commands, and the items in the open inventories. With an empty query it
 * shows pinned and recently used entries, then browses the action
 * categories. Up and Down choose, Enter runs, Esc closes, a right click
 * pins or unpins; actions can be dragged onto the belt. */
public class HlPalette extends Widget {
    public static class Command {
	public final String name, icon, kind;
	public final Runnable run;

	/* Whether the command is offered now (e.g. only with an experimental
	 * feature turned on). */
	public java.util.function.BooleanSupplier shown = () -> true;

	public Command(String name, String icon, String kind, Runnable run) {
	    this.name = name; this.icon = icon; this.kind = kind; this.run = run;
	}

	public Command when(java.util.function.BooleanSupplier shown) {
	    this.shown = shown;
	    return(this);
	}
    }

    private static class Entry {
	final String name, kind;
	final MenuGrid.PagButton btn;
	final Command cmd;
	final ItemHit item;
	final boolean cat;
	String tag;
	Text tname, tkind;

	Entry(MenuGrid.PagButton btn, String name, boolean cat, String path) {
	    this.btn = btn; this.cmd = null; this.item = null; this.name = name; this.cat = cat;
	    this.kind = cat ? "Category" : ((path == null) ? "Action" : path);
	}

	Entry(Command cmd) {
	    this.btn = null; this.cmd = cmd; this.item = null; this.name = cmd.name; this.cat = false; this.kind = cmd.kind;
	}

	Entry(ItemHit item) {
	    this.btn = null; this.cmd = null; this.item = item; this.cat = false;
	    this.name = (item.items.size() > 1) ? (item.name + "  ×" + item.items.size()) : item.name;
	    this.kind = item.where;
	}

	String key() {
	    if(btn != null)
		return("a:" + btn.res.name);
	    if(cmd != null)
		return("c:" + cmd.name);
	    return(null);
	}
    }

    /* The items of one name in one inventory. */
    private static class ItemHit {
	final String name, where;
	final Inventory inv;
	final List<GItem> items = new ArrayList<>();

	ItemHit(String name, Inventory inv, String where) {
	    this.name = name; this.inv = inv; this.where = where;
	}
    }

    private final GameUI gui;
    private final List<Command> commands;
    private final TextEntry input;
    private final int rows = 11, rowh = UI.scale(30), pad = HlTheme.pad, inh = UI.scale(30), footh = UI.scale(20);
    private List<Entry> shown = Collections.emptyList();
    private int sel = 0, scroll = 0;
    private String lq = null;
    private MenuGrid.Pagina scope = null, lscope = null;
    private int lseq = -1;
    private double lscan = 0;
    private final Map<MenuGrid.PagButton, Tex> icons = new WeakHashMap<>();
    private final Map<GItem, Tex> itemicons = new WeakHashMap<>();
    private Entry pressed = null, dragging = null, hover = null;
    private Coord pressc;
    private UI.Grab grab;
    private Tex ttt;
    private Entry tte;
    private final List<String> recent = new ArrayList<>(Utils.getprefsl("hl-palette-recent", new String[0]));
    private final List<String> pins = new ArrayList<>(Utils.getprefsl("hl-palette-pins", new String[0]));
    private Text foot;

    /* Items lit up after they were chosen in the palette, until a time. */
    private static final Map<GItem, Double> lit = new WeakHashMap<>();

    public static double litfor(GItem item) {
	synchronized(lit) {
	    Double t = lit.get(item);
	    if(t == null)
		return(-1);
	    double left = t - Utils.rtime();
	    if(left <= 0) {
		lit.remove(item);
		return(-1);
	    }
	    return(left);
	}
    }

    public HlPalette(GameUI gui, List<Command> commands) {
	super(UI.scale(540, 0));
	this.gui = gui;
	this.commands = commands;
	resize(Coord.of(sz.x, pad + inh + UI.scale(6) + (rows * rowh) + footh + pad));
	input = add(new TextEntry(sz.x - (pad * 2), "") {
		public void activate(String text) {
		    run(sel);
		}
	    }, Coord.of(pad, pad));
	input.resize(input.sz.x, inh);
	foot = HlTheme.small.render("Enter runs  ·  right-click pins  ·  drag actions onto the belt  ·  Esc closes", HlTheme.faint);
    }

    public void open() {
	scope = null;
	input.settext("");
	sel = 0;
	scroll = 0;
	lq = null;
	show();
	raise();
	setfocus(input);
	parent.setfocus(this);
    }

    /* Browse a category, as if it had been opened from the list. */
    public void scope(MenuGrid.Pagina p) {
	scope = p;
	sel = 0;
    }

    public void close() {
	hide();
	if(gui.map != null)
	    gui.setfocus(gui.map);
    }

    private static String safename(MenuGrid.PagButton b) {
	try {
	    return(b.name());
	} catch(Loading l) {
	    return(null);
	}
    }

    private static int rank(String name, String q) {
	String n = name.toLowerCase();
	if(n.startsWith(q))
	    return(0);
	if(n.contains(" " + q))
	    return(1);
	if(n.contains(q))
	    return(2);
	return(-1);
    }

    private String pathof(MenuGrid.PagButton b) {
	try {
	    MenuGrid.Pagina p = b.pag.parent();
	    if(p == null)
		return(null);
	    return(p.button().name());
	} catch(Loading l) {
	    return(null);
	}
    }

    /* The entry that a saved key stands for, if it is known now. */
    private Entry resolve(String key, Map<String, MenuGrid.PagButton> bykey) {
	if(key.startsWith("c:")) {
	    for(Command c : commands) {
		if(c.name.equals(key.substring(2)) && c.shown.getAsBoolean())
		    return(new Entry(c));
	    }
	} else if(key.startsWith("a:")) {
	    MenuGrid.PagButton b = bykey.get(key);
	    if(b != null) {
		String n = safename(b);
		if(n != null)
		    return(new Entry(b, n, !gui.menu.children(b.pag).isEmpty(), pathof(b)));
	    }
	}
	return(null);
    }

    private Map<String, MenuGrid.PagButton> buttons() {
	Map<String, MenuGrid.PagButton> ret = new HashMap<>();
	MenuGrid m = gui.menu;
	if(m == null)
	    return(ret);
	Set<MenuGrid.Pagina> all;
	synchronized(m.paginae) {
	    all = new HashSet<>(m.paginae);
	}
	for(MenuGrid.Pagina p : all) {
	    try {
		MenuGrid.PagButton b = p.button();
		ret.put("a:" + b.res.name, b);
	    } catch(Loading e) {
	    }
	}
	return(ret);
    }

    private static String itemname(GItem item) {
	try {
	    ItemInfo.Name nm = ItemInfo.find(ItemInfo.Name.class, item.info());
	    if(nm != null)
		return(nm.str.text);
	} catch(Loading l) {
	}
	try {
	    String rn = item.getres().name;
	    return(rn.substring(rn.lastIndexOf('/') + 1));
	} catch(Loading l) {
	    return(null);
	}
    }

    private static void inventories(Widget w, List<Inventory> out) {
	for(Widget ch = w.child; ch != null; ch = ch.next) {
	    if(ch instanceof Inventory)
		out.add((Inventory)ch);
	    inventories(ch, out);
	}
    }

    private List<ItemHit> finditems(String q) {
	List<Inventory> invs = new ArrayList<>();
	inventories(gui, invs);
	List<ItemHit> ret = new ArrayList<>();
	for(Inventory inv : invs) {
	    Window wnd = inv.getparent(Window.class);
	    String where = ((wnd != null) && (wnd.cap != null)) ? wnd.cap : "Inventory";
	    Map<String, ItemHit> byname = new LinkedHashMap<>();
	    for(Widget ch = inv.child; ch != null; ch = ch.next) {
		if(!(ch instanceof WItem))
		    continue;
		GItem item = ((WItem)ch).item;
		String n = itemname(item);
		if((n == null) || (rank(n, q) < 0))
		    continue;
		byname.computeIfAbsent(n, k -> new ItemHit(k, inv, where)).items.add(item);
	    }
	    ret.addAll(byname.values());
	}
	return(ret);
    }

    private void refresh() {
	MenuGrid m = gui.menu;
	String q = input.text().trim().toLowerCase();
	List<Entry> ret = new ArrayList<>();
	Map<String, MenuGrid.PagButton> bykey = buttons();
	if(q.isEmpty()) {
	    Set<String> seen = new HashSet<>();
	    if(scope == null) {
		List<String> pk = new ArrayList<>(pins);
		for(String r : RecipeFavorites.all())
		    pk.add("a:" + r);
		for(String k : pk) {
		    Entry e = resolve(k, bykey);
		    if((e != null) && seen.add(k)) {
			e.tag = "Pinned";
			ret.add(e);
		    }
		}
		for(String k : recent) {
		    Entry e = resolve(k, bykey);
		    if((e != null) && seen.add(k)) {
			e.tag = "Recent";
			ret.add(e);
		    }
		}
	    }
	    if(m != null) {
		for(MenuGrid.PagButton b : m.children(scope)) {
		    String n = safename(b);
		    if(n != null)
			ret.add(new Entry(b, n, !m.children(b.pag).isEmpty(), null));
		}
	    }
	    if(scope == null) {
		for(Command c : commands) {
		    if(!seen.contains("c:" + c.name) && c.shown.getAsBoolean())
			ret.add(new Entry(c));
		}
	    }
	} else {
	    List<Object[]> ranked = new ArrayList<>();
	    for(Command c : commands) {
		if(!c.shown.getAsBoolean())
		    continue;
		int r = rank(c.name, q);
		if(r >= 0)
		    ranked.add(new Object[] {r * 2, new Entry(c)});
	    }
	    for(MenuGrid.PagButton b : bykey.values()) {
		String n = safename(b);
		if(n == null)
		    continue;
		int r = rank(n, q);
		if(r >= 0)
		    ranked.add(new Object[] {r * 2, new Entry(b, n, !m.children(b.pag).isEmpty(), pathof(b))});
	    }
	    for(ItemHit h : finditems(q))
		ranked.add(new Object[] {(rank(h.name, q) * 2) + 1, new Entry(h)});
	    /* Pinned and recent entries come first among equally good matches. */
	    for(Object[] o : ranked) {
		String k = ((Entry)o[1]).key();
		if((k != null) && (pinned((Entry)o[1]) || recent.contains(k)))
		    o[0] = (Integer)o[0] - 1;
	    }
	    ranked.sort(Comparator.comparing((Object[] o) -> (Integer)o[0]).thenComparing(o -> ((Entry)o[1]).name));
	    for(Object[] o : ranked)
		ret.add((Entry)o[1]);
	}
	for(Entry e : ret) {
	    String k = e.key();
	    if((e.tag == null) && (k != null) && pinned(e))
		e.tag = "Pinned";
	}
	shown = ret;
	sel = Utils.clip(sel, 0, Math.max(0, ret.size() - 1));
	lq = q;
	lscope = scope;
	lseq = (m == null) ? -1 : m.pagseq;
	lscan = Utils.rtime();
    }

    public void tick(double dt) {
	super.tick(dt);
	if(!visible())
	    return;
	MenuGrid m = gui.menu;
	String q = input.text().trim().toLowerCase();
	boolean qch = !q.equals(lq);
	if(qch || (scope != lscope) || ((m != null) && (m.pagseq != lseq)) || (!q.isEmpty() && (Utils.rtime() - lscan > 1.0))) {
	    if(qch) {
		sel = 0;
		scroll = 0;
	    }
	    refresh();
	}
	if(sel < scroll)
	    scroll = sel;
	if(sel >= scroll + rows)
	    scroll = sel - rows + 1;
    }

    private void remember(Entry e) {
	String k = e.key();
	if(k == null)
	    return;
	recent.remove(k);
	recent.add(0, k);
	while(recent.size() > 6)
	    recent.remove(recent.size() - 1);
	Utils.setprefsl("hl-palette-recent", recent);
    }

    /* Actions are pinned by starring them, the same stars as in the craft
     * window; commands have a list of their own. */
    private boolean pinned(Entry e) {
	if(e.btn != null)
	    return(RecipeFavorites.is(e.btn));
	String k = e.key();
	return((k != null) && pins.contains(k));
    }

    private void togglepin(Entry e) {
	if(e.btn != null) {
	    RecipeFavorites.toggle(e.btn);
	} else {
	    String k = e.key();
	    if(k == null)
		return;
	    if(!pins.remove(k))
		pins.add(k);
	    Utils.setprefsl("hl-palette-pins", pins);
	}
	lq = null;
    }

    private void run(int i) {
	if((i < 0) || (i >= shown.size()))
	    return;
	Entry e = shown.get(i);
	if(e.item != null) {
	    close();
	    Window wnd = e.item.inv.getparent(Window.class);
	    if(wnd != null) {
		if(wnd == gui.invwnd()) {
		    if(!wnd.visible())
			gui.dockwnd(wnd);
		} else {
		    wnd.show();
		}
		wnd.raise();
	    }
	    double until = Utils.rtime() + 3.0;
	    synchronized(lit) {
		for(GItem item : e.item.items)
		    lit.put(item, until);
	    }
	} else if(e.cmd != null) {
	    remember(e);
	    close();
	    e.cmd.run.run();
	} else if(e.cat) {
	    scope = e.btn.pag;
	    input.settext("");
	    sel = 0;
	} else {
	    remember(e);
	    close();
	    gui.menu.use(e.btn, new MenuGrid.Interaction(), false);
	}
    }

    private void back() {
	if(scope != null) {
	    try {
		scope = scope.parent();
	    } catch(Loading l) {
		scope = null;
	    }
	    sel = 0;
	}
    }

    public boolean keydown(KeyDownEvent ev) {
	switch(ev.code) {
	case KeyEvent.VK_ESCAPE:
	    if(scope != null)
		back();
	    else
		close();
	    return(true);
	case KeyEvent.VK_DOWN:
	    sel = Math.min(sel + 1, Math.max(0, shown.size() - 1));
	    return(true);
	case KeyEvent.VK_UP:
	    sel = Math.max(sel - 1, 0);
	    return(true);
	case KeyEvent.VK_ENTER:
	    run(sel);
	    return(true);
	case KeyEvent.VK_BACK_SPACE:
	    if(input.text().isEmpty() && (scope != null)) {
		back();
		return(true);
	    }
	    break;
	}
	return(super.keydown(ev));
    }

    private Coord listul() {
	return(Coord.of(pad, pad + inh + UI.scale(6)));
    }

    private int rowat(Coord c) {
	Coord lu = listul();
	if(!c.isect(lu, Coord.of(sz.x - (pad * 2), rows * rowh)))
	    return(-1);
	int i = scroll + ((c.y - lu.y) / rowh);
	return((i < shown.size()) ? i : -1);
    }

    private Tex icon(MenuGrid.PagButton b, int isz) {
	Tex t = icons.get(b);
	if(t == null) {
	    try {
		java.awt.image.BufferedImage img = b.img();
		if(img != null)
		    icons.put(b, t = new TexI(PUtils.uiscale(img, Coord.of(isz, isz))));
	    } catch(Loading l) {
	    }
	}
	return(t);
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	super.draw(g);
	if(input.text().isEmpty()) {
	    String hint = (scope == null) ? "Search actions, recipes, items, windows and commands" : "Browsing a category — Esc or Backspace goes back";
	    Text h = HlTheme.body.render(hint, HlTheme.faint);
	    g.image(h.tex(), input.c.add(UI.scale(10), (input.sz.y - h.sz().y) / 2));
	    h.dispose();
	}
	Coord lu = listul();
	int isz = rowh - UI.scale(6);
	for(int r = 0; r < rows; r++) {
	    int i = scroll + r;
	    if(i >= shown.size())
		break;
	    Entry e = shown.get(i);
	    Coord ul = lu.add(0, r * rowh);
	    if(i == sel) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 50));
		g.frect(ul, Coord.of(sz.x - (pad * 2), rowh - UI.scale(2)));
		g.chcolor(HlTheme.accent);
		g.frect(ul, Coord.of(UI.scale(2), rowh - UI.scale(2)));
		g.chcolor();
	    } else if(e == hover) {
		g.chcolor(255, 255, 255, 12);
		g.frect(ul, Coord.of(sz.x - (pad * 2), rowh - UI.scale(2)));
		g.chcolor();
	    }
	    Coord ic = ul.add(UI.scale(6), UI.scale(2));
	    if(e.btn != null) {
		Tex t = icon(e.btn, isz);
		if(t != null)
		    g.image(t, ic);
	    } else if(e.item != null) {
		try {
		    GSprite spr = e.item.items.get(0).spr();
		    if(spr != null) {
			Coord ssz = spr.sz();
			double f = Math.min(1.0, (double)isz / Math.max(ssz.x, ssz.y));
			GOut ig = g.reclip(ic, Coord.of(isz, isz));
			if(f < 1.0) {
			    GItem gi = e.item.items.get(0);
			    Tex t = itemicons.get(gi);
			    if(t == null)
				itemicons.put(gi, t = new TexI(PUtils.uiscale(((GSprite.ImageSprite)spr).image(), Coord.of(isz, isz))));
			    ig.image(t, Coord.z);
			} else {
			    spr.draw(ig);
			}
		    }
		} catch(Loading | ClassCastException l) {
		    HlIcons.draw(g, "inv", ic.add(isz / 2, isz / 2), UI.scale(18), HlTheme.dim);
		}
	    } else {
		HlIcons.draw(g, e.cmd.icon, ic.add(isz / 2, isz / 2), UI.scale(18), HlTheme.hot);
	    }
	    if(e.tname == null) {
		e.tname = HlTheme.body.render(e.cat ? (e.name + "  ›") : e.name, e.cat ? HlTheme.hot : HlTheme.text);
		String k = (e.tag != null) ? (e.tag + "  ·  " + e.kind) : e.kind;
		e.tkind = HlTheme.small.render(k, "Pinned".equals(e.tag) ? HlTheme.hot : HlTheme.faint);
	    }
	    g.image(e.tname.tex(), ul.add(isz + UI.scale(14), (rowh - e.tname.sz().y) / 2 - UI.scale(1)));
	    g.aimage(e.tkind.tex(), ul.add(sz.x - (pad * 2) - UI.scale(8), rowh / 2), 1.0, 0.5);
	}
	if(shown.isEmpty()) {
	    Text t = HlTheme.body.render("No matches", HlTheme.faint);
	    g.image(t.tex(), lu.add(UI.scale(8), UI.scale(6)));
	    t.dispose();
	}
	g.aimage(foot.tex(), Coord.of(sz.x / 2, sz.y - pad - (footh / 2)), 0.5, 0.5);
	if(dragging != null) {
	    final MenuGrid.PagButton d = dragging.btn;
	    ui.drawafter(new UI.AfterDraw() {
		    public void draw(GOut ag) {
			try {
			    GSprite ds = d.spr();
			    ds.draw(ag.reclip(ui.mc.sub(ds.sz().div(2)), ds.sz()));
			} catch(Loading l) {
			}
		    }
		});
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.propagate(this))
	    return(true);
	int i = rowat(ev.c);
	if((ev.b == 1) && (i >= 0)) {
	    pressed = shown.get(i);
	    pressc = ev.c;
	    sel = i;
	    grab = ui.grabmouse(this);
	    return(true);
	}
	if(ev.b == 3) {
	    if((i >= 0) && (shown.get(i).key() != null))
		togglepin(shown.get(i));
	    else
		back();
	    return(true);
	}
	return(checkhit(ev.c));
    }

    public void mousemove(MouseMoveEvent ev) {
	int i = rowat(ev.c);
	hover = (i >= 0) ? shown.get(i) : null;
	if((pressed != null) && (dragging == null) && (pressed.btn != null) && !pressed.cat && (ev.c.dist(pressc) > UI.scale(6)))
	    dragging = pressed;
	super.mousemove(ev);
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((ev.b == 1) && (grab != null)) {
	    grab.remove();
	    grab = null;
	    if(dragging != null) {
		DropTarget.dropthing(ui.root, ui.mc, dragging.btn.pag);
	    } else if((pressed != null) && (rowat(ev.c) >= 0) && (shown.get(rowat(ev.c)) == pressed)) {
		run(shown.indexOf(pressed));
	    }
	    pressed = null;
	    dragging = null;
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	sel = Utils.clip(sel + ev.a, 0, Math.max(0, shown.size() - 1));
	return(true);
    }

    public Object tooltip(Coord c, Widget prev) {
	int i = rowat(c);
	if(i < 0)
	    return(super.tooltip(c, prev));
	Entry e = shown.get(i);
	if(e.btn == null)
	    return(null);
	if(e != tte) {
	    try {
		java.awt.image.BufferedImage ti = e.btn.rendertt(true);
		if(ttt != null)
		    ttt.dispose();
		ttt = (ti == null) ? null : new TexI(ti);
		tte = e;
	    } catch(Loading l) {
		return(null);
	    }
	}
	return(ttt);
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
