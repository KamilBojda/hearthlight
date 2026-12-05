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

    public static void main(String[] args) throws Exception {
	calc();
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
