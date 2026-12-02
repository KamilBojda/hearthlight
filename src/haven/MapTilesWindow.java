package haven;

import java.util.*;

/* Chooses the kinds of tiles the maps highlight. The kinds come from a
 * catalog in categories (ores, rocks, natural ground, paving; as
 * KamiClient lists them) and from what the map has shown, so ores can be
 * chosen before they are found. Kinds not seen on the map yet are dimmer.
 * Typing searches every category. */
public class MapTilesWindow extends Window {
    private static MapTilesWindow inst = null;
    private static final String SEEN = "Seen";
    private final TextEntry search;
    private final Tabs tabs;
    private String cat = Utils.getpref("hl-maptiles-cat", MapTileCatalog.categories[0]);
    private List<String> rows = new ArrayList<>();
    private int builtrev = -1;
    private String builtq = null, builtcat = null;

    private static List<String> catnames() {
	List<String> ret = new ArrayList<>(Arrays.asList(MapTileCatalog.categories));
	ret.add(SEEN);
	return(ret);
    }

    private static Set<String> catalog() {
	Set<String> ret = new HashSet<>();
	for(String[] l : MapTileCatalog.tiles)
	    ret.addAll(Arrays.asList(l));
	return(ret);
    }

    /* The kinds of a category: the catalog's, or, for "Seen", the kinds
     * the map has shown that the catalog does not list. */
    private static List<String> kinds(String cat) {
	for(int i = 0; i < MapTileCatalog.categories.length; i++) {
	    if(MapTileCatalog.categories[i].equals(cat))
		return(Arrays.asList(MapTileCatalog.tiles[i]));
	}
	Set<String> known = catalog();
	List<String> ret = new ArrayList<>();
	for(String r : MapHighlight.seen()) {
	    if(!known.contains(r))
		ret.add(r);
	}
	return(ret);
    }

    /* The category tabs. */
    private class Tabs extends Widget {
	private final List<String> names = catnames();
	private final int[] x = new int[names.size() + 1];
	private final Text[] on = new Text[names.size()], off = new Text[names.size()];

	Tabs() {
	    super(Coord.z);
	    int px = UI.scale(8);
	    for(int i = 0; i < names.size(); i++) {
		on[i] = HlTheme.bold.render(names.get(i), HlTheme.hot);
		off[i] = HlTheme.bold.render(names.get(i), HlTheme.dim);
		x[i + 1] = x[i] + on[i].sz().x + (px * 2);
	    }
	    resize(Coord.of(x[names.size()], UI.scale(24)));
	}

	public void draw(GOut g) {
	    boolean searching = !search.text().trim().isEmpty();
	    for(int i = 0; i < names.size(); i++) {
		boolean cur = !searching && names.get(i).equals(cat);
		Text t = cur ? on[i] : off[i];
		g.image(t.tex(), Coord.of(x[i] + ((x[i + 1] - x[i] - t.sz().x) / 2), (sz.y - t.sz().y) / 2 - 1));
		if(cur) {
		    g.chcolor(HlTheme.accent);
		    g.frect(Coord.of(x[i] + UI.scale(3), sz.y - UI.scale(2)), Coord.of(x[i + 1] - x[i] - UI.scale(6), UI.scale(2)));
		    g.chcolor();
		}
	    }
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b == 1) {
		for(int i = 0; i < names.size(); i++) {
		    if((ev.c.x >= x[i]) && (ev.c.x < x[i + 1])) {
			cat = names.get(i);
			Utils.setpref("hl-maptiles-cat", cat);
			search.settext("");
			return(true);
		    }
		}
	    }
	    return(super.mousedown(ev));
	}
    }

    private class RowList extends SListBox<String, Widget> {
	RowList(Coord sz) {
	    super(sz, UI.scale(24));
	}

	protected List<String> items() {return(rows);}

	protected Widget makeitem(String res, int idx, Coord sz) {
	    return(new Widget(sz) {
		    final boolean seen = MapHighlight.isseen(res);
		    final Text t = HlTheme.body.render(MapHighlight.name(res), seen ? HlTheme.text : HlTheme.faint);
		    boolean hover = false;

		    {settip(seen ? res : (res + " (not seen on your map yet)"));}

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
	tabs = new Tabs();
	int w = Math.max(UI.scale(300), tabs.sz.x);
	Widget prev = add(new CheckBox("Highlight the chosen tiles on the maps") {
		{a = MapHighlight.tiles;}
		public void tick(double dt) {a = MapHighlight.tiles; super.tick(dt);}
		public void set(boolean v) {MapHighlight.tiles(v); a = v;}
	    }, 0, 0);
	prev = add(tabs, prev.pos("bl").adds(0, 8));
	search = add(new TextEntry(w, ""), prev.pos("bl").adds(0, 6));
	search.settip("Search every category by name");
	RowList list = add(new RowList(Coord.of(w, UI.scale(300))), search.pos("bl").adds(0, 4));
	prev = add(new Button(UI.scale(70), "All", false, () -> chooseall(true)), list.pos("bl").adds(0, 6)).settip("Highlight every kind listed");
	add(new Button(UI.scale(70), "None", false, () -> chooseall(false)), prev.pos("ur").adds(6, 0)).settip("Highlight none of the kinds listed");
	pack();
	setfocus(search);
    }

    private void chooseall(boolean on) {
	for(String r : rows)
	    MapHighlight.choose(r, on);
	if(on && !rows.isEmpty() && !MapHighlight.tiles)
	    MapHighlight.tiles(true);
    }

    private void rebuild() {
	String q = search.text().trim().toLowerCase();
	if((builtrev == MapHighlight.seenrev) && q.equals(builtq) && cat.equals(builtcat))
	    return;
	builtrev = MapHighlight.seenrev;
	builtq = q;
	builtcat = cat;
	List<String> out = new ArrayList<>();
	if(q.isEmpty()) {
	    out.addAll(kinds(cat));
	} else {
	    Set<String> all = new LinkedHashSet<>();
	    for(String c : catnames())
		all.addAll(kinds(c));
	    for(String r : all) {
		if(MapHighlight.name(r).toLowerCase().contains(q) || r.contains(q))
		    out.add(r);
	    }
	}
	out.sort(Comparator.comparing(MapHighlight::name));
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
