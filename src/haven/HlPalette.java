package haven;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.regex.*;

/* The command palette: one search over actions and recipes, buildings,
 * windows and commands, the items in the open inventories, the client's
 * settings and the map markers, with a preview of the chosen entry beside
 * the list.
 *
 * The search can be narrowed to one kind with a prefix (c: crafting,
 * b: building, a: actions, i: items, s: settings, m: markers) or with Tab.
 * It matches the start of words, initials ("ss" finds Stone Spade), letters
 * in order and small typos, and remembers which entry was chosen for a
 * query. "10 linen" crafts a recipe ten times; "=" calculates, and "3h
 * real" or "2h game" turns real time into game time and back. "fep:str" and
 * "att:survival" (with >, >=, <, <=, = and a number to narrow them) find the
 * food and gear that give it, at hand and seen before, and the recipes
 * that make it (HlStats).
 *
 * With an empty query it shows pinned and recently used entries, then
 * browses the action categories. Up and Down choose, Enter runs, Left and
 * Right change a value, Esc closes, a right click pins or unpins; actions
 * can be dragged onto the belt. */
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

	/* For a switch: whether it is on (its menu button is lit then). */
	public java.util.function.BooleanSupplier on = null;
	public Command on(java.util.function.BooleanSupplier on) {
	    this.on = on;
	    return(this);
	}

	/* Whether it has a button in the game menu (HlMenu), to go on a hotbar. */
	public boolean menu = false;
	public Command menu() {
	    this.menu = true;
	    return(this);
	}

	/* The folder of the game menu it goes in, if not the one of its kind. */
	public String folder = null;
	public Command in(String folder) {
	    this.folder = folder;
	    return(this);
	}
    }

    private static class Entry {
	final String name, kind;
	final MenuGrid.PagButton btn;
	final Command cmd;
	final ItemHit item;
	final HlTools.Setting set;
	final MapFile.Marker mark;
	final String calc;
	final boolean cat;
	int count = 0;	/* craft a recipe this many times */
	String tag;
	HlStats.Seen seen;	/* fep:/att: food or gear seen before, not carried now */
	HlStats.Food food;	/* fep: a dish handled before, and its recipe (btn) if known */
	String stat;	/* fep:/att: the values the query asks about */
	double skey;
	Text tname, tkind;

	private Entry(String name, String kind, MenuGrid.PagButton btn, Command cmd, ItemHit item, HlTools.Setting set, MapFile.Marker mark, String calc, boolean cat) {
	    this.name = name; this.kind = kind; this.btn = btn; this.cmd = cmd; this.item = item;
	    this.set = set; this.mark = mark; this.calc = calc; this.cat = cat;
	}

	Entry(MenuGrid.PagButton btn, String name, boolean cat, String path) {
	    this(name, cat ? "Category" : ((path == null) ? "Action" : path), btn, null, null, null, null, null, cat);
	}

	Entry(Command cmd) {
	    this(cmd.name, cmd.kind, null, cmd, null, null, null, null, false);
	}

	Entry(ItemHit item) {
	    this((item.items.size() > 1) ? (item.name + "  ×" + item.items.size()) : item.name, item.where, null, null, item, null, null, null, false);
	}

	Entry(HlTools.Setting set) {
	    this(set.name, "Settings → " + set.tab, null, null, null, set, null, null, false);
	}

	Entry(MapFile.Marker mark) {
	    this(mark.nm, "Marker", null, null, null, null, mark, null, false);
	}

	Entry(String calc, String result) {
	    this(calc, "Result", null, null, null, null, null, result, false);
	}

	Entry(HlStats.Seen seen, String kind) {
	    this(seen.name, kind, null, null, null, null, null, null, false);
	    this.seen = seen;
	}

	Entry(HlStats.Food food, MenuGrid.PagButton btn) {
	    this(food.name, ((btn == null) ? "Not in your craft menu" : "Recipe") + " · " + (food.ingr.isEmpty() ? "q10" : (food.ingredients() + " · q10")),
		 btn, null, null, null, null, null, false);
	    this.food = food;
	}

	boolean craftable() {
	    return((btn != null) && !cat && btn.res.name.startsWith("paginae/craft/"));
	}

	String key() {
	    if(btn != null)
		return("a:" + btn.res.name);
	    if(cmd != null)
		return("c:" + cmd.name);
	    if(set != null)
		return("s:" + set.tab + "/" + set.name);
	    if(mark != null)
		return("m:" + mark.nm);
	    return(null);
	}
    }

    /* The items of one name in one inventory. */
    private static class ItemHit {
	final String name, where;
	final Widget inv;	/* an inventory, or the equipment */
	final List<GItem> items = new ArrayList<>();

	ItemHit(String name, Widget inv, String where) {
	    this.name = name; this.inv = inv; this.where = where;
	}
    }

    /* What the search covers: all, or one kind (prefix or Tab). */
    private static final String[] scopenames = {"All", "Crafting", "Building", "Actions", "Items", "Settings", "Markers"};
    private static final String[] scopekeys = {null, "c", "b", "a", "i", "s", "m"};
    private static final int ALL = 0, CRAFT = 1, BUILD = 2, ACT = 3, ITEMS = 4, SETS = 5, MARKS = 6;
    private static final Pattern SCOPEQ = Pattern.compile("^([a-z]):\\s*(.*)$");
    private static final Pattern COUNTQ = Pattern.compile("^(\\d{1,4})\\s*[x×]?\\s+(\\S.*)$");
    private static final Pattern TIMEQ = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s*(d|h|m|min|s)\\s+(real|game)$");

    private final GameUI gui;
    private final List<Command> commands;
    private final TextEntry input;
    private final int rows = 11, rowh = UI.scale(30), pad = HlTheme.pad, inh = UI.scale(30), footh = UI.scale(20);
    private final int listw = UI.scale(540), pvw = UI.scale(280), gap = UI.scale(10);
    private List<Entry> shown = Collections.emptyList();
    private int sel = 0, scroll = 0, tabscope = 0, qscope = 0;
    private String lq = null;
    private int ltab = -1;
    private MenuGrid.Pagina scope = null, lscope = null;
    private int lseq = -1;
    private double lscan = 0;
    private final Map<MenuGrid.PagButton, Tex> icons = new WeakHashMap<>();
    private final Map<GItem, Tex> itemicons = new WeakHashMap<>();
    private Entry pressed = null, dragging = null, hover = null;
    private Coord pressc;
    private UI.Grab grab;
    private final List<String> recent = new ArrayList<>(Utils.getprefsl("hl-palette-recent", new String[0]));
    private final List<String> pins = new ArrayList<>(Utils.getprefsl("hl-palette-pins", new String[0]));
    private Text foot;
    private List<HlTools.Setting> settings = null;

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
	super(Coord.z);
	this.gui = gui;
	this.commands = commands;
	resize(Coord.of(pad + listw + gap + pvw + pad, pad + inh + UI.scale(6) + (rows * rowh) + footh + pad));
	input = add(new TextEntry(listw, "") {
		public void activate(String text) {
		    run(sel);
		}
	    }, Coord.of(pad, pad));
	input.resize(input.sz.x, inh);
	foot = HlTheme.small.render("Enter runs  ·  Tab or c: b: a: i: s: m: narrow  ·  = calculates  ·  right-click pins  ·  Esc closes", HlTheme.faint);
    }

    public void open() {
	statfilter = null;
	scope = null;
	input.settext("");
	sel = 0;
	scroll = 0;
	lq = null;
	settings = null;	/* made again: the settings may have changed */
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
	statfilter = null;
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

    /* How well a name matches a query (HlMatch): lower is better, -1 not at all. */
    static int rank(String name, String q) {
	return(HlMatch.rank(name, q));
    }

    /* What was chosen for a query (and its beginnings), to put it first
     * next time. */
    private static final int LEARNMAX = 400;
    private final LinkedHashMap<String, String> learned = new LinkedHashMap<String, String>(64, 0.75f, true) {
	    protected boolean removeEldestEntry(Map.Entry<String, String> e) {return(size() > LEARNMAX);}
	};
    {
	for(String l : Utils.getprefsl("hl-palette-learned", new String[0])) {
	    int i = l.indexOf('\t');
	    if(i > 0)
		learned.put(l.substring(0, i), l.substring(i + 1));
	}
    }

    private void learn(String q, Entry e) {
	String k = e.key();
	if((k == null) || q.isEmpty())
	    return;
	for(int i = Math.min(2, q.length()); i <= q.length(); i++)
	    learned.put(q.substring(0, i), k);
	List<String> l = new ArrayList<>();
	for(Map.Entry<String, String> le : learned.entrySet())
	    l.add(le.getKey() + "\t" + le.getValue());
	Utils.setprefsl("hl-palette-learned", l);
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

    private static int kindof(MenuGrid.PagButton b) {
	String n = b.res.name;
	if(n.startsWith("paginae/craft/"))
	    return(CRAFT);
	if(n.startsWith("paginae/bld/"))
	    return(BUILD);
	return(ACT);
    }

    private List<HlTools.Setting> settings() {
	if(settings == null)
	    settings = new HlTools(gui, true).catalog();
	return(settings);
    }

    private List<MapFile.Marker> markers() {
	List<MapFile.Marker> ret = new ArrayList<>();
	if(gui.mmap == null)
	    return(ret);
	MapFile file = gui.mmap.file;
	if(!file.lock.readLock().tryLock())
	    return(ret);
	try {
	    for(MapFile.Marker m : file.markers) {
		if((m.nm != null) && !m.nm.isEmpty())
		    ret.add(m);
	    }
	} finally {
	    file.lock.readLock().unlock();
	}
	return(ret);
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
	} else if(key.startsWith("s:")) {
	    for(HlTools.Setting s : settings()) {
		if(key.equals("s:" + s.tab + "/" + s.name))
		    return(new Entry(s));
	    }
	} else if(key.startsWith("m:")) {
	    for(MapFile.Marker m : markers()) {
		if(key.equals("m:" + m.nm))
		    return(new Entry(m));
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

    static String itemname(GItem item) {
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

    /* The query without its scope prefix; sets qscope. */
    private String parse(String text) {
	String q = text.trim().toLowerCase();
	qscope = tabscope;
	Matcher m = SCOPEQ.matcher(q);
	if(m.matches()) {
	    for(int i = 1; i < scopekeys.length; i++) {
		if(scopekeys[i].equals(m.group(1))) {
		    qscope = i;
		    q = m.group(2).trim();
		    break;
		}
	    }
	}
	return(q);
    }

    private boolean in(int kind) {
	return((qscope == ALL) || (qscope == kind));
    }

    /* "10 linen": the number of times to craft (0 when none is given), and
     * the query without it. */
    private int count(String q) {
	if(TIMEQ.matcher(q).matches() || !in(CRAFT))
	    return(0);
	Matcher cm = COUNTQ.matcher(q);
	return(cm.matches() ? Integer.parseInt(cm.group(1)) : 0);
    }

    private String nocount(String q) {
	if(count(q) == 0)
	    return(q);
	Matcher cm = COUNTQ.matcher(q);
	cm.matches();
	return(cm.group(2));
    }

    /* While a fep:/att: query is shown: which items the inventories keep
     * bright (the others are dimmed). */
    public static volatile java.util.function.Predicate<GItem> statfilter = null;

    /* fep:str, att:survival>2 ...: the food and gear carried and in open
     * containers that give it; the recipes that make such (as the craft
     * menu describes them, and for fep: the dishes handled before); then
     * what was seen before elsewhere. */
    private void stats(HlStats.Query sq, List<Entry> ret) {
	List<WItem> ws = new ArrayList<>();
	HlStats.witems(gui, ws);
	Map<String, ItemHit> groups = new LinkedHashMap<>();
	Map<ItemHit, Map<String, Double>> best = new HashMap<>();
	Set<GItem> done = new HashSet<>();
	Set<String> carried = new HashSet<>();
	for(WItem w : ws) {
	    if(!done.add(w.item))
		continue;	/* two-handed: in two slots */
	    Map<String, Double> hits = sq.hits(HlStats.of(w.item));
	    if(hits.isEmpty())
		continue;
	    String nm = itemname(w.item);
	    if(nm == null)
		continue;
	    String where = HlStats.where(w);
	    ItemHit h = groups.computeIfAbsent(where + "\0" + nm, k -> new ItemHit(nm, w.parent, where));
	    h.items.add(w.item);
	    Map<String, Double> b = best.get(h);
	    if((b == null) || (sq.ascending() ? (sq.key(hits) < sq.key(b)) : (sq.key(hits) > sq.key(b))))
		best.put(h, hits);
	    carried.add(nm);
	}
	List<Entry> found = new ArrayList<>();
	for(ItemHit h : groups.values()) {
	    Entry e = new Entry(h);
	    e.stat = HlStats.text(best.get(h));
	    e.skey = sq.key(best.get(h));
	    found.add(e);
	}
	long now = System.currentTimeMillis();
	List<Entry> before = new ArrayList<>();
	for(HlStats.Seen s : HlStats.seen(gui)) {
	    if(carried.contains(s.name))
		continue;
	    Map<String, Double> hits = sq.hits(s.fep, s.att);
	    if(hits.isEmpty())
		continue;
	    Entry e = new Entry(s, "Seen · " + s.when(now));
	    e.stat = HlStats.text(hits);
	    e.skey = sq.key(hits);
	    before.add(e);
	}
	List<Entry> recipes = new ArrayList<>();
	Map<String, MenuGrid.PagButton> craft = new HashMap<>();
	for(MenuGrid.PagButton b : buttons().values()) {
	    String n = safename(b);
	    if((n == null) || !b.res.name.startsWith("paginae/craft/"))
		continue;
	    craft.put(n.toLowerCase(), b);
	    /* what the craft menu says the recipe makes */
	    Map<String, Double> hits = sq.hits(HlStats.of(b));
	    if(hits.isEmpty())
		continue;
	    Entry e = new Entry(n, "Recipe · as the craft menu shows it", b, null, null, null, null, null, false);
	    e.stat = HlStats.text(hits);
	    e.skey = sq.key(hits);
	    recipes.add(e);
	}
	if(sq.food) {
	    /* the dishes handled before, each mix of ingredients on its own
	     * row, with the recipe that makes it */
	    for(HlStats.Food d : HlStats.foods()) {
		Map<String, Double> hits = sq.hits(d.fep, Collections.emptyMap());
		if(hits.isEmpty())
		    continue;
		Entry e = new Entry(d, craft.get(d.name.toLowerCase()));
		e.stat = HlStats.text(hits);
		e.skey = sq.key(hits);
		recipes.add(e);
	    }
	}
	Comparator<Entry> order = Comparator.comparingDouble((Entry e) -> sq.ascending() ? e.skey : -e.skey).thenComparing(e -> e.name);
	found.sort(order);
	/* recipes you have first, then dishes you cannot make from the menu */
	recipes.sort(Comparator.comparing((Entry e) -> e.btn == null).thenComparing(order));
	before.sort(order);
	/* what is at hand first, then recipes, then what was seen before */
	ret.addAll(found);
	ret.addAll(recipes);
	ret.addAll(before);
	statfilter = sq.filter();
    }

    private void refresh() {
	MenuGrid m = gui.menu;
	String q = parse(input.text());
	List<Entry> ret = new ArrayList<>();
	HlStats.Query sq = null;
	Map<String, MenuGrid.PagButton> bykey = buttons();
	if(q.isEmpty() && (qscope == ALL)) {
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
	} else if((sq = HlStats.Query.parse(q)) != null) {
	    stats(sq, ret);
	} else if(q.startsWith("=")) {
	    String r = HlCalc.eval(q.substring(1));
	    ret.add(new Entry(q.substring(1).trim().isEmpty() ? "=" : ("= " + q.substring(1).trim()), (r == null) ? "?" : r));
	} else {
	    /* "3h real" first: "3 h real" would otherwise read as three of "h real". */
	    Matcher tm = TIMEQ.matcher(q);
	    if(tm.matches() && (qscope == ALL)) {
		String r = HlCalc.time(Double.parseDouble(tm.group(1)), tm.group(2), tm.group(3).equals("real"));
		if(r != null)
		    ret.add(new Entry(q, r));
	    }
	    int count = count(q);
	    q = nocount(q);
	    List<Object[]> ranked = new ArrayList<>();
	    if(in(ACT)) {
		for(Command c : commands) {
		    if(!c.shown.getAsBoolean())
			continue;
		    int r = rank(c.name, q);
		    if(r >= 0)
			ranked.add(new Object[] {r * 2, new Entry(c)});
		}
	    }
	    for(MenuGrid.PagButton b : bykey.values()) {
		if(!in(kindof(b)) || HlMenu.ours(b.res.name))
		    continue;	/* Hearthlight's own: found as commands */
		String n = safename(b);
		if(n == null)
		    continue;
		int r = rank(n, q);
		if(r >= 0) {
		    Entry e = new Entry(b, n, !m.children(b.pag).isEmpty(), pathof(b));
		    if((count > 1) && e.craftable())
			e.count = count;
		    ranked.add(new Object[] {r * 2, e});
		}
	    }
	    if(in(ITEMS)) {
		for(ItemHit h : finditems(q))
		    ranked.add(new Object[] {(rank(h.name, q) * 2) + 1, new Entry(h)});
	    }
	    if(in(SETS)) {
		for(HlTools.Setting s : settings()) {
		    int r = rank(s.name, q);
		    if(r >= 0)
			ranked.add(new Object[] {(r * 2) + 1, new Entry(s)});
		}
	    }
	    if(in(MARKS)) {
		for(MapFile.Marker mk : markers()) {
		    int r = rank(mk.nm, q);
		    if(r >= 0)
			ranked.add(new Object[] {(r * 2) + ((qscope == MARKS) ? 0 : 3), new Entry(mk)});
		}
	    }
	    /* What was chosen for this query before comes first; pinned and
	     * recent entries come first among equally good matches. */
	    String lk = learned.get(q);
	    for(Object[] o : ranked) {
		Entry e = (Entry)o[1];
		String k = e.key();
		if((k != null) && k.equals(lk))
		    o[0] = -100;
		else if((k != null) && (pinned(e) || recent.contains(k)))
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
	if(sq == null)
	    statfilter = null;
	shown = ret;
	sel = Utils.clip(sel, 0, Math.max(0, ret.size() - 1));
	lq = input.text();
	ltab = tabscope;
	lscope = scope;
	lseq = (m == null) ? -1 : m.pagseq;
	lscan = Utils.rtime();
	pve = null;
    }

    public void tick(double dt) {
	super.tick(dt);
	if(!visible())
	    return;
	MenuGrid m = gui.menu;
	String text = input.text();
	boolean qch = !text.equals(lq) || (tabscope != ltab);
	if(qch || (scope != lscope) || ((m != null) && (m.pagseq != lseq)) || (!text.trim().isEmpty() && (Utils.rtime() - lscan > 1.0))) {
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
	/* learnt without a count: "10 linen" teaches what "linen" means */
	learn(nocount(parse(input.text())), e);
	recent.remove(k);
	recent.add(0, k);
	while(recent.size() > 6)
	    recent.remove(recent.size() - 1);
	Utils.setprefsl("hl-palette-recent", recent);
    }

    /* Actions are pinned by starring them, the same stars as in the craft
     * window; the others have a list of their own. */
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

    /* A recipe to craft a number of times once its crafting panel opens. */
    private static String pendname = null;
    private static int pendn = 0;
    private static double penduntil = 0;

    public static void tick(GameUI gui) {
	if(pendname == null)
	    return;
	if(Utils.rtime() > penduntil) {
	    gui.error("The crafting panel of " + pendname + " did not open.");
	    pendname = null;
	    return;
	}
	Makewindow mk = gui.makewindow();
	if((mk != null) && (mk.rcpnm != null) && mk.rcpnm.equalsIgnoreCase(pendname)) {
	    int n = pendn;
	    pendname = null;
	    BookCraft.craftn(gui, mk, n);
	}
    }

    private void run(int i) {
	if((i < 0) || (i >= shown.size()))
	    return;
	Entry e = shown.get(i);
	if(e.calc != null) {
	    /* copy the answer */
	    try {
		java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(e.calc), null);
		gui.ui.msg("Copied " + e.calc + ".", Color.WHITE, null);
	    } catch(Exception ex) {
	    }
	} else if(e.set != null) {
	    /* stays open, to see the change */
	    remember(e);
	    if(e.set.adjustable())
		e.set.inc();
	    else
		e.set.click();
	} else if(e.mark != null) {
	    remember(e);
	    close();
	    if(gui.mapfile != null) {
		if(!gui.mapfile.visible())
		    gui.togglemap();
		gui.mapfile.focus(e.mark);
	    }
	} else if((e.food != null) && (e.btn == null)) {
	    close();
	    gui.ui.msg("No recipe called " + e.food.name + " in your craft menu.", Color.WHITE, null);
	} else if(e.seen != null) {
	    close();
	    gui.ui.msg(e.seen.name + ": last seen in " + e.seen.when(System.currentTimeMillis()) + ".", Color.WHITE, null);
	} else if(e.item != null) {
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
	    if(e.count > 1) {
		pendname = e.name;
		pendn = e.count;
		penduntil = Utils.rtime() + 6.0;
	    }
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

    private Entry selected() {
	return(((sel >= 0) && (sel < shown.size())) ? shown.get(sel) : null);
    }

    public boolean keydown(KeyDownEvent ev) {
	Entry se = selected();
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
	case KeyEvent.VK_TAB:
	    /* the next kind to search in (Shift: the one before) */
	    tabscope = (tabscope + (ui.modshift ? scopenames.length - 1 : 1)) % scopenames.length;
	    return(true);
	case KeyEvent.VK_LEFT:
	case KeyEvent.VK_RIGHT:
	    if((se != null) && (se.set != null) && se.set.adjustable()) {
		if(ev.code == KeyEvent.VK_LEFT)
		    se.set.dec();
		else
		    se.set.inc();
		return(true);
	    }
	    break;
	case KeyEvent.VK_ENTER:
	    run(sel);
	    return(true);
	case KeyEvent.VK_BACK_SPACE:
	    if(input.text().isEmpty()) {
		if(scope != null) {
		    back();
		    return(true);
		}
		if(tabscope != ALL) {
		    tabscope = ALL;
		    return(true);
		}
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
	if(!c.isect(lu, Coord.of(listw, rows * rowh)))
	    return(-1);
	int i = scroll + ((c.y - lu.y) / rowh);
	return((i < shown.size()) ? i : -1);
    }

    private Tex icon(MenuGrid.PagButton b, int isz) {
	Tex t = icons.get(b);
	if(t == null) {
	    try {
		BufferedImage img = b.img();
		if(img != null)
		    icons.put(b, t = new TexI(PUtils.uiscale(img, Coord.of(isz, isz))));
	    } catch(Loading l) {
	    }
	}
	return(t);
    }

    /* The preview of the chosen entry, made again when it changes. */
    private Entry pve = null;
    private Tex pvt = null;
    private String pvstate = null;

    private BufferedImage fit(BufferedImage img, int w) {
	if((img == null) || (img.getWidth() <= w))
	    return(img);
	return(PUtils.uiscale(img, Coord.of(w, (img.getHeight() * w) / img.getWidth())));
    }

    private BufferedImage lines(int w, String title, Color tc, String... rest) {
	List<BufferedImage> parts = new ArrayList<>();
	parts.add(HlTheme.bold.renderwrap(title, tc, w).img);
	for(String s : rest) {
	    if(s != null)
		parts.add(HlTheme.body.renderwrap(s, HlTheme.dim, w).img);
	}
	return(ItemInfo.catimgs(UI.scale(6), parts.toArray(new BufferedImage[0])));
    }

    private BufferedImage preview(Entry e, int w) {
	if(e.calc != null)
	    return(lines(w, e.calc, HlTheme.hot, e.name, "Enter copies the answer."));
	if(e.set != null) {
	    String st = e.set.state();
	    return(lines(w, e.set.name, HlTheme.text, e.kind, (st == null) ? null : ("Now: " + st),
			 e.set.adjustable() ? "Left and Right change it; Enter raises it." : "Enter changes it; the palette stays open."));
	}
	if(e.mark != null) {
	    String where = null;
	    MiniMap.Location loc = HlUtil.sessloc(gui);
	    Gob pl = (gui.map == null) ? null : gui.map.player();
	    if((loc != null) && (pl != null) && (e.mark.seg == loc.seg.id)) {
		Coord2d mc = e.mark.tc.sub(loc.tc).mul(MCache.tilesz).add(MCache.tilesz.div(2));
		where = String.format("%.0f tiles %s of you", HlUtil.tiles(pl.rc, mc), HlUtil.compass(pl.rc, mc));
	    }
	    return(lines(w, e.mark.nm, HlTheme.text, "Map marker", where, "Enter shows it on the map."));
	}
	if(e.food != null) {
	    HlStats.Food d = e.food;
	    return(lines(w, d.name, HlTheme.text,
			 d.ingr.isEmpty() ? null : ("Made with " + d.ingredients() + "."),
			 "FEPs at quality 10: " + HlStats.text(d.fep) + ". Higher quality gives more (by the square root).",
			 "Noted " + HlStats.ago(System.currentTimeMillis() - d.when) + ".",
			 (e.btn != null) ? "Enter opens the recipe." : "This dish is not in your craft menu."));
	}
	if(e.seen != null) {
	    HlStats.Seen s = e.seen;
	    return(lines(w, s.name, HlTheme.text, "Not at hand now. Last seen in " + s.when(System.currentTimeMillis()) + ".",
			 s.fep.isEmpty() ? null : ("FEPs: " + HlStats.text(s.fep)), s.att.isEmpty() ? null : ("Bonuses: " + HlStats.text(s.att))));
	}
	if(e.item != null) {
	    try {
		return(fit(ItemInfo.longtip(e.item.items.get(0).info()), w));
	    } catch(Loading l) {
		return(null);
	    }
	}
	if(e.cmd != null)
	    return(lines(w, e.cmd.name, HlTheme.text, e.cmd.kind, "Enter runs it."));
	if(e.btn != null) {
	    BufferedImage tt;
	    try {
		tt = e.btn.rendertt(true);
	    } catch(Loading l) {
		return(null);
	    }
	    if(e.count > 1)
		return(ItemInfo.catimgs(UI.scale(6), lines(w, "Craft " + e.count + " times", HlTheme.hot, "Enter opens the recipe and crafts it " + e.count + " times."), fit(tt, w)));
	    if(e.cat)
		return(lines(w, e.name, HlTheme.hot, "Category", "Enter opens it."));
	    return(fit(tt, w));
	}
	return(null);
    }

    private void drawpreview(GOut g, Coord ul, Coord psz) {
	HlDraw.field(g, ul, psz, HlDraw.darker(HlTheme.bg, 0.15), HlTheme.edge, 4);
	Entry e = selected();
	if(e == null)
	    return;
	String st = (e.set != null) ? e.set.state() : null;
	if((e != pve) || !Objects.equals(st, pvstate)) {
	    BufferedImage img = preview(e, psz.x - UI.scale(16));
	    if(img == null)
		return;	/* loading: again next frame */
	    if(pvt != null)
		pvt.dispose();
	    pvt = new TexI(img);
	    pve = e;
	    pvstate = st;
	}
	g.reclip(ul.add(UI.scale(8), UI.scale(8)), psz.sub(UI.scale(16), UI.scale(16))).image(pvt, Coord.z);
    }

    private final Map<String, Tex> statetex = new HashMap<>();
    private Tex statetex(String s, boolean on) {
	return(statetex.computeIfAbsent((on ? "1" : "0") + s, k -> new TexI(HlTheme.small.render(s, on ? HlTheme.hot : HlTheme.dim).img)));
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	super.draw(g);
	int sc = (qscope != ALL) ? qscope : tabscope;
	if(input.text().isEmpty()) {
	    String hint = (scope != null) ? "Browsing a category — Esc or Backspace goes back"
		: (tabscope == ALL) ? "Search actions, recipes, items, settings, markers — = calculates, fep: att: find food and gear"
		: ("Search in " + scopenames[tabscope].toLowerCase() + " — Tab for the next, Backspace for all");
	    Text h = HlTheme.body.render(hint, HlTheme.faint);
	    g.image(h.tex(), input.c.add(UI.scale(10), (input.sz.y - h.sz().y) / 2));
	    h.dispose();
	}
	if(sc != ALL) {
	    /* the kind searched in, as a chip at the end of the field */
	    Text ct = HlTheme.small.render(scopenames[sc], HlTheme.hot);
	    Coord csz = Coord.of(ct.sz().x + UI.scale(14), inh - UI.scale(10));
	    Coord cul = input.c.add(input.sz.x - csz.x - UI.scale(5), (input.sz.y - csz.y) / 2);
	    HlDraw.field(g, cul, csz, HlDraw.darker(HlTheme.accent, 0.4), HlTheme.accent, csz.y / 2);
	    g.aimage(ct.tex(), cul.add(csz.div(2)), 0.5, 0.5);
	    ct.dispose();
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
		g.frect(ul, Coord.of(listw, rowh - UI.scale(2)));
		g.chcolor(HlTheme.accent);
		g.frect(ul, Coord.of(UI.scale(2), rowh - UI.scale(2)));
		g.chcolor();
	    } else if(e == hover) {
		g.chcolor(255, 255, 255, 12);
		g.frect(ul, Coord.of(listw, rowh - UI.scale(2)));
		g.chcolor();
	    }
	    Coord ic = ul.add(UI.scale(6), UI.scale(2));
	    Coord icc = ic.add(isz / 2, isz / 2);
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
		    HlIcons.draw(g, "inv", icc, UI.scale(18), HlTheme.dim);
		}
	    } else if(e.set != null) {
		HlIcons.draw(g, (e.set.icon == null) ? "opt" : e.set.icon, icc, UI.scale(18), e.set.on() ? HlTheme.hot : HlTheme.dim);
	    } else if(e.mark != null) {
		HlIcons.draw(g, "ico", icc, UI.scale(18), HlTheme.hot);
	    } else if((e.seen != null) || (e.food != null)) {
		HlIcons.draw(g, "inv", icc, UI.scale(18), HlTheme.faint);
	    } else if(e.calc != null) {
		HlIcons.draw(g, "plus", icc, UI.scale(16), HlTheme.hot);
	    } else {
		HlIcons.draw(g, e.cmd.icon, icc, UI.scale(18), HlTheme.hot);
	    }
	    if(e.tname == null) {
		String nm = e.cat ? (e.name + "  ›") : (e.count > 1) ? ("Craft " + e.count + " × " + e.name) : (e.calc != null) ? (e.name + "   " + e.calc) : e.name;
		e.tname = HlTheme.body.render(nm, (e.cat || (e.calc != null)) ? HlTheme.hot : HlTheme.text);
		String k = (e.tag != null) ? (e.tag + "  ·  " + e.kind) : e.kind;
		e.tkind = HlTheme.small.render(k, "Pinned".equals(e.tag) ? HlTheme.hot : HlTheme.faint);
	    }
	    g.image(e.tname.tex(), ul.add(isz + UI.scale(14), (rowh - e.tname.sz().y) / 2 - UI.scale(1)));
	    int kx = listw - UI.scale(8);
	    if(e.stat != null) {
		/* fep:/att: the values asked about */
		Tex stt = statetex(e.stat, true);
		g.aimage(stt, ul.add(kx, rowh / 2), 1.0, 0.5);
		kx -= stt.sz().x + UI.scale(10);
	    }
	    if(e.set != null) {
		/* a setting shows how it is set now */
		String st = e.set.state();
		if(st != null) {
		    Tex stt = statetex(st, e.set.on());
		    g.aimage(stt, ul.add(kx, rowh / 2), 1.0, 0.5);
		    kx -= stt.sz().x + UI.scale(10);
		}
	    }
	    g.aimage(e.tkind.tex(), ul.add(kx, rowh / 2), 1.0, 0.5);
	}
	if(shown.isEmpty()) {
	    Text t = HlTheme.body.render("No matches", HlTheme.faint);
	    g.image(t.tex(), lu.add(UI.scale(8), UI.scale(6)));
	    t.dispose();
	}
	drawpreview(g, Coord.of(pad + listw + gap, pad), Coord.of(pvw, sz.y - (pad * 2) - footh));
	g.aimage(foot.tex(), Coord.of(sz.x / 2, sz.y - pad - (footh / 2)), 0.5, 0.5);
	final MenuGrid.Pagina dp = (dragging == null) ? null : dragpag(dragging);
	if(dp != null) {
	    ui.drawafter(new UI.AfterDraw() {
		    public void draw(GOut ag) {
			try {
			    GSprite ds = dp.button().spr();
			    ds.draw(ag.reclip(ui.mc.sub(ds.sz().div(2)), ds.sz()));
			} catch(Loading l) {
			}
		    }
		});
	}
    }

    /* What dragging an entry to a hotbar puts there: an action, or a
     * command's button in the game menu. */
    private MenuGrid.Pagina dragpag(Entry e) {
	if(e.btn != null)
	    return(e.btn.pag);
	if(e.cmd != null)
	    return(HlMenu.of(gui.menu, e.cmd));
	return(null);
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
	if((pressed != null) && (dragging == null) && !pressed.cat && (ev.c.dist(pressc) > UI.scale(6)) && (dragpag(pressed) != null))
	    dragging = pressed;
	super.mousemove(ev);
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((ev.b == 1) && (grab != null)) {
	    grab.remove();
	    grab = null;
	    if(dragging != null) {
		MenuGrid.Pagina dp = dragpag(dragging);
		if(dp != null)
		    DropTarget.dropthing(ui.root, ui.mc, dp);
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

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
