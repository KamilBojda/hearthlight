package haven;

import java.awt.Color;
import java.util.*;

/* The vitals card: health, stamina and energy as slim labelled bars. The
 * server's meter widgets stay hidden; this card reads their values. */
public class HlVitals extends Widget {
    private static final String[] kinds = {"/hp", "/stam", "/nrj"};
    private static final String[] labels = {"HP", "STA", "NRG"};
    private static final int[] scales = {100, 100, 10000};
    private final GameUI gui;
    private final Tex[] ltex = new Tex[3];
    private final String[] nstr = new String[3];
    private final Tex[] ntex = new Tex[3];
    private final int barh = UI.scale(10), lw = UI.scale(32), pad = HlTheme.pad, rowh = UI.scale(16);

    public HlVitals(GameUI gui) {
	super(UI.scale(230, 0));
	resize(Coord.of(sz.x, (pad * 2) + (rowh * 3) - (rowh - barh)));
	this.gui = gui;
	for(int i = 0; i < 3; i++)
	    ltex[i] = HlTheme.label.render(labels[i], HlTheme.dim).tex();
    }

    private IMeter meter(int i) {
	for(Widget w : gui.meterlist()) {
	    if(w instanceof IMeter) {
		try {
		    if(((IMeter)w).bg.get().name.endsWith(kinds[i]))
			return((IMeter)w);
		} catch(Loading l) {
		}
	    }
	}
	return(null);
    }

    private int rowy(int i) {
	return(pad + (i * rowh));
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	int bx = pad + lw, bw = sz.x - bx - pad;
	for(int i = 0; i < 3; i++) {
	    int y = rowy(i);
	    g.image(ltex[i], Coord.of(pad, y + ((barh - ltex[i].sz().y) / 2)));
	    HlDraw.field(g, Coord.of(bx, y), Coord.of(bw, barh), HlTheme.slot, HlTheme.slotedge, 3);
	    IMeter m = meter(i);
	    if(m == null)
		continue;
	    StringBuilder num = new StringBuilder();
	    for(LayerMeter.Meter l : m.meters) {
		double a = Utils.clip(l.a, 0, 1);
		g.chcolor(l.c);
		g.frect(Coord.of(bx + 1, y + 1), Coord.of((int)Math.round((bw - 2) * a), barh - 2));
		if(num.length() > 0)
		    num.append(" / ");
		num.append((int)Math.round(a * scales[i]));
	    }
	    g.chcolor();
	    /* The game's own numbers from the meter's tooltip (for health:
	     * current, soft and hard), else the fill of each layer. */
	    String tn = tipnums(m);
	    String s = (tn != null) ? tn : num.toString();
	    /* Health: darken what is beyond the soft HP (the wounds) and mark
	     * where the soft HP ends. */
	    if((tn != null) && kinds[i].equals("/hp")) {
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
	    if(!s.equals(nstr[i])) {
		nstr[i] = s;
		BufferedImageHolder.dispose(ntex[i]);
		java.awt.image.BufferedImage img = HlTheme.label.render(s, Color.WHITE).img;
		ntex[i] = new TexI(Utils.outline2(Utils.outline2(img, Color.BLACK), Color.BLACK));
	    }
	    g.aimage(ntex[i], Coord.of(bx + (bw / 2), y + (barh / 2)), 0.5, 0.5);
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

    private static class BufferedImageHolder {
	static void dispose(Tex t) {
	    if(t != null)
		t.dispose();
	}
    }

    public Object tooltip(Coord c, Widget prev) {
	for(int i = 0; i < 3; i++) {
	    int y = rowy(i);
	    if((c.y >= y - UI.scale(3)) && (c.y < y + barh + UI.scale(3))) {
		IMeter m = meter(i);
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
