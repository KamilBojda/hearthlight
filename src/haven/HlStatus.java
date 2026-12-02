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
	return(String.format("Day %d of month %d, year %d. %s.", day, month, year, phases[phase(a)]));
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
