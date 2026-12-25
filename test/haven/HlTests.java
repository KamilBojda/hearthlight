package haven;

import java.util.*;

/* Tests of Hearthlight's own logic that runs without the game: the
 * palette's calculator and matching, amounts on item icons, the status
 * strip's times and the timers. Run with "ant test". */
public class HlTests {
    private static int run = 0, failed = 0;

    public static void eq(String what, Object want, Object got) {
	run++;
	if(!Objects.equals(want, got)) {
	    failed++;
	    System.out.println("FAIL " + what + ": wanted " + show(want) + ", got " + show(got));
	}
    }

    public static void ok(String what, boolean cond) {
	eq(what, true, cond);
    }

    private static String show(Object o) {
	return((o instanceof String) ? ("\"" + o + "\"") : String.valueOf(o));
    }

    static void calc() {
	eq("calc 1+2*3", "7", HlCalc.eval("1+2*3"));
	eq("calc (1+2)*3", "9", HlCalc.eval("(1+2)*3"));
	eq("calc spaces", "9", HlCalc.eval(" ( 1 + 2 ) * 3 "));
	eq("calc 10/4", "2.5", HlCalc.eval("10/4"));
	eq("calc 1/3", "0.333333", HlCalc.eval("1/3"));
	eq("calc 0.1+0.2", "0.3", HlCalc.eval("0.1+0.2"));
	eq("calc decimal comma", "3", HlCalc.eval("1,5*2"));
	eq("calc x as times", "12", HlCalc.eval("3x4"));
	eq("calc colon as divide", "4", HlCalc.eval("12:3"));
	eq("calc modulo", "1", HlCalc.eval("7%3"));
	eq("calc power", "1024", HlCalc.eval("2^10"));
	eq("calc powers group right", "512", HlCalc.eval("2^3^2"));
	eq("calc -2^2", "-4", HlCalc.eval("-2^2"));
	eq("calc (-2)^2", "4", HlCalc.eval("(-2)^2"));
	eq("calc negative exponent", "0.5", HlCalc.eval("2^-1"));
	eq("calc double minus", "3", HlCalc.eval("--3"));
	eq("calc 2*-3", "-6", HlCalc.eval("2*-3"));
	eq("calc large", "1000000000000", HlCalc.eval("10^12"));
	eq("calc divide by zero", null, HlCalc.eval("1/0"));
	eq("calc open bracket", null, HlCalc.eval("2*(3"));
	eq("calc junk", null, HlCalc.eval("abc"));
	eq("calc trailing junk", null, HlCalc.eval("2+2abc"));
	eq("calc empty", null, HlCalc.eval(""));
	eq("calc two dots", null, HlCalc.eval("1.2.3"));

	eq("time 1h real", "= 3h 17m game time", HlCalc.time(1, "h", true));
	eq("time 3.29h game", "= 1h 0m real time", HlCalc.time(3.29, "h", false));
	eq("time 30s real", "= 1m 39s game time", HlCalc.time(30, "s", true));
	eq("time 2d real", "= 6d 13h game time", HlCalc.time(2, "d", true));
	eq("time 10min game", "= 3m 2s real time", HlCalc.time(10, "min", false));
    }

    static void match() {
	eq("rank start of name", 0, HlMatch.rank("Stone Spade", "stone"));
	eq("rank any case", 0, HlMatch.rank("Stone Spade", "STONE"));
	eq("rank start of a word", 1, HlMatch.rank("Stone Spade", "spade"));
	eq("rank initials", 2, HlMatch.rank("Stone Spade", "ss"));
	eq("rank inside a word", 3, HlMatch.rank("Linen Cloth", "nen"));
	eq("rank letters in order", 5, HlMatch.rank("Stone Spade", "snsp"));
	eq("rank swapped letters", 6, HlMatch.rank("Bucket", "bukcet"));
	eq("rank one letter wrong", 6, HlMatch.rank("Wooden Bucket", "bocket"));
	eq("rank every word must match", 1, HlMatch.rank("Stone Spade", "sp st"));
	eq("rank a word that does not", -1, HlMatch.rank("Stone Spade", "stone axe"));
	eq("rank no match", -1, HlMatch.rank("Bucket", "xyz"));
	eq("rank empty query", 0, HlMatch.rank("Bucket", ""));
	eq("rank short typo not guessed", -1, HlMatch.rank("Bucket", "bx"));
	ok("better match ranks lower", HlMatch.rank("Stone Axe", "stone") < HlMatch.rank("Cut Stone", "stone"));

	eq("initials", "ss", HlMatch.initials("stone spade"));
	eq("initials with hyphens", "jol", HlMatch.initials("jack-o'-lantern"));
	ok("dist1 changed", HlMatch.dist1("abc", "abd"));
	ok("dist1 extra", HlMatch.dist1("abc", "abcd"));
	ok("dist1 missing", HlMatch.dist1("abc", "ab"));
	ok("dist1 missing inside", HlMatch.dist1("abc", "ac"));
	ok("dist1 swapped", HlMatch.dist1("ab", "ba"));
	ok("dist1 same", HlMatch.dist1("abc", "abc"));
	ok("dist1 not two changes", !HlMatch.dist1("abc", "axy"));
	ok("dist1 not two swaps", !HlMatch.dist1("abcd", "badc"));
	ok("dist1 not two longer", !HlMatch.dist1("abc", "abcde"));
    }

    static void amount() {
	eq("amount litres", "10.00", HlAmount.match("10.00 l of Water"));
	eq("amount kilos", "0.40", HlAmount.match("0.40 kg of Ash"));
	eq("amount percent", "25%", HlAmount.match("Filled 25%"));
	eq("amount whole", "3", HlAmount.match("3 seeds"));
	eq("amount none", null, HlAmount.match("Bucket"));
	eq("amount glued to a word", null, HlAmount.match("abc12"));
	eq("amount null", null, HlAmount.match(null));
    }

    static void status() {
	double r = HlOpts.SERVER_RATIO;
	eq("realtime 100 min", "1:40", HlStatus.realtime(100 * r));
	eq("realtime 0", "0:00", HlStatus.realtime(0));
	eq("realtime 65 min", "1:05", HlStatus.realtime(65 * r));
	eq("realtime days", "2d 1:05", HlStatus.realtime(((2 * 24 * 60) + 65) * r));
	eq("realtime part of a minute up", "0:01", HlStatus.realtime(0.5 * r));
	boolean was = HlStatus.dewyalways;
	try {
	    HlStatus.dewyalways = false;
	    eq("dewy before, not asked", null, HlStatus.dewy(4 * 60));
	    eq("dewy at start", "Dewy mantle 0:46 left", HlStatus.dewy((4 * 60) + 45));
	    eq("dewy inside", "Dewy mantle 0:42 left", HlStatus.dewy(5 * 60));
	    eq("dewy at end", "Dewy mantle 0:00 left", HlStatus.dewy((7 * 60) + 15));
	    eq("dewy after, not asked", null, HlStatus.dewy(8 * 60));
	    HlStatus.dewyalways = true;
	    eq("dewy before", "Dewy mantle in 0:14", HlStatus.dewy(4 * 60));
	    eq("dewy after, tomorrow", "Dewy mantle in 6:19", HlStatus.dewy(8 * 60));
	} finally {
	    HlStatus.dewyalways = was;
	}
    }

    static void timers() {
	eq("timer text", "1:01:01", new Timers.Timer("t", 3661).text());
	eq("timer text short", "0:00:59", new Timers.Timer("t", 59).text());
	eq("timer text days", "1:01:00:00", new Timers.Timer("t", 25 * 3600).text());
    }

    static void strangers() {
	double t = MCache.tilesz.x;
	Coord2d o = Coord2d.of(1000, 1000);
	eq("where east", "10 tiles east", HlStrangers.where(o, o.add(10 * t, 0)));
	eq("where north (y grows south)", "10 tiles north", HlStrangers.where(o, o.add(0, -10 * t)));
	eq("where south", "3 tiles south", HlStrangers.where(o, o.add(0, 3 * t)));
	eq("where west", "1 tile west", HlStrangers.where(o, o.add(-t, 0)));
	eq("where north-east", "14 tiles north-east", HlStrangers.where(o, o.add(10 * t, -10 * t)));
	eq("where south-west", "14 tiles south-west", HlStrangers.where(o, o.add(-10 * t, 10 * t)));
	eq("where near east wins", "10 tiles east", HlStrangers.where(o, o.add(10 * t, -2 * t)));
    }

    static Map<String, Double> map(Object... kv) {
	Map<String, Double> m = new LinkedHashMap<>();
	for(int i = 0; i < kv.length; i += 2)
	    m.put((String)kv[i], ((Number)kv[i + 1]).doubleValue());
	return(m);
    }

    static void stats() {
	eq("not a stat query", null, HlStats.Query.parse("linen"));
	eq("not a stat query either", null, HlStats.Query.parse("feast"));
	HlStats.Query q = HlStats.Query.parse("fep:str");
	ok("fep:str is food", q.food);
	eq("fep:str name", "str", q.name);
	eq("fep:str no comparison", null, q.op);
	q = HlStats.Query.parse("FEP:Agi >= 2");
	eq("comparison op", ">=", q.op);
	eq("comparison value", 2.0, q.val);
	q = HlStats.Query.parse("att:con<0");
	ok("att is not food", !q.food);
	eq("att negative compare", "<", q.op);
	ok("less-than sorts up", q.ascending());
	eq("attr: alias", "survival", HlStats.Query.parse("attr:survival").name);
	eq("decimal comma", 1.5, HlStats.Query.parse("fep:str>1,5").val);
	eq("number alone means at least", ">=", HlStats.Query.parse("fep:str 2").op);
	eq("still typing the number", null, HlStats.Query.parse("fep:str>").op);
	eq("empty name", "", HlStats.Query.parse("fep:").name);
	eq("two-word skill", "animal", HlStats.Query.parse("att:animal").name);

	Map<String, Double> fep = map("Strength", 1.5, "Agility", 0.5);
	Map<String, Double> att = map("Strength", 2, "Stealth", -1, "Survival", 3);
	Map<String, Double> none = new LinkedHashMap<>();
	eq("fep:str hits", map("Strength", 1.5), HlStats.Query.parse("fep:str").hits(fep, att));
	eq("fep:str>2 misses", none, HlStats.Query.parse("fep:str>2").hits(fep, att));
	eq("fep: total", map("FEP", 2.0), HlStats.Query.parse("fep:").hits(fep, att));
	eq("att:s matches several", map("Strength", 2.0, "Stealth", -1.0, "Survival", 3.0), HlStats.Query.parse("att:s").hits(fep, att));
	eq("att:st<0 finds penalties", map("Stealth", -1.0), HlStats.Query.parse("att:st<0").hits(fep, att));
	eq("att:sur=3", map("Survival", 3.0), HlStats.Query.parse("att:sur=3").hits(fep, att));
	eq("fep on gear", none, HlStats.Query.parse("fep:str").hits(none, att));
	eq("att on food", none, HlStats.Query.parse("att:str").hits(fep, none));
	eq("key largest", 3.0, HlStats.Query.parse("att:s").key(map("a", 1, "b", 3)));
	eq("key ascending smallest", -1.0, HlStats.Query.parse("att:s<5").key(map("a", -1, "b", 3)));

	eq("basename +2", "Strength", HlStats.basename("Strength +2"));
	eq("basename plain", "Psyche", HlStats.basename("Psyche"));
	eq("text one", "Strength +1.5", HlStats.text(map("Strength", 1.5)));
	eq("text several shortened", "Str +2, Ste -1", HlStats.text(map("Strength", 2, "Stealth", -1)));
	eq("num whole", "+3", HlStats.num(3.0));
	eq("num trims", "+0.5", HlStats.num(0.5));
	eq("num negative", "-1.25", HlStats.num(-1.25));

	Map<String, Double> m = map("Strength", 1.25, "Agility", 2);
	eq("enc dec round trip", m, HlStats.dec(HlStats.enc(m)));
	eq("dec empty", none, HlStats.dec(""));
	HlStats.Seen s = HlStats.Seen.of("Roast Chicken\tCupboard\t1000\tStrength=1.5\t");
	eq("seen name", "Roast Chicken", s.name);
	eq("seen fep", map("Strength", 1.5), s.fep);
	eq("seen line round trip", "Roast Chicken\tCupboard\t1000\tStrength=1.5\t", s.line());
	eq("seen when", "Cupboard, 3 h ago", s.when(1000 + (3 * 3600000L) + 5000));
	eq("seen when days", "Cupboard, 2 days ago", s.when(1000 + (50 * 3600000L)));
	eq("seen bad line", null, HlStats.Seen.of("garbage"));

	eq("q10 stays", map("Strength", 2.0), HlStats.base(map("Strength", 2), 10));
	eq("q40 halves", map("Strength", 1.0, "Agility", 0.25), HlStats.base(map("Strength", 2, "Agility", 0.5), 40));
	eq("q20 rounds", map("Strength", 0.71), HlStats.base(map("Strength", 1), 20));
	HlStats.Food d = new HlStats.Food("Sausage", map("Pork", 0.5, "Beef", 0.5), map("Strength", 1.5), 1000);
	eq("food ingredients", "Pork 50%, Beef 50%", d.ingredients());
	eq("food round trip", d.line(), HlStats.Food.of(d.line()).line());
	eq("food mix key ignores order", d.key(), new HlStats.Food("Sausage", map("Beef", 0.7, "Pork", 0.3), map(), 0).key());
	ok("food other mix", !d.key().equals(new HlStats.Food("Sausage", map("Pork", 1), map(), 0).key()));
	Map<String, Double> nan = new LinkedHashMap<>();
	nan.put("Salt", Double.NaN);
	eq("food share not shown", "Salt", new HlStats.Food("Bread", nan, map(), 0).ingredients());
	eq("food no-share round trip", "Salt", HlStats.Food.of(new HlStats.Food("Bread", nan, map(), 0).line()).ingredients());
	eq("food bad line", null, HlStats.Food.of("x\ty"));
	eq("ago days", "2 days ago", HlStats.ago(50 * 3600000L));
    }

    static void doors() {
	for(String n : new String[] {"gfx/terobjs/arch/logcabin", "gfx/terobjs/arch/logcabin-door", "gfx/terobjs/arch/upstairs",
				     "gfx/terobjs/arch/downstairs", "gfx/terobjs/arch/cellardoor", "gfx/terobjs/arch/cellarstairs",
				     "gfx/terobjs/minehole", "gfx/terobjs/ladder", "gfx/terobjs/arch/greathall"})
	    eq("doorway " + n, true, HlDoor.doorway(n));
	for(String n : new String[] {"gfx/terobjs/arch/palisadebiggate", "gfx/terobjs/arch/palisadeseg", "gfx/terobjs/arch/windmill",
				     "gfx/terobjs/minesupport", "gfx/terobjs/cupboard", null})
	    eq("not a doorway " + n, false, HlDoor.doorway(n));
    }

    static void kin() {
	Gob stranger = new Gob(null, Coord2d.z), kin = new Gob(null, Coord2d.z), vil = new Gob(null, Coord2d.z);
	kin.setattr(new haven.res.ui.obj.buddy.Buddy(kin, 7));
	vil.setattr(new haven.res.ui.obj.buddy_v.Vilmate(vil));
	eq("stranger is not kin", false, HlUtil.kin(stranger));
	eq("stranger is not a villager", false, HlUtil.villager(stranger));
	eq("kin", true, HlUtil.kin(kin));
	eq("kin is not a villager", false, HlUtil.villager(kin));
	eq("villager", true, HlUtil.villager(vil));
	eq("villager is not kin", false, HlUtil.kin(vil));
	eq("no kin list: no name", null, HlUtil.kinname(kin));
	eq("no kin list: not an enemy", false, HlUtil.enemy(kin));
    }

    /* Long lists of settings are kept in parts; in a store of their own
     * here, never the real settings. */
    static void longprefs() throws Exception {
	java.lang.reflect.Field f = Utils.class.getDeclaredField("prefs");
	f.setAccessible(true);
	Object real = f.get(null);
	java.util.Map<String, String> store = new java.util.HashMap<>();
	f.set(null, new MapPrefs("haven", store));
	try {
	    java.util.List<String> big = new java.util.ArrayList<>();
	    for(int i = 0; i < 400; i++)
		big.add("prefix" + i + "\ta:paginae/craft/somethinglong" + i);
	    Utils.setprefsl("t-list", big);
	    eq("long list kept whole", big, Utils.getprefsl("t-list", null));
	    eq("long list in parts", true, Utils.getprefi("t-list#n", 1) > 1);
	    for(String k : store.keySet())
		eq("part " + k + " fits", true, store.get(k).length() <= java.util.prefs.Preferences.MAX_VALUE_LENGTH);
	    java.util.List<String> small = java.util.Arrays.asList("a", "b");
	    Utils.setprefsl("t-list", small);
	    eq("short list after a long one", small, Utils.getprefsl("t-list", null));
	    eq("old parts gone", false, store.containsKey("t-list#1") || store.containsKey("t-list#n"));
	    Utils.setprefsl("t-empty", java.util.Collections.emptyList());
	    eq("empty list", java.util.Collections.emptyList(), Utils.getprefsl("t-empty", null));
	    Utils.setprefb("t-huge", new byte[10000]);
	    eq("too long a value is not stored, and does not throw", null, Utils.getprefb("t-huge", null));
	} finally {
	    f.set(null, real);
	}
    }

    static void studylock() {
	for(String m : new String[] {"take", "transfer", "drop", "itemact"})
	    eq("locked study keeps " + m, true, GItem.removes(m));
	for(String m : new String[] {"iact", "contents", "ttupdate"})
	    eq("locked study allows " + m, false, GItem.removes(m));
    }

    /* A floating hotbar keeps its place from the nearest side (#64). */
    static int fbmove(int pos, int len, int from, int to) {
	int side = HlFloatBar.side(pos, len, from);
	return(HlFloatBar.pos(side, HlFloatBar.off(side, pos, len, from), len, to));
    }

    static void fbars() {
	eq("left side", HlFloatBar.START, HlFloatBar.side(20, 300, 1600));
	eq("middle", HlFloatBar.MIDDLE, HlFloatBar.side(650, 300, 1600));
	eq("right side", HlFloatBar.END, HlFloatBar.side(1280, 300, 1600));
	eq("left stays at its offset", 20, fbmove(20, 300, 1600, 1200));
	eq("right keeps its gap to the edge", 1200 - 300 - 20, fbmove(1600 - 300 - 20, 300, 1600, 1200));
	eq("middle stays centred", (1200 / 2) - 150 + 10, fbmove((1600 / 2) - 150 + 10, 300, 1600, 1200));
	eq("near the bottom keeps its gap", 900 - 40 - 120, fbmove(1000 - 40 - 120, 40, 1000, 900));
	eq("back at the same size, the same place", 1280, fbmove(1280, 300, 1600, 1600));
    }

    static void ctrlpick() {
	eq("one option, just after Ctrl+right-click", true, FlowerMenu.autopick(1, 10.0, 11.0));
	eq("two options are shown", false, FlowerMenu.autopick(2, 10.0, 11.0));
	eq("too late: shown", false, FlowerMenu.autopick(1, 12.0, 11.0));
	eq("not after a plain right-click", false, FlowerMenu.autopick(1, 10.0, 0));
	eq("Ctrl alone picks", true, FlowerMenu.pickmods(UI.MOD_CTRL));
	eq("Shift+Ctrl is the game's stack control", false, FlowerMenu.pickmods(UI.MOD_CTRL | UI.MOD_SHIFT));
	eq("Alt+Ctrl is left alone", false, FlowerMenu.pickmods(UI.MOD_CTRL | UI.MOD_META));
	eq("plain right-click", false, FlowerMenu.pickmods(0));
    }

    static void names() {
	eq("crop", "Carrot crop", HlNames.objname("gfx/terobjs/plants/carrot"));
	eq("log", "Oak log", HlNames.objname("gfx/terobjs/trees/oaklog"));
	eq("stump", "Birch stump", HlNames.objname("gfx/terobjs/trees/birchstump"));
	eq("tree", "Pine tree", HlNames.objname("gfx/terobjs/trees/pine"));
	eq("bare log name", "Log tree", HlNames.objname("gfx/terobjs/trees/log"));
	eq("bush", "Arrowwood bush", HlNames.objname("gfx/terobjs/bushes/arrowwood"));
	eq("other", "Wild onion", HlNames.objname("gfx/terobjs/wild_onion"));
	eq("none", null, HlNames.objname(null));
	eq("trailing slash", null, HlNames.objname("gfx/terobjs/"));
    }

    static void sweeper() {
	eq("dust 30 is 1", (byte)1, HlSweeper.count(30));
	eq("dust 255 is 8", (byte)8, HlSweeper.count(255));
	eq("dust 10 is 0", (byte)0, HlSweeper.count(10));
	byte v = HlSweeper.set((byte)0, (byte)3, HlSweeper.NO_FLAGS);
	eq("number only", (byte)0x03, v);
	v = HlSweeper.set(v, HlSweeper.NO_COUNT, HlSweeper.DANGER);
	eq("flag keeps number", (byte)0x23, v);
	v = HlSweeper.set(v, (byte)5, HlSweeper.NO_FLAGS);
	eq("number keeps flag", (byte)0x25, v);
	v = HlSweeper.set(v, HlSweeper.NO_COUNT, HlSweeper.CLEAR);
	eq("clear flag keeps number", (byte)0x05, v);
	eq("text number", "5", HlSweeper.text((byte)0x05));
	eq("text flag and number", "\u00d7 3", HlSweeper.text((byte)0x23));
	eq("text safe", "\u00b7", HlSweeper.text(HlSweeper.SAFE));
	eq("text empty", null, HlSweeper.text((byte)0));
	byte[] old = {(byte)0xff, (byte)0xfe, 4};
	HlSweeper.unold(old);
	eq("old safe", HlSweeper.SAFE, old[0]);
	eq("old danger", HlSweeper.DANGER, old[1]);
	eq("old number", (byte)4, old[2]);
    }

    static void menu() throws Exception {
	eq("slug", "refill-all-drinks", HlMenu.slug("Refill all drinks"));
	eq("slug dots", "minesweeper-export-marks", HlMenu.slug("Minesweeper: export marks..."));
	eq("slug amp", "kith-kin", HlMenu.slug("Kith & Kin"));
	ok("ours root", HlMenu.ours("paginae/hl"));
	ok("ours child", HlMenu.ours("paginae/hl/hide-trees"));
	ok("not ours", !HlMenu.ours("paginae/hlx"));
	ok("not ours game", !HlMenu.ours("paginae/act/add"));
	/* the made resources load through the game's own resource code */
	Map<String, byte[]> res = new HashMap<>();
	res.put("paginae/hl", HlMenu.resource("Hearthlight", null, "tools", "Root folder.", true));
	res.put("paginae/hl/hide-trees", HlMenu.resource("Hide trees", "paginae/hl", "tree", null, false));
	Resource.Pool pool = new Resource.Pool(name -> {
		byte[] d = res.get(name);
		if(d == null)
		    throw(new java.io.FileNotFoundException(name));
		return(new java.io.ByteArrayInputStream(d));
	    });
	Resource r = pool.loadwait("paginae/hl/hide-trees", 1);
	Resource.AButton act = r.layer(Resource.action);
	eq("action name", "Hide trees", act.name);
	eq("action parent", "paginae/hl", act.parent.name);
	eq("action no server act", 0, act.ad.length);
	eq("no hotkey", (char)0, act.hk);
	Resource.Image img = r.layer(Resource.imgc);
	ok("icon image", (img != null) && (img.img.getWidth() == 32));
	Resource root = pool.loadwait("paginae/hl", 1);
	eq("root has no parent", null, root.layer(Resource.action).parent);
	eq("root description", "Root folder.", root.layer(Resource.pagina).text);
    }

    public static void main(String[] args) throws Exception {
	calc();
	strangers();
	stats();
	names();
	ctrlpick();
	fbars();
	studylock();
	longprefs();
	kin();
	doors();
	sweeper();
	menu();
	match();
	amount();
	status();
	timers();
	/* The launcher's own tests, in its package. */
	Class.forName("hearthlight.launcher.LauncherTests").getMethod("run").invoke(null);
	System.out.println(run + " checks, " + failed + " failed.");
	System.exit((failed == 0) ? 0 : 1);
    }
}
