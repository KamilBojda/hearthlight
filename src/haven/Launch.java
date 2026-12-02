package haven;

import java.io.File;
import java.util.*;

/* The entry point of the single jar. This class must keep to Java 8, since
 * that is what it may be started on.
 *
 * - A jar is often double-clicked with an old Java (on Windows the .jar
 *   files stay tied to an old Java 8 even after a newer one is installed).
 *   The client needs a newer one, so on an old Java this looks for a newer
 *   installed Java and starts the jar again with it, or else tells the
 *   player what to install.
 * - A double-clicked jar gets no Java options, so set here what the
 *   official launcher gives the client, before anything draws a window:
 *   no Java2D display scaling (with it the OpenGL view stays black on
 *   Windows at 125% or 150% scaling), and no Direct3D or DirectDraw use by
 *   Java2D on Windows. Options given on the command line are left alone. */
public class Launch {
    private static final int NEED = 17, WANT = 21;

    private static void def(String key, String val) {
	if(System.getProperty(key) == null)
	    System.setProperty(key, val);
    }

    /* The major version of a Java version text: "1.8" is 8, "21.0.5" is 21. */
    private static int major(String v) {
	if(v == null)
	    return(0);
	if(v.startsWith("1."))
	    v = v.substring(2);
	StringBuilder b = new StringBuilder();
	for(char c : v.toCharArray()) {
	    if(!Character.isDigit(c))
		break;
	    b.append(c);
	}
	try {
	    return(Integer.parseInt(b.toString()));
	} catch(NumberFormatException e) {
	    return(0);
	}
    }

    /* The version from the name of a Java folder, e.g. "jdk-21.0.5.11-hotspot",
     * "jre1.8.0_391", "zulu21.38.21-ca-jdk21.0.5-win_x64". */
    private static int dirversion(String name) {
	String n = name.toLowerCase();
	for(String p : new String[] {"jdk-", "jre-", "jdk", "jre", "zulu-", "zulu", "openjdk-", "corretto-", "temurin-"}) {
	    int i = n.indexOf(p);
	    if(i >= 0) {
		int v = major(n.substring(i + p.length()));
		if(v > 0)
		    return(v);
	    }
	}
	return(major(n));
    }

    private static boolean windows() {
	return(System.getProperty("os.name", "").toLowerCase().startsWith("windows"));
    }

    /* The newest installed Java that is new enough, as the program to start. */
    private static File findjava() {
	List<File> homes = new ArrayList<>();
	String jh = System.getenv("JAVA_HOME");
	if(jh != null)
	    homes.add(new File(jh));
	if(windows()) {
	    for(String env : new String[] {"ProgramFiles", "ProgramW6432", "ProgramFiles(x86)"}) {
		String pf = System.getenv(env);
		if(pf == null)
		    continue;
		for(String vendor : new String[] {"Eclipse Adoptium", "Java", "Microsoft", "Zulu", "Amazon Corretto", "BellSoft", "OpenJDK", "AdoptOpenJDK", "Semeru"}) {
		    File[] l = new File(pf, vendor).listFiles();
		    if(l != null)
			homes.addAll(Arrays.asList(l));
		}
	    }
	} else {
	    File[] l = new File("/Library/Java/JavaVirtualMachines").listFiles();
	    if(l != null) {
		for(File f : l)
		    homes.add(new File(f, "Contents/Home"));
	    }
	}
	File best = null;
	int bv = 0;
	for(File h : homes) {
	    File exe = new File(h, windows() ? "bin\\javaw.exe" : "bin/java");
	    if(!exe.isFile())
		continue;
	    String nm = h.getName().equals("Home") ? h.getParentFile().getParentFile().getName() : h.getName();
	    int v = dirversion(nm);
	    if((v >= NEED) && (v > bv)) {
		best = exe;
		bv = v;
	    }
	}
	return(best);
    }

    private static File thisjar() {
	try {
	    return(new File(Launch.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
	} catch(Exception e) {
	    return(null);
	}
    }

    private static void tooold() {
	String have = System.getProperty("java.version") + " (" + System.getProperty("java.home") + ")";
	String msg = "Hearthlight needs Java " + WANT + " or newer, but it was started with Java " + have + ".\n\n" +
	    "Install Java " + WANT + ", for example Temurin " + WANT + " from https://adoptium.net\n" +
	    "(on Windows, tick \"Associate .jar\" in the installer), then start Hearthlight again.";
	System.err.println(msg);
	try {
	    javax.swing.JOptionPane.showMessageDialog(null, msg, "Hearthlight", javax.swing.JOptionPane.ERROR_MESSAGE);
	} catch(Throwable t) {
	}
	System.exit(1);
    }

    public static void main(String[] args) {
	if(major(System.getProperty("java.specification.version")) < NEED) {
	    File java = findjava(), jar = thisjar();
	    if((java != null) && (jar != null) && jar.isFile()) {
		try {
		    List<String> cmd = new ArrayList<>();
		    cmd.add(java.getPath());
		    cmd.add("-jar");
		    cmd.add(jar.getPath());
		    cmd.addAll(Arrays.asList(args));
		    new ProcessBuilder(cmd).inheritIO().start();
		    System.exit(0);
		} catch(Exception e) {
		}
	    }
	    tooold();
	    return;
	}
	def("sun.java2d.uiScale.enabled", "false");
	def("java.net.preferIPv6Addresses", "system");
	if(windows()) {
	    def("sun.java2d.d3d", "false");
	    def("sun.java2d.noddraw", "true");
	}
	Client.main(args);
    }
}
