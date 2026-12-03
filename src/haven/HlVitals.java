package haven;

import java.awt.Color;
import java.util.*;

/* The vitals card: health, stamina and energy as slim labelled bars, and
 * a bar for every other meter the server shows (on horseback: pony power
 * and wellfedness). The server's meter widgets stay hidden; this card
 * reads their values. */
public class HlVitals extends Widget {
    private static final String[] kinds = {"/hp", "/stam", "/nrj"};
    private static final String[] labels = {"HP", "STA", "NRG"};
    private static final int[] scales = {100, 100, 10000};
    private final GameUI gui;
    private final Map<String, Tex> ltex = new HashMap<>();
    private final Map<String, String> nstr = new HashMap<>();
    private final Map<String, Tex> ntex = new HashMap<>();
    private final int barh = UI.scale(10), lw = UI.scale(32), pad = HlTheme.pad, rowh = UI.scale(18);
    /* The bars have a fixed length; the numbers go to their right, and the
     * card is as wide as the longest of them needs. */
    private final int barw = UI.scale(150), ngap = UI.scale(8), minnw = UI.scale(90);

    private static class Row {
	final String key, label;
	final IMeter m;
	final int scale;
	final boolean hp;

	Row(String key, String label, IMeter m, int scale, boolean hp) {
	    this.key = key; this.label = label; this.m = m; this.scale = scale; this.hp = hp;
	}
    }

    public HlVitals(GameUI gui) {
	super(Coord.z);
	this.gui = gui;
	fit(3, 0);
    }

    private void fit(int n, int nw) {
	int h = (pad * 2) + (rowh * n) - (rowh - barh);
	int w = pad + lw + barw + ngap + Math.max(minnw, nw) + pad;
	if((sz.y != h) || (sz.x != w))
	    resize(Coord.of(w, h));
    }

    private static String resname(IMeter m) {
	try {
	    return(m.bg.get().name);
	} catch(Loading l) {
	    return(null);
	}
    }

    /* A short label for another meter, from the name in its tooltip. */
    private String shortlabel(IMeter m) {
	String nm = null;
	if(m.tooltip instanceof Widget.KeyboundTip) {
	    String t = ((Widget.KeyboundTip)m.tooltip).base;
	    int c = t.indexOf(':');
	    nm = (c > 0) ? t.substring(0, c) : t;
	}
	if(nm == null) {
	    String rn = resname(m);
	    nm = (rn == null) ? "?" : rn.substring(rn.lastIndexOf('/') + 1);
	}
	String l = nm.toLowerCase();
	if(l.contains("power"))
	    return("PWR");
	if(l.contains("fed"))
	    return("FED");
	String[] w = nm.trim().split("\\s+");
	if(w.length > 1) {
	    StringBuilder b = new StringBuilder();
	    for(String x : w) {
		if(!x.isEmpty())
		    b.append(Character.toUpperCase(x.charAt(0)));
	    }
	    return(b.toString());
	}
	return(nm.substring(0, Math.min(3, nm.length())).toUpperCase());
    }

    /* The three bars of the character, then the other meters in the order
     * the server added them. */
    private List<Row> rows() {
	List<Row> ret = new ArrayList<>();
	IMeter[] base = new IMeter[3];
	List<IMeter> other = new ArrayList<>();
	for(Widget w : gui.meterlist()) {
	    if(!(w instanceof IMeter))
		continue;
	    IMeter m = (IMeter)w;
	    String rn = resname(m);
	    if(rn == null)
		continue;
	    int k = -1;
	    for(int i = 0; i < kinds.length; i++) {
		if(rn.endsWith(kinds[i]))
		    k = i;
	    }
	    if(k >= 0)
		base[k] = m;
	    else
		other.add(m);
	}
	for(int i = 0; i < 3; i++)
	    ret.add(new Row(labels[i], labels[i], base[i], scales[i], i == 0));
	for(IMeter m : other)
	    ret.add(new Row(resname(m), shortlabel(m), m, 100, false));
	return(ret);
    }

    private int rowy(int i) {
	return(pad + (i * rowh));
    }

    public void draw(GOut g) {
	List<Row> rows = rows();
	int nw = 0;
	for(Row r : rows) {
	    Tex t = ntex.get(r.key);
	    if((t != null) && (r.m != null))
		nw = Math.max(nw, t.sz().x);
	}
	Speedget sg = speed();
	if(sg != null)
	    nw = Math.max(nw, HlTheme.body.strsize(speedname(sg)).x);
	fit(rows.size() + ((sg != null) ? 1 : 0), nw);
	HlDraw.card(g, Coord.z, sz);
	int bx = pad + lw, bw = barw, nx = bx + bw + ngap;
	for(int i = 0; i < rows.size(); i++) {
	    Row r = rows.get(i);
	    int y = rowy(i);
	    Tex lt = ltex.get(r.label);
	    if(lt == null)
		ltex.put(r.label, lt = HlTheme.label.render(r.label, HlTheme.dim).tex());
	    g.image(lt, Coord.of(pad, y + ((barh - lt.sz().y) / 2)));
	    HlDraw.field(g, Coord.of(bx, y), Coord.of(bw, barh), HlTheme.slot, HlTheme.slotedge, 3);
	    IMeter m = r.m;
	    if(m == null)
		continue;
	    StringBuilder num = new StringBuilder();
	    for(LayerMeter.Meter l : m.meters) {
		double a = Utils.clip(l.a, 0, 1);
		g.chcolor(l.c);
		g.frect(Coord.of(bx + 1, y + 1), Coord.of((int)Math.round((bw - 2) * a), barh - 2));
		if(num.length() > 0)
		    num.append(" / ");
		num.append((int)Math.round(a * r.scale));
	    }
	    g.chcolor();
	    /* The game's own numbers from the meter's tooltip (for health:
	     * current, soft and hard), else the fill of each layer. */
	    String tn = tipnums(m);
	    String s = (tn != null) ? tn : num.toString();
	    /* Health: darken what is beyond the soft HP (the wounds) and mark
	     * where the soft HP ends. */
	    if((tn != null) && r.hp) {
		String[] p = tn.split(" / ");
		if(p.length >= 3) {
		    try {
			double soft = Double.parseDouble(p[1].replace(',', '.')), hard = Double.parseDouble(p[2].replace(',', '.'));
			if((hard > 0) && (soft < hard)) {
			    int sx = bx + 1 + (int)Math.round((bw - 2) * Utils.clip(soft / hard, 0, 1));
			    g.chcolor(0, 0, 0, 150);
			    g.frect(Coord.of(sx, y + 1), Coord.of(bx + bw - 1 - sx, barh - 2));
			    g.chcolor(255, 240, 200, 230);
			    g.frect(Coord.of(sx - 1, y - UI.scale(1)), Coord.of(Math.max(2, UI.scale(2)), barh + UI.scale(2)));
			    g.chcolor();
			}
		    } catch(NumberFormatException e) {
		    }
		}
	    }
	    /* A state the game gives in brackets, e.g. "(Healing)". */
	    String st = tipstate.get(m);
	    if((st != null) && st.isEmpty())
		st = null;
	    String key = s + "\u0000" + ((st == null) ? "" : st);
	    if(!key.equals(nstr.get(r.key))) {
		nstr.put(r.key, key);
		Tex old = ntex.remove(r.key);
		if(old != null)
		    old.dispose();
		ntex.put(r.key, numtex(s, st));
	    }
	    g.aimage(ntex.get(r.key), Coord.of(nx, y + (barh / 2)), 0.0, 0.5);
	}
	if(sg != null)
	    drawspeed(g, sg, rowy(rows.size()), bx, nx);
    }

    /* The movement speed: the server's speed widget stays hidden (its keys
     * still work), and this row shows its four steps; click one or scroll. */
    private Speedget speed() {
	for(Widget w : gui.meterlist()) {
	    if(w instanceof Speedget)
		return((Speedget)w);
	}
	return(null);
    }

    private static String speedname(Speedget sg) {
	int s = sg.shown();
	return(((s >= 0) && (s < Speedget.tips.length)) ? Speedget.tips[s] : "");
    }

    /* The speed step under c, or -1. */
    private int speedstep(Coord c) {
	if(!onspeed(c))
	    return(-1);
	int x = c.x - (pad + lw), sw = segw();
	if((x < 0) || (x >= (sw + sgap) * 4))
	    return(-1);
	return(Utils.clip(x / (sw + sgap), 0, 3));
    }

    private Tex speedlabel = null, speedtex = null;
    private String speedstr = null;
    private final int sgap = UI.scale(3);

    private int segw() {
	return((barw - (sgap * 3)) / 4);
    }

    private void drawspeed(GOut g, Speedget sg, int y, int bx, int nx) {
	if(speedlabel == null)
	    speedlabel = HlTheme.label.render("SPD", HlTheme.dim).tex();
	g.image(speedlabel, Coord.of(pad, y + ((barh - speedlabel.sz().y) / 2)));
	int sw = segw(), shown = sg.shown();
	int hov = (ui == null) ? -1 : speedstep(ui.mc.sub(rootpos()));
	for(int i = 0; i < 4; i++) {
	    Coord c = Coord.of(bx + (i * (sw + sgap)), y);
	    boolean cur = (i == shown), able = sg.usable(i), lit = able && !cur && (i == hov);
	    HlDraw.field(g, c, Coord.of(sw, barh), cur ? HlTheme.accent : (able ? (lit ? HlDraw.lighter(HlTheme.slot, 0.15) : HlTheme.slot) : HlDraw.darker(HlTheme.slot, 0.6)),
			 cur ? HlTheme.hot : (lit ? HlTheme.accent : (able ? HlTheme.slotedge : HlTheme.alpha(HlTheme.slotedge, 60))), 3);
	    if(!able) {
		/* not possible now: struck through */
		g.chcolor(HlTheme.alpha(HlTheme.dim, 140));
		g.line(c.add(UI.scale(3), barh - UI.scale(2)), c.add(sw - UI.scale(3), UI.scale(2)), 1);
		g.chcolor();
	    }
	}
	String nm = speedname(sg);
	if(!nm.equals(speedstr)) {
	    speedstr = nm;
	    if(speedtex != null)
		speedtex.dispose();
	    speedtex = HlTheme.body.render(nm, HlTheme.text).tex();
	}
	g.aimage(speedtex, Coord.of(nx, y + (barh / 2)), 0.0, 0.5);
    }

    private boolean onspeed(Coord c) {
	Speedget sg = speed();
	if(sg == null)
	    return(false);
	int y = rowy(rows().size());
	return((c.y >= y - UI.scale(3)) && (c.y < y + barh + UI.scale(3)));
    }

    public boolean mousedown(MouseDownEvent ev) {
	if((ev.b == 1) && onspeed(ev.c)) {
	    Speedget sg = speed();
	    int i = speedstep(ev.c);
	    if((i >= 0) && sg.usable(i))
		sg.set(i);
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	if(onspeed(ev.c)) {
	    Speedget sg = speed();
	    if(sg.max >= 0)
		sg.set(Utils.clip(sg.shown() + ev.a, 0, sg.max));
	    return(true);
	}
	return(super.mousewheel(ev));
    }

    /* The numbers in plain text on the card, and a state after them in a
     * dimmer colour. */
    private static Tex numtex(String nums, String state) {
	Text a = HlTheme.body.render(nums, HlTheme.text);
	if(state == null)
	    return(new TexI(a.img));
	Text b = HlTheme.body.render("  \u00b7  " + state, HlTheme.dim);
	java.awt.image.BufferedImage img = TexI.mkbuf(Coord.of(a.sz().x + b.sz().x, Math.max(a.sz().y, b.sz().y)));
	java.awt.Graphics2D gr = img.createGraphics();
	gr.drawImage(a.img, 0, 0, null);
	gr.drawImage(b.img, a.sz().x, 0, null);
	gr.dispose();
	return(new TexI(img));
    }

    private final Map<IMeter, Object> tipinfo = new WeakHashMap<>();
    private final Map<IMeter, String> tipnum = new WeakHashMap<>(), tipstate = new WeakHashMap<>();
    private static final java.util.regex.Pattern statepat = java.util.regex.Pattern.compile("\\(([^()0-9][^()]*)\\)");
    private static final java.util.regex.Pattern numpat = java.util.regex.Pattern.compile("\\d+(?:[.,]\\d+)?(?:\\s*/\\s*\\d+(?:[.,]\\d+)?)+");

    /* The texts of a list of item infos, by any Text or String fields. */
    private static String infotext(List<ItemInfo> info) {
	StringBuilder b = new StringBuilder();
	for(ItemInfo inf : info) {
	    for(Class<?> cl = inf.getClass(); (cl != null) && (cl != Object.class); cl = cl.getSuperclass()) {
		for(java.lang.reflect.Field f : cl.getDeclaredFields()) {
		    if(java.lang.reflect.Modifier.isStatic(f.getModifiers()))
			continue;
		    try {
			f.setAccessible(true);
			Object v = f.get(inf);
			if(v instanceof Text)
			    b.append(((Text)v).text).append('\n');
			else if(v instanceof String)
			    b.append((String)v).append('\n');
		    } catch(ReflectiveOperationException | RuntimeException e) {
		    }
		}
	    }
	}
	return(b.toString());
    }

    private String tipnums(IMeter m) {
	/* Most meters get a plain text tooltip from the server. */
	if(m.tooltip instanceof Widget.KeyboundTip) {
	    String txt = ((Widget.KeyboundTip)m.tooltip).base;
	    if(tipinfo.get(m) == txt)
		return(tipnum.get(m));
	    if(System.getProperty("haven.dbgmeter") != null)
		System.err.println("meter tip: " + txt.replace('\n', '|'));
	    java.util.regex.Matcher mt = numpat.matcher(txt);
	    String ret = mt.find() ? mt.group().replaceAll("\\s*/\\s*", " / ") : null;
	    java.util.regex.Matcher pm = statepat.matcher(txt);
	    tipstate.put(m, pm.find() ? pm.group(1).trim() : null);
	    tipinfo.put(m, txt);
	    tipnum.put(m, ret);
	    return(ret);
	}
	List<ItemInfo> info;
	try {
	    info = m.info();
	} catch(Loading l) {
	    return(tipnum.get(m));
	}
	if((info == null) || info.isEmpty())
	    return(null);
	if(tipinfo.get(m) == info)
	    return(tipnum.get(m));
	String txt = infotext(info);
	if(System.getProperty("haven.dbgmeter") != null)
	    System.err.println("meter tip: " + txt.replace('\n', '|'));
	java.util.regex.Matcher mt = numpat.matcher(txt);
	String ret = mt.find() ? mt.group().replaceAll("\\s*/\\s*", " / ") : null;
	tipinfo.put(m, info);
	tipnum.put(m, ret);
	return(ret);
    }

    public Object tooltip(Coord c, Widget prev) {
	if(onspeed(c)) {
	    Speedget sg = speed();
	    int i = speedstep(c);
	    if((i >= 0) && !sg.usable(i))
		return(Speedget.tips[i] + ": not possible now");
	    return("Speed: " + speedname(sg) + " (click a step or scroll; " + Speedget.kb_speedup.key().name() + " / " + Speedget.kb_speeddn.key().name() + ")");
	}
	List<Row> rows = rows();
	for(int i = 0; i < rows.size(); i++) {
	    int y = rowy(i);
	    if((c.y >= y - UI.scale(3)) && (c.y < y + barh + UI.scale(3))) {
		IMeter m = rows.get(i).m;
		if(m != null)
		    return(m.tooltip(Coord.z, prev));
	    }
	}
	return(super.tooltip(c, prev));
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
