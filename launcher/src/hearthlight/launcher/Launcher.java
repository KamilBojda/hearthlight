package hearthlight.launcher;

import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.List;
import java.util.regex.*;
import javax.swing.*;

/* The Hearthlight launcher: picks the newest Hearthlight of a channel
 * (stable, or release candidates too) from the GitHub releases, downloads
 * it when it is not here yet and starts it. Without a connection it starts
 * the version it has. */
public class Launcher {
    static final String REPO = "KamilBojda/hearthlight";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases?per_page=50";
    static final Pattern CLIENTJAR = Pattern.compile("hearthlight-(\\d+\\.\\d+\\.\\d+(?:-rc\\.\\d+)?)\\.jar");
    static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:-rc\\.?(\\d+))?");
    /* Releases up to 0.1.3 named the jar hearthlight.jar; their version is
     * in the tag (v0.1, v0.1.3-rc4). */
    static final Pattern OLDTAG = Pattern.compile("v(\\d+\\.\\d+(?:\\.\\d+)?)(?:-rc\\.?(\\d+))?");

    final Path dir = datadir();
    final Properties props = new Properties();
    final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build();

    JFrame frame;
    JRadioButton stable, rc;
    JLabel title, status;
    JTextArea notes;
    JProgressBar bar;
    JButton play;
    List<Release> releases = null;
    Release chosen = null;
    volatile boolean busy = false;

    /* A client release: its version and the jar to download. */
    static class Release {
	String version, name, notes, url, sha256;
	long size;
	boolean rc;
    }

    /* Where the game keeps its files: the launcher's are beside them. */
    static Path datadir() {
	String own = System.getProperty("hearthlight.launcher.dir");
	if(own != null)
	    return(Paths.get(own));
	String appdata = System.getenv("APPDATA");
	Path base;
	if((appdata != null) && Files.isDirectory(Paths.get(appdata)))
	    base = Paths.get(appdata, "Haven and Hearth");
	else
	    base = Paths.get(System.getProperty("user.home"), ".haven");
	return(base.resolve("hearthlight"));
    }

    /* Versions in order: 0.2.0-rc.2 < 0.2.0-rc.10 < 0.2.0 < 0.2.1. */
    static int cmpver(String a, String b) {
	Matcher ma = VERSION.matcher(a), mb = VERSION.matcher(b);
	if(!ma.matches() || !mb.matches())
	    return(a.compareTo(b));
	for(int i = 1; i <= 3; i++) {
	    int d = Integer.compare((ma.group(i) == null) ? 0 : Integer.parseInt(ma.group(i)), (mb.group(i) == null) ? 0 : Integer.parseInt(mb.group(i)));
	    if(d != 0)
		return(d);
	}
	int ra = (ma.group(4) == null) ? Integer.MAX_VALUE : Integer.parseInt(ma.group(4));
	int rb = (mb.group(4) == null) ? Integer.MAX_VALUE : Integer.parseInt(mb.group(4));
	return(Integer.compare(ra, rb));
    }

    void loadprops() {
	try(InputStream in = Files.newInputStream(dir.resolve("launcher.properties"))) {
	    props.load(in);
	} catch(IOException e) {
	}
    }

    void saveprops() {
	try {
	    Files.createDirectories(dir);
	    try(OutputStream out = Files.newOutputStream(dir.resolve("launcher.properties"))) {
		props.store(out, "Hearthlight launcher");
	    }
	} catch(IOException e) {
	}
    }

    String installed() {
	String v = props.getProperty("version");
	if((v != null) && Files.isRegularFile(jarof(v)))
	    return(v);
	return(null);
    }

    Path jarof(String version) {
	return(dir.resolve("hearthlight-" + version + ".jar"));
    }

    boolean wantrc() {
	return("rc".equals(props.getProperty("channel")));
    }

    List<Release> fetch() throws IOException, InterruptedException {
	HttpRequest req = HttpRequest.newBuilder(URI.create(API))
	    .header("Accept", "application/vnd.github+json")
	    .header("User-Agent", "Hearthlight-launcher")
	    .timeout(Duration.ofSeconds(20)).build();
	HttpResponse<String> rsp = http.send(req, HttpResponse.BodyHandlers.ofString());
	if(rsp.statusCode() != 200)
	    throw(new IOException("GitHub answered " + rsp.statusCode()));
	return(parse(rsp.body()));
    }

    /* The client releases in the API's list of releases. */
    @SuppressWarnings("unchecked")
    static List<Release> parse(String body) {
	List<Release> ret = new ArrayList<>();
	for(Object o : (List<Object>)Json.parse(body)) {
	    Map<String, Object> r = (Map<String, Object>)o;
	    if(Boolean.TRUE.equals(r.get("draft")))
		continue;
	    for(Object ao : (List<Object>)r.get("assets")) {
		Map<String, Object> a = (Map<String, Object>)ao;
		String an = String.valueOf(a.get("name")), ver = null;
		Matcher m = CLIENTJAR.matcher(an);
		if(m.matches()) {
		    ver = m.group(1);
		} else if(an.equals("hearthlight.jar")) {
		    Matcher t = OLDTAG.matcher(String.valueOf(r.get("tag_name")));
		    if(t.matches())
			ver = t.group(1) + ((t.group(2) == null) ? "" : ("-rc." + t.group(2)));
		}
		if(ver == null)
		    continue;
		Release rel = new Release();
		rel.version = ver;
		rel.rc = rel.version.contains("-rc");
		rel.name = String.valueOf(r.get("name"));
		rel.notes = (r.get("body") == null) ? "" : String.valueOf(r.get("body"));
		rel.url = String.valueOf(a.get("browser_download_url"));
		rel.size = (a.get("size") instanceof Double) ? ((Double)a.get("size")).longValue() : -1;
		Object dg = a.get("digest");
		if((dg instanceof String) && ((String)dg).startsWith("sha256:"))
		    rel.sha256 = ((String)dg).substring(7).toLowerCase();
		ret.add(rel);
		break;
	    }
	}
	return(ret);
    }

    /* The newest release of the channel: stable ones, and release
     * candidates too on the RC channel. */
    Release pick() {
	if(releases == null)
	    return(null);
	Release best = null;
	for(Release r : releases) {
	    if(r.rc && !wantrc())
		continue;
	    if((best == null) || (cmpver(r.version, best.version) > 0))
		best = r;
	}
	return(best);
    }

    void ui() {
	frame = new JFrame("Hearthlight");
	frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
	JPanel root = new JPanel(new BorderLayout(8, 8));
	root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

	JPanel top = new JPanel(new BorderLayout());
	title = new JLabel("Hearthlight");
	title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
	top.add(title, BorderLayout.NORTH);
	JPanel ch = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
	ch.add(new JLabel("Channel: "));
	stable = new JRadioButton("Stable");
	rc = new JRadioButton("Release candidates");
	rc.setToolTipText("Also the release candidates: newer, but may still have problems");
	ButtonGroup g = new ButtonGroup();
	g.add(stable);
	g.add(rc);
	(wantrc() ? rc : stable).setSelected(true);
	stable.addActionListener(e -> setchannel(false));
	rc.addActionListener(e -> setchannel(true));
	ch.add(stable);
	ch.add(rc);
	top.add(ch, BorderLayout.SOUTH);
	root.add(top, BorderLayout.NORTH);

	notes = new JTextArea();
	notes.setEditable(false);
	notes.setLineWrap(true);
	notes.setWrapStyleWord(true);
	JScrollPane sp = new JScrollPane(notes);
	sp.setPreferredSize(new Dimension(520, 300));
	root.add(sp, BorderLayout.CENTER);

	JPanel bot = new JPanel(new BorderLayout(8, 4));
	status = new JLabel("Looking for the newest version...");
	bar = new JProgressBar(0, 1000);
	bar.setVisible(false);
	play = new JButton("Play");
	play.setEnabled(false);
	play.addActionListener(e -> play());
	bot.add(status, BorderLayout.NORTH);
	bot.add(bar, BorderLayout.CENTER);
	bot.add(play, BorderLayout.EAST);
	root.add(bot, BorderLayout.SOUTH);

	frame.setContentPane(root);
	frame.pack();
	frame.setLocationRelativeTo(null);
	frame.getRootPane().setDefaultButton(play);
	frame.setVisible(true);
    }

    void setchannel(boolean wrc) {
	props.setProperty("channel", wrc ? "rc" : "stable");
	saveprops();
	refresh();
    }

    /* Show what Play would do. */
    void refresh() {
	chosen = pick();
	String have = installed();
	if(chosen == null) {
	    notes.setText("");
	    if(have != null) {
		status.setText((releases == null) ? ("No connection: Hearthlight " + have + " is here.") : ("Hearthlight " + have + " is here."));
		play.setText("Play " + have);
		play.setEnabled(!busy);
	    } else {
		status.setText((releases == null) ? "No connection, and no Hearthlight here yet." : "No release found.");
		play.setEnabled(false);
	    }
	    return;
	}
	notes.setText(chosen.name + "\n\n" + chosen.notes.replace("\r", ""));
	notes.setCaretPosition(0);
	if(chosen.version.equals(have)) {
	    status.setText("Hearthlight " + have + " is up to date.");
	    play.setText("Play");
	} else if((have != null) && (cmpver(chosen.version, have) < 0)) {
	    /* back from a newer release candidate to the stable channel */
	    status.setText("You have " + have + "; the newest stable release is " + chosen.version + ".");
	    play.setText("Switch to " + chosen.version);
	} else {
	    status.setText((have == null) ? ("Hearthlight " + chosen.version + " will be downloaded.")
			   : ("Hearthlight " + chosen.version + " is out (you have " + have + ")."));
	    play.setText("Update and play");
	}
	play.setEnabled(!busy);
    }

    void play() {
	if(busy)
	    return;
	busy = true;
	play.setEnabled(false);
	stable.setEnabled(false);
	rc.setEnabled(false);
	Release r = chosen;
	new Thread(() -> {
	    try {
		String v = installed();
		if((r != null) && !r.version.equals(v)) {
		    download(r);
		    v = r.version;
		}
		start(jarof(v));
	    } catch(Exception e) {
		SwingUtilities.invokeLater(() -> {
		    busy = false;
		    bar.setVisible(false);
		    stable.setEnabled(true);
		    rc.setEnabled(true);
		    refresh();
		    status.setText("Failed: " + e.getMessage());
		});
	    }
	}, "Hearthlight launcher").start();
    }

    void download(Release r) throws Exception {
	SwingUtilities.invokeLater(() -> {
	    status.setText("Downloading Hearthlight " + r.version + "...");
	    bar.setValue(0);
	    bar.setVisible(true);
	});
	Files.createDirectories(dir);
	Path tmp = dir.resolve("download.part");
	HttpRequest req = HttpRequest.newBuilder(URI.create(r.url)).header("User-Agent", "Hearthlight-launcher").build();
	HttpResponse<InputStream> rsp = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
	if(rsp.statusCode() != 200)
	    throw(new IOException("download answered " + rsp.statusCode()));
	MessageDigest sha = MessageDigest.getInstance("SHA-256");
	long got = 0, len = (r.size > 0) ? r.size : rsp.headers().firstValueAsLong("Content-Length").orElse(-1);
	try(InputStream in = rsp.body(); OutputStream out = Files.newOutputStream(tmp)) {
	    byte[] buf = new byte[65536];
	    int n;
	    while((n = in.read(buf)) >= 0) {
		out.write(buf, 0, n);
		sha.update(buf, 0, n);
		got += n;
		if(len > 0) {
		    int pc = (int)((got * 1000) / len);
		    SwingUtilities.invokeLater(() -> bar.setValue(pc));
		}
	    }
	}
	if((r.size > 0) && (got != r.size))
	    throw(new IOException("the download is incomplete"));
	if(r.sha256 != null) {
	    StringBuilder hex = new StringBuilder();
	    for(byte b : sha.digest())
		hex.append(String.format("%02x", b));
	    if(!hex.toString().equals(r.sha256)) {
		Files.deleteIfExists(tmp);
		throw(new IOException("the download does not match its checksum"));
	    }
	}
	String old = installed();
	Files.move(tmp, jarof(r.version), StandardCopyOption.REPLACE_EXISTING);
	props.setProperty("version", r.version);
	saveprops();
	if((old != null) && !old.equals(r.version))
	    Files.deleteIfExists(jarof(old));
    }

    /* Start the client with the Java the launcher runs on, then leave. */
    void start(Path jar) throws IOException {
	SwingUtilities.invokeLater(() -> status.setText("Starting Hearthlight..."));
	Path bin = Paths.get(System.getProperty("java.home"), "bin");
	Path java = bin.resolve("javaw.exe");
	if(!Files.isRegularFile(java))
	    java = bin.resolve(System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java");
	ProcessBuilder pb = new ProcessBuilder(java.toString(), "-jar", jar.toString());
	pb.directory(dir.toFile());
	pb.redirectErrorStream(true);
	pb.redirectOutput(dir.resolve("client.log").toFile());
	pb.start();
	SwingUtilities.invokeLater(() -> {
	    frame.dispose();
	    System.exit(0);
	});
    }

    public static void main(String[] args) {
	try {
	    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
	} catch(Exception e) {
	}
	Launcher l = new Launcher();
	l.loadprops();
	SwingUtilities.invokeLater(l::ui);
	new Thread(() -> {
	    List<Release> rels = null;
	    try {
		rels = l.fetch();
	    } catch(Exception e) {
	    }
	    List<Release> fr = rels;
	    SwingUtilities.invokeLater(() -> {
		l.releases = fr;
		l.refresh();
	    });
	}, "Release check").start();
    }
}
