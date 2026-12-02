package haven;

import java.util.*;

/* A list of recipes the player plans to craft, in given quantities, with
 * the total of the ingredients needed. Kept in the client preferences. */
public class RecipeBook {
    private static final String pref = "recipe-book";

    public static class Ing {
	public final String res, name;
	public final int num;

	public Ing(String res, String name, int num) {
	    this.res = res;
	    this.name = name;
	    this.num = num;
	}
    }

    public static class Recipe {
	public final String name;
	public int qty, crafted;
	public List<Ing> ings;
	/* The resource of the menu entry that opens the recipe in the crafting panel. */
	public String pag;

	Recipe(String name, int qty, int crafted, String pag, List<Ing> ings) {
	    this.pag = pag;
	    this.name = name;
	    this.qty = qty;
	    this.crafted = crafted;
	    this.ings = ings;
	}

	public int remaining() {
	    return(Math.max(0, qty - crafted));
	}
    }

    private static final List<Recipe> list = new ArrayList<>();
    /* Bumped on every change. */
    public static volatile int rev = 0;

    static {
	for(String s : Utils.getprefsl(pref, new String[0])) {
	    try {
		String[] p = s.split("\t", -1);
		/* Newer entries start with "v2" and carry the menu entry. */
		boolean v2 = p[0].equals("v2");
		int o = v2 ? 1 : 0;
		List<Ing> ings = new ArrayList<>();
		for(int i = o + (v2 ? 4 : 3); i + 2 < p.length; i += 3)
		    ings.add(new Ing(p[i], p[i + 1], Integer.parseInt(p[i + 2])));
		list.add(new Recipe(p[o], Integer.parseInt(p[o + 1]), Integer.parseInt(p[o + 2]), v2 ? p[o + 3] : "", ings));
	    } catch(RuntimeException e) {
	    }
	}
    }

    private static void save() {
	List<String> out = new ArrayList<>();
	for(Recipe r : list) {
	    StringBuilder b = new StringBuilder();
	    b.append("v2\t").append(r.name).append('\t').append(r.qty).append('\t').append(r.crafted).append('\t').append(r.pag);
	    for(Ing i : r.ings)
		b.append('\t').append(i.res).append('\t').append(i.name).append('\t').append(i.num);
	    out.add(b.toString());
	}
	Utils.setprefsl(pref, out);
	rev++;
    }

    public static List<Recipe> all() {
	synchronized(list) {
	    return(new ArrayList<>(list));
	}
    }

    /* Add one more of a recipe (or update its ingredients). Returns its new quantity. */
    public static volatile String lastpag = "";

    public static int add(String name, String pag, List<Ing> ings) {
	synchronized(list) {
	    for(Recipe r : list) {
		if(r.name.equals(name)) {
		    r.ings = ings;
		    if((pag != null) && !pag.isEmpty())
			r.pag = pag;
		    r.qty++;
		    save();
		    return(r.qty);
		}
	    }
	    list.add(new Recipe(name, 1, 0, (pag == null) ? "" : pag, ings));
	    save();
	    return(1);
	}
    }

    public static void setqty(Recipe r, int qty) {
	synchronized(list) {
	    r.qty = Math.max(1, qty);
	    save();
	}
    }

    public static void setcrafted(Recipe r, int n) {
	synchronized(list) {
	    r.crafted = Math.max(0, n);
	    save();
	}
    }

    public static void remove(Recipe r) {
	synchronized(list) {
	    list.remove(r);
	    save();
	}
    }

    public static void clear() {
	synchronized(list) {
	    list.clear();
	    save();
	}
    }

    public static void resetprogress() {
	synchronized(list) {
	    for(Recipe r : list)
		r.crafted = 0;
	    save();
	}
    }

    private static final String histpref = "recipe-history";
    private static final List<String> hist = new ArrayList<>(Utils.getprefsl(histpref, new String[0]));

    /* The recipes opened most recently, newest first (menu entry resources). */
    public static List<String> history() {
	synchronized(hist) {
	    return(new ArrayList<>(hist));
	}
    }

    public static void opened(String pag) {
	if((pag == null) || pag.isEmpty())
	    return;
	synchronized(hist) {
	    hist.remove(pag);
	    hist.add(0, pag);
	    while(hist.size() > 40)
		hist.remove(hist.size() - 1);
	    Utils.setprefsl(histpref, hist);
	}
    }

    private static String active = null;
    private static double activeat = 0;

    /* The player started crafting a recipe. */
    public static void starting(String name) {
	if(!HlOpts.expbook)
	    return;
	active = name;
	activeat = Utils.rtime();
    }

    /* A progress bar ran to its end; if a craft was just started (or the last one
     * finished moments ago), it counts for that recipe. */
    public static void progressdone(GameUI gui) {
	double now = Utils.rtime();
	Makewindow mk = gui.makewindow();
	if((active != null) && (now - activeat < 20) && (mk != null) && active.equals(mk.rcpnm)) {
	    activeat = now;
	    finished(active);
	}
    }

    /* A craft of the recipe with this name has finished. */
    public static void finished(String name) {
	synchronized(list) {
	    for(Recipe r : list) {
		if(r.name.equals(name)) {
		    r.crafted++;
		    save();
		    return;
		}
	    }
	}
    }

    /* The ingredients still needed for the crafts that remain, summed (resource -> need). */
    public static Map<String, Integer> needs(Map<String, String> names) {
	Map<String, Integer> ret = new LinkedHashMap<>();
	for(Recipe r : all()) {
	    int n = r.remaining();
	    if(n <= 0)
		continue;
	    for(Ing i : r.ings) {
		ret.merge(i.res, i.num * n, Integer::sum);
		names.putIfAbsent(i.res, i.name);
	    }
	}
	return(ret);
    }

    private static final String aliaspref = "recipe-groups";
    /* Ingredient groups: for an ingredient (by resource), the kinds of items that count for it. */
    public static class Group {
	public final String res;
	public String name;
	public final Map<String, String> members = new TreeMap<>();	/* item resource -> item name */

	Group(String res, String name) {
	    this.res = res;
	    this.name = name;
	}
    }

    private static final Map<String, Group> groups = new LinkedHashMap<>();

    static {
	for(String l : Utils.getprefsl(aliaspref, new String[0])) {
	    String[] p = l.split("\t");
	    if((p.length >= 2) && p[0].equals("g2")) {
		Group g = new Group(p[1], p[2]);
		for(int i = 3; i + 1 < p.length; i += 2)
		    g.members.put(p[i], p[i + 1]);
		groups.put(g.res, g);
	    }
	}
    }

    private static void savegroups() {
	List<String> out = new ArrayList<>();
	for(Group g : groups.values()) {
	    if(g.members.isEmpty())
		continue;
	    StringBuilder b = new StringBuilder("g2\t" + g.res + "\t" + g.name);
	    for(Map.Entry<String, String> e : g.members.entrySet())
		b.append('\t').append(e.getKey()).append('\t').append(e.getValue());
	    out.add(b.toString());
	}
	Utils.setprefsl(aliaspref, out);
	rev++;
    }

    /* Item kinds that count for an ingredient. */
    public static Set<String> aliases(String ing) {
	synchronized(groups) {
	    Group g = groups.get(ing);
	    return((g == null) ? new HashSet<>() : new HashSet<>(g.members.keySet()));
	}
    }

    public static List<Group> groups() {
	synchronized(groups) {
	    List<Group> ret = new ArrayList<>();
	    for(Group g : groups.values()) {
		if(!g.members.isEmpty())
		    ret.add(g);
	    }
	    return(ret);
	}
    }

    public static void addalias(String ing, String ingname, String item, String itemname) {
	synchronized(groups) {
	    Group g = groups.computeIfAbsent(ing, k -> new Group(ing, ingname));
	    g.members.put(item, itemname);
	    savegroups();
	}
    }

    public static void removealias(String ing, String item) {
	synchronized(groups) {
	    Group g = groups.get(ing);
	    if(g != null) {
		g.members.remove(item);
		savegroups();
	    }
	}
    }

    public static void togglealias(String ing, String ingname, String item, String itemname) {
	synchronized(groups) {
	    Group g = groups.get(ing);
	    if((g != null) && g.members.containsKey(item))
		removealias(ing, item);
	    else
		addalias(ing, ingname, item, itemname);
	}
    }

    private static Set<String> words(String name) {
	Set<String> ret = new HashSet<>();
	for(String w : name.toLowerCase().split("[^a-z]+")) {
	    if(w.length() >= 4)
		ret.add(w);
	}
	return(ret);
    }

    private static long lastlearn = 0;

    /* If the server counts something for an ingredient that nothing carried matches by
     * resource, name or group, the carried kinds with a word in common with its name
     * (e.g. "Spruce Cone" for a "Conifer Cone") are added to the ingredient's group. */
    public static void learn(GameUI gui, String ing, String ingname) {
	if(!HlOpts.expbook)
	    return;
	long now = System.currentTimeMillis();
	if(now - lastlearn < 1500)
	    return;
	lastlearn = now;
	Carried car = carried(gui);
	if(car.have(ing, ingname) > 0)
	    return;
	Set<String> w = words(ingname);
	for(Map.Entry<String, String> e : car.display.entrySet()) {
	    Set<String> iw = words(e.getValue());
	    iw.retainAll(w);
	    if(!iw.isEmpty()) {
		addalias(ing, ingname, e.getKey(), e.getValue());
		if(System.getProperty("haven.dbgbook") != null)
		    System.err.println("book: learned " + e.getValue() + " counts for " + ingname);
	    }
	}
    }

    /* What the player carries: counts by resource and by item name. */
    public static class Carried {
	public final Map<String, Integer> res = new HashMap<>();
	public final Map<String, Integer> name = new HashMap<>();
	public final Map<String, String> display = new HashMap<>();

	void add(GItem g) {
	    try {
		res.merge(g.resource().name, 1, Integer::sum);
		String n = Junk.nameof(g);
		if(n != null) {
		    name.merge(n.toLowerCase(), 1, Integer::sum);
		    display.putIfAbsent(g.resource().name, n);
		}
	    } catch(Loading l) {
	    }
	}

	/* How many match an ingredient: by resource first, then by name. */
	public int have(String rname, String iname) {
	    int extra = 0;
	    for(String a : aliases(rname)) {
		if(!a.equals(rname))
		    extra += res.getOrDefault(a, 0);
	    }
	    return(extra + exact(rname, iname));
	}

	private int exact(String rname, String iname) {
	    Integer n = res.get(rname);
	    if((n != null) && (n > 0))
		return(n);
	    String key = (iname == null) ? "" : iname.toLowerCase();
	    n = name.get(key);
	    if(n != null)
		return(n);
	    int tot = 0;
	    if(!key.isEmpty()) {
		for(Map.Entry<String, Integer> e : name.entrySet()) {
		    if(e.getKey().contains(key) || key.contains(e.getKey()))
			tot += e.getValue();
		}
	    }
	    return(tot);
	}
    }

    /* The items the player carries: inventory, hands and equipment. */
    public static Carried carried(GameUI gui) {
	Carried ret = new Carried();
	if(gui.maininv != null) {
	    for(GItem g : Junk.singles(gui.maininv))
		ret.add(g);
	}
	if(gui.vhand != null)
	    ret.add(gui.vhand.item);
	if(gui.equipory != null) {
	    for(GItem g : gui.equipory.slotitems) {
		if(g != null)
		    ret.add(g);
	    }
	}
	return(ret);
    }
}
