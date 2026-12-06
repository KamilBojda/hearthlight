package haven;

import haven.resutil.FoodInfo;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.*;

/* What food gives (FEPs) and what gear and gildings give (attribute and
 * skill bonuses), for the palette's "fep:" and "att:" searches; a memory
 * of the food and gear seen in inventories and containers, so that what is
 * not carried now can be found too ("seen before"); and a cookbook of the
 * dishes handled, each ingredient mix with its FEPs at quality 10, so that
 * "fep:" can point at recipes to craft. */
public class HlStats {
    /* ---- reading the values ---- */

    /* FEPs by attribute ("Strength"), the +1 and +2 kinds added up. */
    public static Map<String, Double> feps(List<ItemInfo> info) {
	Map<String, Double> ret = new LinkedHashMap<>();
	FoodInfo f = ItemInfo.find(FoodInfo.class, info);
	if(f == null)
	    return(ret);
	for(FoodInfo.Event ev : f.evs)
	    ret.merge(basename(ev.ev.nm), ev.a, Double::sum);
	return(ret);
    }

    /* "Strength +2" -> "Strength". */
    static String basename(String nm) {
	return(nm.replaceAll("\\s*\\+\\d+\\s*$", "").trim());
    }

    /* Attribute and skill bonuses, of the item and of its gildings. The
     * classes holding them come from the game's resources, so they are
     * read by name. */
    public static Map<String, Double> attrs(List<ItemInfo> info) {
	Map<String, Double> ret = new LinkedHashMap<>();
	try {
	    collect(info, ret, 0);
	} catch(RuntimeException e) {
	}
	return(ret);
    }

    private static void collect(List<?> info, Map<String, Double> out, int depth) {
	if((info == null) || (depth > 3))
	    return;
	for(Object inf : info) {
	    String cn = inf.getClass().getSimpleName();
	    if(cn.equals("AttrMod")) {
		Object tab = HlUtil.fieldval(inf, "tab");
		if(tab == null)
		    tab = HlUtil.fieldval(inf, "mods");
		if(tab instanceof Collection) {
		    for(Object e : (Collection<?>)tab) {
			Object v = HlUtil.fieldval(e, "mod");
			String nm = attrname(HlUtil.fieldval(e, "attr"));
			if((v instanceof Number) && (nm != null))
			    out.merge(nm, ((Number)v).doubleValue(), Double::sum);
		    }
		}
	    } else if(cn.equals("ISlots")) {
		/* the gildings of a piece of gear */
		Object s = HlUtil.fieldval(inf, "s");
		if(s instanceof Collection) {
		    for(Object si : (Collection<?>)s) {
			Object sub = HlUtil.fieldval(si, "info");
			if(sub instanceof List)
			    collect((List<?>)sub, out, depth + 1);
		    }
		}
	    } else if(cn.equals("Slotted")) {
		/* a gilding item: what it gives when set */
		Object sub = HlUtil.fieldval(inf, "sub");
		if(sub instanceof List)
		    collect((List<?>)sub, out, depth + 1);
	    }
	}
    }

    private static String attrname(Object attr) {
	if(attr == null)
	    return(null);
	if(attr instanceof Resource) {
	    Resource.Tooltip tt = ((Resource)attr).layer(Resource.tooltip);
	    return((tt == null) ? null : tt.t);
	}
	try {
	    Method m = attr.getClass().getMethod("name");
	    m.setAccessible(true);
	    Object n = m.invoke(attr);
	    return((n instanceof String) ? (String)n : null);
	} catch(ReflectiveOperationException | RuntimeException e) {
	    return(null);
	}
    }

    /* The values of an item, kept while its info stays the same. */
    public static class Stats {
	final List<ItemInfo> of;
	public final Map<String, Double> fep, att;

	Stats(List<ItemInfo> of) {
	    this.of = of;
	    this.fep = feps(of);
	    this.att = attrs(of);
	}

	public boolean any() {return(!fep.isEmpty() || !att.isEmpty());}
    }

    private static final Map<GItem, Stats> cache = new WeakHashMap<>();

    /* null while the item's info is loading. */
    public static Stats of(GItem item) {
	List<ItemInfo> info;
	try {
	    info = item.info();
	} catch(Loading l) {
	    return(null);
	}
	synchronized(cache) {
	    Stats s = cache.get(item);
	    if((s == null) || (s.of != info))
		cache.put(item, s = new Stats(info));
	    return(s);
	}
    }

    private static final Map<MenuGrid.PagButton, Stats> bcache = new WeakHashMap<>();

    /* What a recipe in the craft menu makes, as the menu's tooltip has it;
     * null while it loads. */
    public static Stats of(MenuGrid.PagButton b) {
	List<ItemInfo> info;
	try {
	    info = b.info();
	} catch(Loading l) {
	    return(null);
	} catch(RuntimeException e) {
	    return(null);	/* a recipe whose info does not build */
	}
	if(info == null)
	    return(null);
	synchronized(bcache) {
	    Stats s = bcache.get(b);
	    if((s == null) || (s.of != info))
		bcache.put(b, s = new Stats(info));
	    return(s);
	}
    }

    /* ---- the query: fep:str, att:survival, fep:agi>=2, att:con<0 ---- */

    private static final Pattern QRE = Pattern.compile("^(fep|att|attr):\\s*([a-z][a-z ]*?)?\\s*(>=|<=|>|<|=)?\\s*(-?\\d+(?:[.,]\\d+)?)?\\s*$");

    public static class Query {
	public final boolean food;	/* fep: (else att:) */
	public final String name;	/* the start of an attribute's name, or "" for any */
	public final String op;		/* null for any value */
	public final double val;

	Query(boolean food, String name, String op, double val) {
	    this.food = food; this.name = name; this.op = op; this.val = val;
	}

	/* "fep:str>1", or null when it is not such a query. */
	public static Query parse(String q) {
	    Matcher m = QRE.matcher(q.trim().toLowerCase());
	    if(!m.matches())
		return(null);
	    String op = m.group(3), num = m.group(4);
	    if((op != null) && (num == null))
		return(new Query(m.group(1).equals("fep"), (m.group(2) == null) ? "" : m.group(2).trim(), null, 0));	/* still typing */
	    if((op == null) && (num != null))
		op = ">=";	/* "fep:str 2" reads as at least 2 */
	    double v = (num == null) ? 0 : Double.parseDouble(num.replace(',', '.'));
	    return(new Query(m.group(1).equals("fep"), (m.group(2) == null) ? "" : m.group(2).trim(), op, v));
	}

	/* Sorted from the smallest value up (the query asks for small ones). */
	public boolean ascending() {
	    return("<".equals(op) || "<=".equals(op));
	}

	boolean test(double v) {
	    if(op == null)
		return(food ? (v > 0) : (v != 0));
	    switch(op) {
	    case ">": return(v > val);
	    case ">=": return(v >= val);
	    case "<": return(v < val);
	    case "<=": return(v <= val);
	    default: return(Math.abs(v - val) < 0.005);
	    }
	}

	/* The values of the attributes the query names that pass its test,
	 * or an empty map when none does. With no name: the total. */
	public Map<String, Double> hits(Map<String, Double> fep, Map<String, Double> att) {
	    Map<String, Double> vals = food ? fep : att;
	    Map<String, Double> ret = new LinkedHashMap<>();
	    if(vals.isEmpty())
		return(ret);
	    if(name.isEmpty()) {
		double t = 0;
		for(double v : vals.values())
		    t += v;
		if(test(t))
		    ret.put(food ? "FEP" : "Total", t);
		return(ret);
	    }
	    for(Map.Entry<String, Double> e : vals.entrySet()) {
		if(e.getKey().toLowerCase().startsWith(name) && test(e.getValue()))
		    ret.put(e.getKey(), e.getValue());
	    }
	    return(ret);
	}

	public Map<String, Double> hits(Stats s) {
	    return((s == null) ? Collections.emptyMap() : hits(s.fep, s.att));
	}

	/* For sorting: the largest (or, ascending, the smallest) hit. */
	public double key(Map<String, Double> hits) {
	    double k = ascending() ? Double.MAX_VALUE : -Double.MAX_VALUE;
	    for(double v : hits.values())
		k = ascending() ? Math.min(k, v) : Math.max(k, v);
	    return(k);
	}

	public Predicate<GItem> filter() {
	    return(item -> !hits(of(item)).isEmpty());
	}
    }

    /* "Strength 2.5, Stealth 1" (names shortened to three letters when
     * there are several). */
    public static String text(Map<String, Double> hits) {
	StringBuilder b = new StringBuilder();
	for(Map.Entry<String, Double> e : hits.entrySet()) {
	    if(b.length() > 0)
		b.append(", ");
	    String n = e.getKey();
	    if((hits.size() > 1) && (n.length() > 3))
		n = n.substring(0, 3);
	    b.append(n).append(' ').append(num(e.getValue()));
	}
	return(b.toString());
    }

    static String num(double v) {
	if(Math.abs(v - Math.rint(v)) < 0.005)
	    return((v > 0 ? "+" : "") + (long)Math.rint(v));
	return((v > 0 ? "+" : "") + String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", ""));
    }

    /* ---- the memory of what was seen ---- */

    public static class Seen {
	public final String name, where;
	public final long when;		/* ms since the epoch */
	public final Map<String, Double> fep, att;

	Seen(String name, String where, long when, Map<String, Double> fep, Map<String, Double> att) {
	    this.name = name; this.where = where; this.when = when; this.fep = fep; this.att = att;
	}

	String line() {
	    return(name + "\t" + where + "\t" + when + "\t" + enc(fep) + "\t" + enc(att));
	}

	static Seen of(String line) {
	    String[] p = line.split("\t", -1);
	    if(p.length < 5)
		return(null);
	    try {
		return(new Seen(p[0], p[1], Long.parseLong(p[2]), dec(p[3]), dec(p[4])));
	    } catch(RuntimeException e) {
		return(null);
	    }
	}

	/* "Cupboard, 2 days ago" */
	public String when(long now) {
	    return(where + ", " + ago(now - when));
	}
    }

    /* "3 h ago" */
    public static String ago(long ms) {
	long m = Math.max(0, ms / 60000);
	return((m < 2) ? "just now" : (m < 120) ? (m + " min ago") : (m < 48 * 60) ? ((m / 60) + " h ago") : ((m / (24 * 60)) + " days ago"));
    }

    static String enc(Map<String, Double> m) {
	StringBuilder b = new StringBuilder();
	for(Map.Entry<String, Double> e : m.entrySet()) {
	    if(b.length() > 0)
		b.append(';');
	    b.append(e.getKey().replace(";", "").replace("=", "")).append('=').append(e.getValue());
	}
	return(b.toString());
    }

    static Map<String, Double> dec(String s) {
	Map<String, Double> ret = new LinkedHashMap<>();
	if(s.isEmpty())
	    return(ret);
	for(String kv : s.split(";")) {
	    int i = kv.indexOf('=');
	    if(i > 0)
		ret.put(kv.substring(0, i), Double.parseDouble(kv.substring(i + 1)));
	}
	return(ret);
    }

    private static final int MAXSEEN = 3000;
    private static final Map<String, Seen> seen = new LinkedHashMap<String, Seen>(64, 0.75f, true) {
	    protected boolean removeEldestEntry(Map.Entry<String, Seen> e) {return(size() > MAXSEEN);}
	};
    private static String loadedfor = null;
    private static boolean dirty = false;
    private static double lastscan = 0, lastsave = 0;

    /* One file per character, beside the game's own files. */
    private static Path file(String chr) {
	Path dir = Config.localdir();
	if(dir == null)
	    return(null);
	return(dir.resolve("hearthlight-seen-" + chr.replaceAll("[^A-Za-z0-9_-]", "_") + ".txt"));
    }

    private static void load(String chr) {
	synchronized(seen) {
	    seen.clear();
	    loadedfor = chr;
	    Path f = file(chr);
	    if((f == null) || !Files.isRegularFile(f))
		return;
	    try {
		for(String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
		    Seen s = Seen.of(l);
		    if(s != null)
			seen.put(s.name, s);
		}
	    } catch(IOException e) {
	    }
	}
    }

    private static void save() {
	List<String> out = new ArrayList<>();
	String chr;
	synchronized(seen) {
	    chr = loadedfor;
	    for(Seen s : seen.values())
		out.add(s.line());
	    dirty = false;
	}
	Path f = (chr == null) ? null : file(chr);
	if(f == null)
	    return;
	try {
	    Path tmp = f.resolveSibling(f.getFileName() + ".new");
	    Files.write(tmp, out, StandardCharsets.UTF_8);
	    Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
	} catch(IOException e) {
	}
    }

    public static List<Seen> seen(GameUI gui) {
	synchronized(seen) {
	    if(!gui.chrid.equals(loadedfor))
		load(gui.chrid);
	    return(new ArrayList<>(seen.values()));
	}
    }

    /* Where an item is: its window's title, or the equipment. */
    public static String where(Widget w) {
	if(w.getparent(Equipory.class) != null)
	    return("Equipment");
	Window wnd = w.getparent(Window.class);
	return(((wnd != null) && (wnd.cap != null)) ? wnd.cap : "Inventory");
    }

    /* Every few seconds: note the food and gear in the open inventories
     * and containers and in the equipment. */
    public static void tick(GameUI gui) {
	double now = Utils.rtime();
	if(now - lastscan < 3.0)
	    return;
	lastscan = now;
	synchronized(seen) {
	    if(!gui.chrid.equals(loadedfor))
		load(gui.chrid);
	}
	long wall = System.currentTimeMillis();
	List<WItem> items = new ArrayList<>();
	witems(gui, items);
	for(WItem w : items) {
	    Stats s = of(w.item);
	    if((s == null) || !s.any())
		continue;
	    String nm = HlPalette.itemname(w.item);
	    if(nm == null)
		continue;
	    cook(w.item, s, nm, wall);
	    Seen n = new Seen(nm, where(w), wall, s.fep, s.att);
	    synchronized(seen) {
		Seen o = seen.get(nm);
		/* the same values in the same place: only now and then */
		if((o == null) || !o.where.equals(n.where) || !o.fep.equals(n.fep) || !o.att.equals(n.att) || (wall - o.when > 600000)) {
		    seen.put(nm, n);
		    dirty = true;
		}
	    }
	}
	if((dirty || fooddirty) && (now - lastsave > 30)) {
	    lastsave = now;
	    if(dirty)
		save();
	    if(fooddirty)
		savefood();
	}
    }

    /* Logging out: keep what was noted. */
    public static void flush() {
	if(dirty)
	    save();
	if(fooddirty)
	    savefood();
    }

    /* ---- the cookbook: the FEPs of each dish and ingredient mix handled ---- */

    /* A dish as made from some ingredients, its FEPs scaled to quality 10
     * (FEPs grow with the square root of quality), so that dishes of any
     * quality compare. */
    public static class Food {
	public final String name;
	public final Map<String, Double> ingr;	/* ingredient -> share (0..1; NaN when not shown) */
	public final Map<String, Double> fep;	/* at quality 10 */
	public final long when;

	Food(String name, Map<String, Double> ingr, Map<String, Double> fep, long when) {
	    this.name = name; this.ingr = ingr; this.fep = fep; this.when = when;
	}

	/* The dish and which ingredients: one entry per such mix. */
	String key() {
	    List<String> ns = new ArrayList<>(ingr.keySet());
	    Collections.sort(ns);
	    return(name + "\0" + String.join("\0", ns));
	}

	/* "Pork 50%, Beef 50%" */
	public String ingredients() {
	    StringBuilder b = new StringBuilder();
	    for(Map.Entry<String, Double> e : ingr.entrySet()) {
		if(b.length() > 0)
		    b.append(", ");
		b.append(e.getKey());
		if(!e.getValue().isNaN())
		    b.append(' ').append(Math.round(e.getValue() * 100)).append('%');
	    }
	    return(b.toString());
	}

	String line() {
	    return(name + "\t" + enc(ingr) + "\t" + when + "\t" + enc(fep));
	}

	static Food of(String line) {
	    String[] p = line.split("\t", -1);
	    if(p.length < 4)
		return(null);
	    try {
		return(new Food(p[0], dec(p[1]), dec(p[3]), Long.parseLong(p[2])));
	    } catch(RuntimeException e) {
		return(null);
	    }
	}
    }

    /* FEPs at quality 10 from FEPs at quality q, rounded to hundredths. */
    static Map<String, Double> base(Map<String, Double> fep, double q) {
	double m = Math.sqrt(q / 10.0);
	Map<String, Double> ret = new LinkedHashMap<>();
	for(Map.Entry<String, Double> e : fep.entrySet())
	    ret.put(e.getKey(), Math.round(e.getValue() / m * 100.0) / 100.0);
	return(ret);
    }

    /* The item's quality, or NaN. */
    static double quality(List<ItemInfo> info) {
	for(ItemInfo inf : info) {
	    if(inf.getClass().getSimpleName().equals("Quality")) {
		Object q = HlUtil.fieldval(inf, "q");
		if(q instanceof Number)
		    return(((Number)q).doubleValue());
	    }
	}
	return(Double.NaN);
    }

    /* What a dish is made of, as its tooltip lists it. Null when spiced:
     * pepper and truffles add FEPs that do not follow quality, so such a
     * dish says little about the recipe. */
    static Map<String, Double> ingredients(List<ItemInfo> info) {
	Map<String, Double> ret = new LinkedHashMap<>();
	for(ItemInfo inf : info) {
	    String cn = inf.getClass().getSimpleName();
	    if(inf instanceof ItemInfo.AdHoc) {
		String t = ((ItemInfo.AdHoc)inf).str.text;
		if(t.equals("Peppered") || t.endsWith("-truffled"))
		    return(null);
	    } else if(cn.equals("Ingredient") || cn.equals("Smoke")) {
		Object n = HlUtil.fieldval(inf, "name");
		Object v = HlUtil.fieldval(inf, "val");
		if(n instanceof String)
		    ret.put(cn.equals("Smoke") ? ("Smoked: " + n) : (String)n, (v instanceof Number) ? ((Number)v).doubleValue() : Double.NaN);
	    }
	}
	return(ret);
    }

    private static final int MAXFOOD = 5000;
    private static final Map<String, Food> foods = new LinkedHashMap<String, Food>(64, 0.75f, true) {
	    protected boolean removeEldestEntry(Map.Entry<String, Food> e) {return(size() > MAXFOOD);}
	};
    private static boolean foodloaded = false, fooddirty = false;

    /* One file for all characters: a dish gives the same to everyone. */
    private static Path foodfile() {
	Path dir = Config.localdir();
	return((dir == null) ? null : dir.resolve("hearthlight-food.txt"));
    }

    private static void loadfood() {
	foodloaded = true;
	Path f = foodfile();
	if((f == null) || !Files.isRegularFile(f))
	    return;
	try {
	    for(String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
		Food d = Food.of(l);
		if(d != null)
		    foods.put(d.key(), d);
	    }
	} catch(IOException e) {
	}
    }

    private static void savefood() {
	List<String> out = new ArrayList<>();
	synchronized(foods) {
	    for(Food d : foods.values())
		out.add(d.line());
	    fooddirty = false;
	}
	Path f = foodfile();
	if(f == null)
	    return;
	try {
	    Path tmp = f.resolveSibling(f.getFileName() + ".new");
	    Files.write(tmp, out, StandardCharsets.UTF_8);
	    Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
	} catch(IOException e) {
	}
    }

    public static List<Food> foods() {
	synchronized(foods) {
	    if(!foodloaded)
		loadfood();
	    return(new ArrayList<>(foods.values()));
	}
    }

    /* Note a food item's dish, ingredients and FEPs. */
    static void cook(GItem item, Stats s, String name, long wall) {
	if(s.fep.isEmpty())
	    return;
	List<ItemInfo> info;
	try {
	    info = item.info();
	} catch(Loading l) {
	    return;
	}
	double q = quality(info);
	Map<String, Double> ingr = ingredients(info);
	if(Double.isNaN(q) || (q <= 0) || (ingr == null))
	    return;
	Food d = new Food(name, ingr, base(s.fep, q), wall);
	synchronized(foods) {
	    if(!foodloaded)
		loadfood();
	    Food o = foods.get(d.key());
	    if((o == null) || !o.fep.equals(d.fep) || !o.ingredients().equals(d.ingredients()) || (wall - o.when > 86400000L)) {
		foods.put(d.key(), d);
		fooddirty = true;
	    }
	}
    }

    /* The items in inventories (containers, belt, pouches) and the equipment. */
    public static void witems(Widget w, List<WItem> out) {
	for(Widget ch = w.child; ch != null; ch = ch.next) {
	    if((ch instanceof WItem) && ((ch.parent instanceof Inventory) || (ch.parent instanceof Equipory)))
		out.add((WItem)ch);
	    witems(ch, out);
	}
    }
}
