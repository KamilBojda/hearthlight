package haven;

import java.awt.Color;

/* The strip at the top center: time of day, season and moon. */
public class HlStatus extends Widget {
    private static final String[] seasons = {"Spring", "Summer", "Autumn", "Winter"};
    private static final int[] slength = {30, 105, 30, 15};
    private static final String[] phases = {"New moon", "Waxing crescent", "First quarter", "Waxing gibbous",
					    "Full moon", "Waning gibbous", "Last quarter", "Waning crescent"};
    private Text line, sub;
    private String lstr = null;
    private Astronomy last = null;

    public HlStatus() {
	super(UI.scale(240, 30));
    }

    private static int phase(Astronomy a) {
	return((int)Math.round(a.mp * 8) % 8);
    }

    public void draw(GOut g) {
	Astronomy a = ui.sess.glob.ast;
	if(a == null)
	    return;
	int hh = (int)(24 * a.dt), mm = (int)(60 * ((24 * a.dt) - hh));
	int si = Utils.clip(a.is, 0, 3);
	int day = (int)(slength[si] * a.sp) + 1;
	String s = String.format("%02d:%02d   %s, day %d of %d", hh, mm, seasons[si], day, slength[si]);
	String dw = dewy(hh * 60 + mm);
	if(dw != null)
	    s += "   \u00b7   " + dw;
	/* The running timer that finishes first. */
	Timers.Timer tm = Timers.soonest();
	if(tm != null)
	    s += "   \u00b7   " + tm.name + " " + tm.text();
	if(!s.equals(lstr)) {
	    lstr = s;
	    line = HlTheme.bold.render(s, HlTheme.text);
	    int w = line.sz().x + UI.scale(56);
	    if(w != sz.x) {
		resize(Coord.of(w, sz.y));
		if(parent instanceof GameUI)
		    ((GameUI)parent).hllayout();
	    }
	}
	HlDraw.card(g, Coord.z, sz);
	Coord ic = Coord.of(UI.scale(18), sz.y / 2);
	if(a.night)
	    HlIcons.draw(g, "moon" + phase(a), ic, UI.scale(18), new Color(226, 226, 236));
	else
	    HlIcons.draw(g, "sun", ic, UI.scale(18), HlTheme.hot);
	g.image(line.tex(), Coord.of(UI.scale(36), (sz.y - line.sz().y) / 2));
    }

    public Object tooltip(Coord c, Widget prev) {
	Astronomy a = ui.sess.glob.ast;
	if(a == null)
	    return(null);
	int day = (int)Math.floor(a.md) + 1, month = (int)Math.floor(a.ym) + 1, year = (int)Math.floor(a.years) + 1;
	int si = Utils.clip(a.is, 0, 3);
	return(String.format("Day %d of month %d, year %d. %s.\n%s ends in %s (real time).", day, month, year, phases[phase(a)],
			     seasons[si], realtime((1.0 - a.sp) * slength[si] * 24 * 60)));
    }

    /* Hearthlight: dewy lady's mantle can be picked from 04:45 to 07:15
     * game time; the real time left then, or (when chosen) until the next. */
    public static volatile boolean dewyalways = Utils.getprefb("hl-dewyalways", false);
    public static void dewyalways(boolean v) {dewyalways = v; Utils.setprefb("hl-dewyalways", v);}
    private static final int dewyfrom = (4 * 60) + 45, dewyto = (7 * 60) + 15;

    private static String dewy(int gmin) {
	if((gmin >= dewyfrom) && (gmin <= dewyto))
	    return("Dewy mantle " + realtime(dewyto - gmin) + " left");
	if(!dewyalways)
	    return(null);
	int until = (gmin < dewyfrom) ? (dewyfrom - gmin) : ((24 * 60) - gmin + dewyfrom);
	return("Dewy mantle in " + realtime(until));
    }

    /* Game minutes as real time: "1:05" (h:mm) or "3d 4:05". */
    private static String realtime(double gmin) {
	int m = (int)Math.ceil(gmin / HlOpts.SERVER_RATIO);
	int d = m / (24 * 60);
	m %= 24 * 60;
	String hm = String.format("%d:%02d", m / 60, m % 60);
	return((d > 0) ? (d + "d " + hm) : hm);
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
