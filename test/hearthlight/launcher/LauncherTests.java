package hearthlight.launcher;

import static haven.HlTests.eq;
import static haven.HlTests.ok;
import java.util.*;

/* Tests of the launcher: its JSON reader, version order and picking the
 * release of a channel from GitHub's list. */
public class LauncherTests {
    static void json() {
	Object o = Json.parse("{\"a\": [1, 2.5, -3e2], \"b\": {\"c\": null, \"d\": true}, \"e\": \"x\\\"y\\n\\u00e9\"}");
	@SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>)o;
	eq("json array", Arrays.asList(1.0, 2.5, -300.0), m.get("a"));
	@SuppressWarnings("unchecked") Map<String, Object> b = (Map<String, Object>)m.get("b");
	ok("json null kept", b.containsKey("c") && (b.get("c") == null));
	eq("json true", Boolean.TRUE, b.get("d"));
	eq("json escapes", "x\"y\né", m.get("e"));
	eq("json empty", Collections.emptyList(), Json.parse(" [ ] "));
	eq("json empty object", Collections.emptyMap(), Json.parse("{}"));
	for(String bad : new String[] {"[1,", "{\"a\" 1}", "[1] x", "", "tru"}) {
	    boolean threw = false;
	    try {
		Json.parse(bad);
	    } catch(RuntimeException e) {
		threw = true;
	    }
	    ok("json rejects " + bad, threw);
	}
    }

    static void versions() {
	String[] order = {"0.1", "0.1.3-rc.4", "0.1.3", "0.2.0-rc.2", "0.2.0-rc.10", "0.2.0", "0.2.1", "0.3.0-rc.1", "0.10.0"};
	for(int i = 0; i < order.length; i++) {
	    for(int j = 0; j < order.length; j++) {
		int c = Integer.signum(Launcher.cmpver(order[i], order[j]));
		eq("cmpver " + order[i] + " vs " + order[j], Integer.signum(Integer.compare(i, j)), c);
	    }
	}
	eq("cmpver 0.1 is 0.1.0", 0, Launcher.cmpver("0.1", "0.1.0"));
    }

    static String asset(String name, String digest) {
	return("{\"name\": \"" + name + "\", \"browser_download_url\": \"https://example.invalid/" + name + "\", \"size\": 123" +
	       ((digest == null) ? "" : (", \"digest\": \"" + digest + "\"")) + "}");
    }

    static String release(String tag, boolean draft, String... assets) {
	return("{\"tag_name\": \"" + tag + "\", \"name\": \"" + tag + "\", \"draft\": " + draft + ", \"body\": \"notes\", \"assets\": [" + String.join(", ", assets) + "]}");
    }

    static void parse() {
	String body = "[" + String.join(", ",
	    release("test-build", false, asset("hearthlight-0.3.0-test.6.jar", null)),
	    release("v0.4.0", true, asset("hearthlight-0.4.0.jar", null)),
	    release("v0.3.0-rc.1", false, asset("hearthlight-launcher.jar", null), asset("hearthlight-0.3.0-rc.1.jar", "sha256:ABCDEF")),
	    release("v0.2.0", false, asset("hearthlight-0.2.0.jar", null), asset("hearthlight-launcher.jar", null)),
	    release("v0.1.3-rc4", false, asset("hearthlight.jar", null)),
	    release("v0.1", false, asset("hearthlight.jar", null))) + "]";
	List<Launcher.Release> rels = Launcher.parse(body);
	List<String> vers = new ArrayList<>();
	for(Launcher.Release r : rels)
	    vers.add(r.version + (r.rc ? " rc" : ""));
	eq("parse: no test builds, no drafts, old names read from tags",
	   Arrays.asList("0.3.0-rc.1 rc", "0.2.0", "0.1.3-rc.4 rc", "0.1"), vers);
	Launcher.Release rc = rels.get(0);
	eq("parse: the client jar, not the launcher", "https://example.invalid/hearthlight-0.3.0-rc.1.jar", rc.url);
	eq("parse: checksum", "abcdef", rc.sha256);
	eq("parse: size", 123L, rc.size);
	eq("parse: no checksum", null, rels.get(1).sha256);

	Launcher l = new Launcher();
	l.releases = rels;
	l.props.setProperty("channel", "stable");
	eq("pick stable", "0.2.0", l.pick().version);
	l.props.setProperty("channel", "rc");
	eq("pick rc", "0.3.0-rc.1", l.pick().version);
	l.releases = null;
	eq("pick offline", null, l.pick());
    }

    public static void run() {
	json();
	versions();
	parse();
    }
}
