package haven;

import java.awt.Color;
import java.util.*;

/* The window of the recipe book: what to craft and how many, and the
 * ingredients needed, with how many of them are carried. */
public class RecipeBookPanel extends Widget {
    private final GameUI gui;
    private final RecipeList rl;
    private final IngList il;
    private final Label status;
    private List<RecipeBook.Recipe> recipes = new ArrayList<>();
    private List<IngRow> ingrows = new ArrayList<>();
    private int seenrev = -1;
    private double last = 0;
    public RecipeBook.Recipe selected = null;
    private final java.util.function.Consumer<RecipeBook.Recipe> onselect;
    private static final Color good = new Color(128, 255, 128), bad = new Color(255, 112, 112);

    private static class IngRow {
	final String res, name;
	int need, have;

	IngRow(String res, String name) {
	    this.res = res;
	    this.name = name;
	}
    }

    private class RecipeList extends SListBox<RecipeBook.Recipe, Widget> {
	RecipeList(Coord sz) {
	    super(sz, UI.scale(26));
	}

	protected List<RecipeBook.Recipe> items() {return(recipes);}

	protected Widget makeitem(RecipeBook.Recipe r, int idx, Coord sz) {
	    return(new RecipeRow(r, sz));
	}
    }

    private class RecipeRow extends Widget {
	final RecipeBook.Recipe r;
	final Label qty, done;
	final Text nameT;

	RecipeRow(RecipeBook.Recipe r, Coord sz) {
	    super(sz);
	    this.r = r;
	    int bw = UI.scale(22);
	    nameT = Text.render(r.name, Color.WHITE);
	    int x = sz.x - UI.scale(4) - bw;
	    add(new Button(bw, "x", () -> {RecipeBook.remove(r); refresh();}), x, UI.scale(1)).settip("Remove from the book");
	    x -= UI.scale(78);
	    done = add(new Label(""), x, UI.scale(4));
	    x -= bw + UI.scale(2);
	    add(new Button(bw, "+", () -> {RecipeBook.setqty(r, r.qty + step()); refresh();}), x, UI.scale(1)).settip("More (Shift: 5)");
	    x -= UI.scale(30);
	    qty = add(new Label(""), x, UI.scale(4));
	    x -= bw + UI.scale(2);
	    add(new Button(bw, "-", () -> {RecipeBook.setqty(r, r.qty - step()); refresh();}), x, UI.scale(1)).settip("Fewer (Shift: 5)");
	    upd();
	}

	int step() {
	    return(((ui != null) && ((ui.modflags() & UI.MOD_SHIFT) != 0)) ? 5 : 1);
	}

	String lq = null, ld = null;
	public void draw(GOut g) {
	    if(r == selected) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 60));
		g.frect(Coord.z, sz);
		g.chcolor();
	    }
	    int nw = Math.max(0, qty.c.x - UI.scale(32));
	    g.reclip(Coord.of(UI.scale(4), 0), Coord.of(nw, sz.y)).image(nameT.tex(), Coord.of(0, (sz.y - nameT.sz().y) / 2));
	    super.draw(g);
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.propagate(this) || super.mousedown(ev))
		return(true);
	    if(ev.b == 1) {
		selected = r;
		if(onselect != null)
		    onselect.accept(r);
		return(true);
	    }
	    return(false);
	}

	void upd() {
	    String q = "x" + r.qty, d = r.crafted + "/" + r.qty;
	    if(!q.equals(lq)) {
		qty.settext(q);
		lq = q;
	    }
	    if(!d.equals(ld)) {
		done.settext(d);
		ld = d;
	    }
	    done.setcolor((r.crafted >= r.qty) ? good : Color.WHITE);
	}

	public void tick(double dt) {
	    super.tick(dt);
	    upd();
	}
    }

    private class IngList extends SListBox<IngRow, Widget> {
	IngList(Coord sz) {
	    super(sz, UI.scale(20));
	}

	protected List<IngRow> items() {return(ingrows);}

	protected Widget makeitem(IngRow e, int idx, Coord sz) {
	    return(new Widget(sz) {
		    {settip("Click to choose which carried items count for this ingredient");}

		    public boolean mousedown(MouseDownEvent ev) {
			if(ev.b != 1)
			    return(false);
			RecipeBook.Carried car = RecipeBook.carried(gui);
			Set<String> al = RecipeBook.aliases(e.res);
			List<String> kinds = new ArrayList<>(car.res.keySet());
			kinds.sort(Comparator.comparing((String k) -> car.display.getOrDefault(k, k).toLowerCase()));
			if(kinds.isEmpty())
			    return(true);
			SListMenu.of(UI.scale(260, 180), kinds,
				     k -> (al.contains(k) ? "[x] " : "[ ] ") + car.display.getOrDefault(k, k) + "  x" + car.res.get(k),
				     k -> {RecipeBook.togglealias(e.res, e.name, k, car.display.getOrDefault(k, k)); refresh();})
			    .addat(this, ev.c);
			return(true);
		    }

		    Text nt = Text.render(e.name, Color.WHITE);
		    int lh = -1, ln = -1;
		    Text ct;

		    public void draw(GOut g) {
			g.image(nt.tex(), Coord.of(UI.scale(4), (sz.y - nt.sz().y) / 2));
			if((lh != e.have) || (ln != e.need)) {
			    ct = Text.render(e.have + "/" + e.need, (e.have >= e.need) ? good : bad);
			    lh = e.have;
			    ln = e.need;
			}
			g.aimage(ct.tex(), Coord.of(sz.x - UI.scale(6), sz.y / 2), 1.0, 0.5);
		    }
		});
	}
    }

    public RecipeBookPanel(GameUI gui, int w, java.util.function.Consumer<RecipeBook.Recipe> onselect) {
	super(Coord.z);
	this.gui = gui;
	this.onselect = onselect;
	Widget prev = add(new Label("Recipes to craft:"), 0, 0);
	rl = add(new RecipeList(Coord.of(w, UI.scale(150))), prev.pos("bl").adds(0, 3));
	prev = add(new Label("Ingredients needed (carried/needed; click a row to match items):"), rl.pos("bl").adds(0, 8));
	il = add(new IngList(Coord.of(w, UI.scale(130))), prev.pos("bl").adds(0, 3));
	status = add(new Label(""), il.pos("bl").adds(0, 6));
	Widget cb = add(new Button(UI.scale(100), "Craft the book", () -> BookCraft.craftbook(gui)), status.pos("bl").adds(0, 8));
	cb.settip("Craft every recipe in the book up to its planned amount (Esc stops)");
	cb = add(new Button(UI.scale(68), "Groups", () -> GroupsWindow.toggle(gui)), cb.pos("ur").adds(8, 0));
	cb.settip("Which items count for which ingredient");
	cb = add(new Button(UI.scale(68), "Reset", () -> {RecipeBook.resetprogress(); refresh();}), cb.pos("ur").adds(8, 0));
	cb.settip("Set the crafted counters back to zero");
	add(new Button(UI.scale(68), "Clear", () -> {RecipeBook.clear(); selected = null; refresh();}), cb.pos("ur").adds(8, 0)).settip("Empty the book");
	pack();
	refresh();
    }

    private void refresh() {
	if(seenrev != RecipeBook.rev) {
	    recipes = RecipeBook.all();
	    seenrev = RecipeBook.rev;
	}
	Map<String, String> names = new HashMap<>();
	Map<String, Integer> need = RecipeBook.needs(names);
	RecipeBook.Carried have = RecipeBook.carried(gui);
	List<IngRow> rows = new ArrayList<>();
	int got = 0, total = 0;
	for(Map.Entry<String, Integer> e : need.entrySet()) {
	    IngRow r = new IngRow(e.getKey(), names.get(e.getKey()));
	    r.need = e.getValue();
	    r.have = have.have(e.getKey(), r.name);
	    if(System.getProperty("haven.dbgbook") != null)
		System.err.println("book: need " + e.getKey() + " / " + r.name + " have " + r.have + " carried res " + have.res + " names " + have.name);
	    got += Math.min(r.have, r.need);
	    total += r.need;
	    rows.add(r);
	}
	rows.sort(Comparator.comparing((IngRow r) -> r.name.toLowerCase()));
	/* Keep the old row objects (and their widgets) when nothing changed. */
	boolean same = rows.size() == ingrows.size();
	for(int i = 0; same && (i < rows.size()); i++) {
	    IngRow a = rows.get(i), b = ingrows.get(i);
	    same = a.res.equals(b.res) && (a.need == b.need);
	    if(same)
		b.have = a.have;
	}
	if(!same)
	    ingrows = rows;
	int crafted = 0, planned = 0;
	for(RecipeBook.Recipe r : recipes) {
	    crafted += Math.min(r.crafted, r.qty);
	    planned += r.qty;
	}
	status.settext(String.format("Crafted %d/%d   Ingredients on you %d/%d", crafted, planned, got, total));
    }

    public void tick(double dt) {
	super.tick(dt);
	double now = Utils.rtime();
	if((now - last > 0.4) || (seenrev != RecipeBook.rev)) {
	    last = now;
	    refresh();
	}
    }
}
