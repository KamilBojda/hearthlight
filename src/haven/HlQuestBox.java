package haven;

import java.util.*;
import java.util.regex.*;

/* The server's view of the current quest, with the distance and direction
 * to the people its open steps name, from the map markers the game makes
 * for the quest givers met so far. */
public class HlQuestBox extends Widget {
    private static final Pattern giverpat = Pattern.compile("(Tell|Greet|Visit|Find|Return to|Talk to| to| at) (\\p{Lu}\\w+)");
    public final Widget qv;
    private final int lineh = UI.scale(18);
    private List<String> givers = new ArrayList<>();
    private final Map<String, Text> lines = new HashMap<>();
    private final Map<String, String> linestr = new HashMap<>();
    private double last = 0;

    public HlQuestBox(Widget qv) {
	super(Coord.z);
	this.qv = add(qv, Coord.z);
	fit();
    }

    private void fit() {
	int h = qv.sz.y + (givers.isEmpty() ? 0 : (UI.scale(6) + (givers.size() * lineh)));
	/* Wide enough for the lines of the givers, so they are not cut off. */
	int lw = 0;
	for(String n : givers) {
	    Text t = lines.get(n);
	    if(t != null)
		lw = Math.max(lw, UI.scale(18) + t.sz().x + UI.scale(4));
	}
	Coord want = Coord.of(Math.max(Math.max(qv.sz.x, UI.scale(200)), lw), h);
	if(!want.equals(sz))
	    resize(want);
    }

    private QuestWnd.Quest.Condition[] conds() {
	if(qv instanceof QuestWnd.Quest.QView)
	    return(((QuestWnd.Quest.QView)qv).info.conds());
	return(new QuestWnd.Quest.Condition[0]);
    }

    public static String giver(String desc) {
	Matcher m = giverpat.matcher(desc);
	return(m.find() ? m.group(2) : null);
    }

    public void tick(double dt) {
	super.tick(dt);
	double now = Utils.rtime();
	if(now - last < 0.5)
	    return;
	last = now;
	List<String> g = new ArrayList<>();
	try {
	    for(QuestWnd.Quest.Condition c : conds()) {
		if(c.done != 0)
		    continue;
		String n = giver(c.desc);
		if((n != null) && !g.contains(n))
		    g.add(n);
	    }
	} catch(Loading l) {
	}
	givers = g;
	GameUI gui = getparent(GameUI.class);
	Gob pl = ((gui == null) || (gui.map == null)) ? null : gui.map.player();
	for(String n : givers) {
	    String s;
	    Coord2d tc = (gui == null) ? null : HlUtil.markerpos(gui, n);
	    if((tc != null) && (pl != null))
		s = String.format("%s \u2014 %.0f m %s", n, HlUtil.tiles(pl.rc, tc), HlUtil.compass(pl.rc, tc));
	    else
		s = n + " \u2014 no map marker";
	    if(!s.equals(linestr.get(n))) {
		linestr.put(n, s);
		lines.put(n, HlTheme.body.render(s, (tc != null) ? HlTheme.hot : HlTheme.faint));
	    }
	}
	fit();
    }

    public void draw(GOut g) {
	super.draw(g);
	if(givers.isEmpty())
	    return;
	int y = qv.sz.y + UI.scale(6);
	g.chcolor(HlTheme.alpha(HlTheme.edge, 140));
	g.frect(Coord.of(0, y - UI.scale(3)), Coord.of(sz.x, Math.max(1, UI.scale(1))));
	g.chcolor();
	for(String n : givers) {
	    Text t = lines.get(n);
	    if(t != null) {
		HlIcons.draw(g, "ico", Coord.of(UI.scale(7), y + (lineh / 2)), UI.scale(12), HlTheme.dim);
		g.image(t.tex(), Coord.of(UI.scale(18), y + ((lineh - t.sz().y) / 2)));
	    }
	    y += lineh;
	}
    }

    public void cresize(Widget ch) {
	if(ch == qv)
	    fit();
    }

    public void cdestroy(Widget w) {
	if(w == qv)
	    reqdestroy();
    }
}
