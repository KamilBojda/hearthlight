package haven;

import java.util.*;

/* Chooses the kinds of tiles the maps highlight. Lists the kinds seen on
 * the map so far: rocks and ores, or every kind. */
public class MapTilesWindow extends Window {
    private static MapTilesWindow inst = null;
    private final TextEntry search;
    private boolean all = Utils.getprefb("hl-maptiles-all", false);
    private List<String> rows = new ArrayList<>();
    private int builtrev = -1;
    private String builtq = null;
    private boolean builtall;

    private class RowList extends SListBox<String, Widget> {
	RowList(Coord sz) {
	    super(sz, UI.scale(24));
	}

	protected List<String> items() {return(rows);}

	protected Widget makeitem(String res, int idx, Coord sz) {
	    return(new Widget(sz) {
		    final Text t = HlTheme.body.render(MapHighlight.name(res), HlTheme.text);
		    boolean hover = false;

		    {settip(res);}

		    public void draw(GOut g) {
			boolean on = MapHighlight.chosen(res);
			if(hover) {
			    g.chcolor(255, 255, 255, 18);
			    g.frect(Coord.z, sz);
			}
			int cy = sz.y / 2, bs = UI.scale(14);
			Coord bc = Coord.of(UI.scale(6), cy - (bs / 2));
			HlDraw.field(g, bc, Coord.of(bs, bs), on ? HlDraw.darker(HlTheme.accent, 0.35) : HlTheme.slot, on ? HlTheme.accent : HlTheme.slotedge, 3);
			if(on)
			    HlIcons.draw(g, "check", bc.add(bs / 2, bs / 2), bs, HlTheme.hot);
			g.chcolor(MapHighlight.color(res));
			g.frect(Coord.of(UI.scale(28), cy - UI.scale(5)), Coord.of(UI.scale(10), UI.scale(10)));
			g.chcolor();
			g.image(t.tex(), Coord.of(UI.scale(46), cy - (t.sz().y / 2)));
		    }

		    public boolean mousedown(MouseDownEvent ev) {
			if(ev.b == 1) {
			    MapHighlight.choose(res, !MapHighlight.chosen(res));
			    if(MapHighlight.chosen(res) && !MapHighlight.tiles)
				MapHighlight.tiles(true);
			    return(true);
			}
			return(super.mousedown(ev));
		    }

		    public boolean mousehover(MouseHoverEvent ev, boolean on) {
			hover = on;
			return(super.mousehover(ev, on));
		    }
		});
	}
    }

    private MapTilesWindow() {
	super(Coord.z, "Map highlights", true);
	int w = UI.scale(300);
	Widget prev = add(new CheckBox("Highlight the chosen tiles on the maps") {
		{a = MapHighlight.tiles;}
		public void tick(double dt) {a = MapHighlight.tiles; super.tick(dt);}
		public void set(boolean v) {MapHighlight.tiles(v); a = v;}
	    }, 0, 0);
	prev = add(new CheckBox("List every kind of tile, not only rocks and ores") {
		{a = all;}
		public void set(boolean v) {all = v; a = v; Utils.setprefb("hl-maptiles-all", v);}
	    }, prev.pos("bl").adds(0, 4));
	search = add(new TextEntry(w, ""), prev.pos("bl").adds(0, 6));
	search.settip("Filter by name");
	prev = add(new RowList(Coord.of(w, UI.scale(300))), search.pos("bl").adds(0, 4));
	prev = add(new Img(HlTheme.small.renderwrap("Kinds appear here once they have been seen on the map. Click one to highlight it.", HlTheme.dim, w).tex()),
		   prev.pos("bl").adds(0, 4));
	pack();
    }

    private void rebuild() {
	String q = search.text().trim().toLowerCase();
	if((builtrev == MapHighlight.seenrev) && q.equals(builtq) && (builtall == all))
	    return;
	builtrev = MapHighlight.seenrev;
	builtq = q;
	builtall = all;
	List<String> out = new ArrayList<>();
	for(String r : MapHighlight.seen()) {
	    if(!all && !MapHighlight.rock(r) && !MapHighlight.chosen(r))
		continue;
	    if(!q.isEmpty() && !MapHighlight.name(r).toLowerCase().contains(q) && !r.contains(q))
		continue;
	    out.add(r);
	}
	/* The chosen ones first, then by name. */
	out.sort(Comparator.comparing((String r) -> !MapHighlight.chosen(r)).thenComparing(MapHighlight::name));
	rows = out;
    }

    public void tick(double dt) {
	super.tick(dt);
	rebuild();
    }

    public static void toggle(GameUI gui) {
	if((inst == null) || (inst.parent == null)) {
	    inst = gui.add(new MapTilesWindow(), Utils.getprefc("wndc-maptiles", new Coord(UI.scale(240), UI.scale(120))));
	    inst.reqclose(() -> {Utils.setprefc("wndc-maptiles", inst.c); inst.hide();});
	    inst.raise();
	    return;
	}
	if(inst.visible()) {
	    Utils.setprefc("wndc-maptiles", inst.c);
	    inst.hide();
	} else {
	    inst.show();
	    inst.raise();
	}
    }
}
