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
    private final int barh = UI.scale(14), lw = UI.scale(32), pad = HlTheme.pad, rowh = UI.scale(19);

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
	super(UI.scale(230, 0));
	this.gui = gui;
	fit(3);
    }

    private void fit(int n) {
	int h = (pad * 2) + (rowh * n) - (rowh - barh);
	if(sz.y != h)
	    resize(Coord.of(sz.x, h));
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
	fit(rows.size());
	HlDraw.card(g, Coord.z, sz);
	int bx = pad + lw, bw = sz.x - bx - pad;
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
	    if((st != null) && !st.isEmpty())
		s = s + "  \u00b7  " + st;
	    if(!s.equals(nstr.get(r.key))) {
		nstr.put(r.key, s);
		Tex old = ntex.remove(r.key);
		if(old != null)
		    old.dispose();
		java.awt.image.BufferedImage img = HlTheme.label.render(s, Color.WHITE).img;
		/* One thin outline: the numbers sit inside the bar, and a
		 * thicker one blurs small text with some system fonts. */
		ntex.put(r.key, new TexI(Utils.outline2(img, new Color(0, 0, 0, 210))));
	    }
	    g.aimage(ntex.get(r.key), Coord.of(bx + (bw / 2), y + (barh / 2)), 0.5, 0.5);
	}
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
