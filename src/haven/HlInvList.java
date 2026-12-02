package haven;

import java.util.*;
import java.awt.Color;

/* A list beside an inventory of what it holds, summed up by kind, with
 * the count and the best quality. It follows the inventory's search field.
 * Click a row to pick up the best item of that kind, Shift+click to move
 * it to the other inventory; hovering a row outlines those items. */
public class HlInvList extends SListBox<HlInvList.Entry, Widget> {
    public static final int rowh = UI.scale(26), width = UI.scale(210);
    private static final String stackcls = "haven.res.ui.stackinv.ItemStack";
    private final Inventory inv;
    private final Map<String, Entry> entries = new HashMap<>();
    private List<Entry> shown = new ArrayList<>();
    private double lastscan = 0;
    private String lfilter = null;

    public static class Entry {
	public final String key, name;
	public final Resource res;
	public final Text nameT;
	public int count;
	public double q;
	public GItem best;
	public WItem bestw;
	public final List<GItem> items = new ArrayList<>();
	private int ctc = -1, qtc = -2, qrev = -1;
	private Text countT, qT;

	Entry(String key, String name, Resource res) {
	    this.key = key;
	    this.name = name;
	    this.res = res;
	    this.nameT = HlTheme.body.render(name, HlTheme.text);
	}
    }

    public HlInvList(Inventory inv, int h) {
	super(Coord.of(width, h), rowh, UI.scale(1));
	this.inv = inv;
    }

    protected List<Entry> items() {return(shown);}

    protected Widget makeitem(Entry e, int idx, Coord sz) {
	return(new Row(e, sz));
    }

    public class Row extends Widget {
	private final Entry e;
	private boolean hover = false;

	Row(Entry e, Coord sz) {
	    super(sz);
	    this.e = e;
	    settip("Click: pick up the best one. Shift+click: move it to the other inventory.");
	}

	public void draw(GOut g) {
	    if(hover) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 34));
		g.frect(Coord.z, sz);
		g.chcolor();
	    }
	    int isz = sz.y - UI.scale(4), x = UI.scale(2);
	    try {
		Resource.Image img = e.res.layer(Resource.imgc);
		if(img != null)
		    g.image(img.tex(), Coord.of(x, (sz.y - isz) / 2), Coord.of(isz, isz));
	    } catch(Loading l) {
	    }
	    x += isz + UI.scale(6);
	    if(e.ctc != e.count) {
		e.countT = HlTheme.body.render("×" + e.count, HlTheme.dim);
		e.ctc = e.count;
	    }
	    int qv = (e.q < 0) ? -1 : (int)Math.round(e.q);
	    if((e.qtc != qv) || (e.qrev != ItemQuality.rev)) {
		e.qT = (qv < 0) ? null : HlTheme.bold.render("q" + qv, ItemQuality.color(qv));
		e.qtc = qv;
		e.qrev = ItemQuality.rev;
	    }
	    int rx = sz.x - UI.scale(6);
	    if(e.qT != null) {
		g.aimage(e.qT.tex(), Coord.of(rx, sz.y / 2), 1.0, 0.5);
		rx -= e.qT.sz().x + UI.scale(8);
	    }
	    g.aimage(e.countT.tex(), Coord.of(rx, sz.y / 2), 1.0, 0.5);
	    rx -= e.countT.sz().x + UI.scale(6);
	    GOut cg = g.reclip(Coord.of(x, 0), Coord.of(Math.max(0, rx - x), sz.y));
	    cg.image(e.nameT.tex(), Coord.of(0, (sz.y - e.nameT.sz().y) / 2));
	}

	public boolean mousedown(MouseDownEvent ev) {
	    if(ev.b == 1) {
		GItem b = e.best;
		if(b == null)
		    return(true);
		if(ui.modshift && (e.bestw != null))
		    e.bestw.mousedown(new MouseDownEvent(Inventory.sqsz.div(2), 1));
		else
		    b.wdgmsg("take", Inventory.sqsz.div(2));
		return(true);
	    }
	    return(super.mousedown(ev));
	}

	public boolean mousehover(MouseHoverEvent ev, boolean on) {
	    hover = on;
	    if(on)
		inv.highlight = new HashSet<>(e.items);
	    else if((inv.highlight != null) && inv.highlight.containsAll(e.items))
		inv.highlight = null;
	    return(super.mousehover(ev, on));
	}
    }

    /* The items held in a stack, or null if it is not a stack. */
    private static List<GItem> stackitems(GItem item) {
	Widget cont = item.contents;
	if((cont == null) || !stackcls.equals(cont.getClass().getName()))
	    return(null);
	Set<GItem> ret = Collections.newSetFromMap(new IdentityHashMap<>());
	for(Widget ch : cont.children()) {
	    if(ch instanceof GItem)
		ret.add((GItem)ch);
	    else if(ch instanceof WItem)
		ret.add(((WItem)ch).item);
	}
	return(new ArrayList<>(ret));
    }

    /* part: an item, or one item of a stack (top: the stack in the grid). */
    private void add(GItem part, WItem top, boolean counted) {
	try {
	    List<ItemInfo> info = part.info();
	    ItemInfo.Name nm = ItemInfo.find(ItemInfo.Name.class, info);
	    Resource res = part.resource();
	    String name = (nm != null) ? nm.str.text : res.name;
	    if(name.endsWith(", stack of"))
		name = name.substring(0, name.length() - ", stack of".length());
	    int amount = 1;
	    if(!counted) {
		for(ItemInfo inf : info) {
		    if(inf instanceof GItem.Amount) {
			amount = Math.max(1, ((GItem.Amount)inf).itemnum());
			break;
		    }
		}
	    }
	    String key = res.name + "|" + name;
	    Entry e = entries.get(key);
	    if(e == null)
		entries.put(key, e = new Entry(key, name, res));
	    e.count += amount;
	    e.items.add(top.item);
	    double q = ItemQuality.own(part);
	    if(Double.isNaN(q))
		q = -1;
	    if((e.best == null) || (q > e.q)) {
		e.best = part;
		e.bestw = top;
		e.q = q;
	    }
	} catch(Loading l) {
	}
    }

    private void rescan() {
	for(Entry e : entries.values()) {
	    e.count = 0;
	    e.best = null;
	    e.bestw = null;
	    e.q = -1;
	    e.items.clear();
	}
	for(WItem w : new ArrayList<>(inv.wmap.values())) {
	    List<GItem> sub = stackitems(w.item);
	    if(sub == null) {
		add(w.item, w, false);
	    } else {
		for(GItem s : sub)
		    add(s, w, true);
	    }
	}
	entries.values().removeIf(e -> e.count <= 0);
	List<Entry> list = new ArrayList<>();
	String f = inv.filter;
	for(Entry e : entries.values()) {
	    if(e.name.toLowerCase().contains(f))
		list.add(e);
	}
	list.sort(Comparator.comparing((Entry e) -> e.name.toLowerCase()).thenComparing(e -> e.key));
	shown = list;
	lfilter = f;
    }

    public void draw(GOut g) {
	HlDraw.field(g, Coord.z, sz, HlTheme.alpha(HlTheme.slot, 200), HlTheme.slotedge, 4);
	super.draw(g);
	if(shown.isEmpty()) {
	    Text t = HlTheme.small.render(inv.filter.isEmpty() ? "Empty" : "No matches", HlTheme.faint);
	    g.image(t.tex(), Coord.of(UI.scale(8), UI.scale(6)));
	    t.dispose();
	}
    }

    public void tick(double dt) {
	double now = Utils.rtime();
	if((now - lastscan > 0.4) || !inv.filter.equals(lfilter)) {
	    lastscan = now;
	    rescan();
	}
	super.tick(dt);
    }
}
