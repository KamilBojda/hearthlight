package haven;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/* The minimap module: a square minimap with a compass mark, and a row of
 * buttons under it for the claim overlays, the icon settings and the full
 * map. */
public class HlMapPanel extends Widget {
    private static final String[][] btns = {
	{"claim", "Personal claims"}, {"vil", "Village claims"}, {"rlm", "Provinces"},
	{null, null}, {"grid", "Chunk grid"}, {"eye", "View distance"}, {"ore", "Highlight rocks and ores (right-click to choose)"},
	{null, null}, {"ico", "Icon settings"}, {"map", "Open the map (Ctrl+A)"}};
    private final GameUI gui;
    public final MiniMap map;
    private final int rowh = UI.scale(26), bw = UI.scale(22), sepw = UI.scale(8);
    private Tex mask;
    private Text north;
    private int hover = -1;

    public HlMapPanel(GameUI gui, MiniMap map) {
	super(Coord.z);
	this.gui = gui;
	this.map = add(map, Coord.z);
	resize(map.sz.add(0, rowh + UI.scale(4)));
	north = HlTheme.label.render("N", HlTheme.hot);
    }

    /* Rounds the corners of the map in the card's colors and draws its rim. */
    private Tex mask() {
	if(mask == null) {
	    Coord s = map.sz;
	    BufferedImage img = TexI.mkbuf(s);
	    Graphics2D g = img.createGraphics();
	    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	    java.awt.geom.Area out = new java.awt.geom.Area(new Rectangle2D.Double(0, 0, s.x, s.y));
	    int r = UI.scale(6);
	    out.subtract(new java.awt.geom.Area(new RoundRectangle2D.Double(1, 1, s.x - 2, s.y - 2, r * 2, r * 2)));
	    g.setPaint(new GradientPaint(0, 0, HlTheme.bg, 0, s.y, HlTheme.bg2));
	    g.fill(out);
	    float w = Math.max(2f, UI.scale(2));
	    g.setColor(new Color(0, 0, 0, 80));
	    g.setStroke(new BasicStroke(w * 2));
	    g.draw(new RoundRectangle2D.Double(w * 1.5, w * 1.5, s.x - (w * 3), s.y - (w * 3), r * 2 - w * 2, r * 2 - w * 2));
	    g.setColor(HlTheme.edge);
	    g.setStroke(new BasicStroke(w));
	    g.draw(new RoundRectangle2D.Double(w / 2, w / 2, s.x - w, s.y - w, r * 2, r * 2));
	    g.dispose();
	    mask = new TexI(img);
	}
	return(mask);
    }

    private int bw(int i) {
	return((btns[i][0] == null) ? sepw : bw);
    }

    private Coord btnc(int i) {
	int tw = 0, x = 0;
	for(int j = 0; j < btns.length; j++) {
	    tw += bw(j);
	    if(j < i)
		x += bw(j);
	}
	return(Coord.of(((sz.x - tw) / 2) + x, map.sz.y + UI.scale(4)));
    }

    private int btnat(Coord c) {
	for(int i = 0; i < btns.length; i++) {
	    if((btns[i][0] != null) && c.isect(btnc(i), Coord.of(bw, rowh)))
		return(i);
	}
	return(-1);
    }

    private boolean on(String nm) {
	switch(nm) {
	case "claim": case "vil": case "rlm": return(gui.olstate(nm));
	case "map": return((gui.mapfile != null) && gui.mapfile.visible());
	case "grid": return(MapHighlight.grid);
	case "eye": return(MapHighlight.view);
	case "ore": return(MapHighlight.tiles);
	default: return(false);
	}
    }

    public void draw(GOut g) {
	super.draw(g);
	g.image(mask(), Coord.z);
	g.aimage(north.tex(), Coord.of(map.sz.x / 2, UI.scale(5)), 0.5, 0.0);
	for(int i = 0; i < btns.length; i++) {
	    String nm = btns[i][0];
	    if(nm == null) {
		g.chcolor(HlTheme.alpha(HlTheme.edge, 140));
		g.frect(btnc(i).add(sepw / 2, UI.scale(6)), Coord.of(Math.max(1, UI.scale(1)), rowh - UI.scale(12)));
		g.chcolor();
		continue;
	    }
	    boolean o = on(nm);
	    Coord c = btnc(i).add(bw / 2, rowh / 2);
	    if(o) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 55));
		g.fellipse(c, Coord.of(UI.scale(10), UI.scale(10)));
		g.chcolor();
	    }
	    HlIcons.draw(g, nm, c, UI.scale(16), o ? HlTheme.hot : ((i == hover) ? HlTheme.text : HlTheme.dim));
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	int i = btnat(ev.c);
	if((ev.b == 1) && (i >= 0)) {
	    String nm = btns[i][0];
	    if(nm.equals("map"))
		gui.togglemap();
	    else if(nm.equals("grid"))
		MapHighlight.grid(!MapHighlight.grid);
	    else if(nm.equals("eye"))
		MapHighlight.view(!MapHighlight.view);
	    else if(nm.equals("ore"))
		MapHighlight.toggletiles(gui);
	    else if(nm.equals("ico"))
		gui.toggleicons();
	    else
		gui.oltoggle(nm);
	    return(true);
	}
	if((ev.b == 3) && (i >= 0) && btns[i][0].equals("ore")) {
	    MapTilesWindow.toggle(gui);
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	hover = btnat(ev.c);
	super.mousemove(ev);
    }

    public Object tooltip(Coord c, Widget prev) {
	int i = btnat(c);
	return((i >= 0) ? btns[i][1] : super.tooltip(c, prev));
    }
}
