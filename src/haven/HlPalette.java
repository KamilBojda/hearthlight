package haven;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.*;

/* The command palette: one search over actions and recipes, windows and
 * commands. With an empty query it browses the action categories. Up and
 * Down choose, Enter runs, Esc closes; actions can be dragged onto the
 * belt. */
public class HlPalette extends Widget {
    public static class Command {
	public final String name, icon, kind;
	public final Runnable run;

	public Command(String name, String icon, String kind, Runnable run) {
	    this.name = name; this.icon = icon; this.kind = kind; this.run = run;
	}
    }

    private static class Entry {
	final String name, kind;
	final MenuGrid.PagButton btn;
	final Command cmd;
	final boolean cat;
	Text tname, tkind;

	Entry(MenuGrid.PagButton btn, String name, boolean cat, String path) {
	    this.btn = btn; this.cmd = null; this.name = name; this.cat = cat;
	    this.kind = cat ? "Category" : ((path == null) ? "Action" : path);
	}

	Entry(Command cmd) {
	    this.btn = null; this.cmd = cmd; this.name = cmd.name; this.cat = false; this.kind = cmd.kind;
	}
    }

    private final GameUI gui;
    private final List<Command> commands;
    private final TextEntry input;
    private final int rows = 10, rowh = UI.scale(30), pad = HlTheme.pad, inh = UI.scale(30);
    private List<Entry> shown = Collections.emptyList();
    private int sel = 0, scroll = 0;
    private String lq = null;
    private MenuGrid.Pagina scope = null, lscope = null;
    private int lseq = -1;
    private final Map<MenuGrid.PagButton, Tex> icons = new WeakHashMap<>();
    private Entry pressed = null, dragging = null, hover = null;
    private Coord pressc;
    private UI.Grab grab;
    private Tex ttt;
    private Entry tte;

    public HlPalette(GameUI gui, List<Command> commands) {
	super(UI.scale(520, 0));
	this.gui = gui;
	this.commands = commands;
	resize(Coord.of(sz.x, pad + inh + UI.scale(6) + (rows * rowh) + pad));
	input = add(new TextEntry(sz.x - (pad * 2), "") {
		public void activate(String text) {
		    run(sel);
		}
	    }, Coord.of(pad, pad));
	input.resize(input.sz.x, inh);
    }

    public void open() {
	scope = null;
	input.settext("");
	sel = 0;
	scroll = 0;
	lq = null;
	show();
	raise();
	setfocus(input);
	parent.setfocus(this);
    }

    /* Browse a category, as if it had been opened from the list. */
    public void scope(MenuGrid.Pagina p) {
	scope = p;
	sel = 0;
    }

    public void close() {
	hide();
	if(gui.map != null)
	    gui.setfocus(gui.map);
    }

    private static String safename(MenuGrid.PagButton b) {
	try {
	    return(b.name());
	} catch(Loading l) {
	    return(null);
	}
    }

    private static int rank(String name, String q) {
	String n = name.toLowerCase();
	if(n.startsWith(q))
	    return(0);
	if(n.contains(" " + q))
	    return(1);
	if(n.contains(q))
	    return(2);
	return(-1);
    }

    private String pathof(MenuGrid.PagButton b) {
	try {
	    MenuGrid.Pagina p = b.pag.parent();
	    if(p == null)
		return(null);
	    return(p.button().name());
	} catch(Loading l) {
	    return(null);
	}
    }

    private void refresh() {
	MenuGrid m = gui.menu;
	String q = input.text().trim().toLowerCase();
	List<Entry> ret = new ArrayList<>();
	if(q.isEmpty()) {
	    if(m != null) {
		for(MenuGrid.PagButton b : m.children(scope)) {
		    String n = safename(b);
		    if(n != null)
			ret.add(new Entry(b, n, !m.children(b.pag).isEmpty(), null));
		}
	    }
	    if(scope == null) {
		for(Command c : commands)
		    ret.add(new Entry(c));
	    }
	} else {
	    List<Object[]> ranked = new ArrayList<>();
	    for(Command c : commands) {
		int r = rank(c.name, q);
		if(r >= 0)
		    ranked.add(new Object[] {r, new Entry(c)});
	    }
	    if(m != null) {
		Set<MenuGrid.Pagina> all;
		synchronized(m.paginae) {
		    all = new HashSet<>(m.paginae);
		}
		for(MenuGrid.Pagina p : all) {
		    MenuGrid.PagButton b;
		    try {
			b = p.button();
		    } catch(Loading e) {
			continue;
		    }
		    String n = safename(b);
		    if(n == null)
			continue;
		    int r = rank(n, q);
		    if(r >= 0)
			ranked.add(new Object[] {r, new Entry(b, n, !m.children(p).isEmpty(), pathof(b))});
		}
	    }
	    ranked.sort(Comparator.comparing((Object[] o) -> (Integer)o[0]).thenComparing(o -> ((Entry)o[1]).name));
	    for(Object[] o : ranked)
		ret.add((Entry)o[1]);
	}
	shown = ret;
	sel = Utils.clip(sel, 0, Math.max(0, ret.size() - 1));
	scroll = 0;
	lq = q;
	lscope = scope;
	lseq = (m == null) ? -1 : m.pagseq;
    }

    public void tick(double dt) {
	super.tick(dt);
	if(!visible())
	    return;
	MenuGrid m = gui.menu;
	String q = input.text().trim().toLowerCase();
	if(!q.equals(lq) || (scope != lscope) || ((m != null) && (m.pagseq != lseq))) {
	    if(!q.equals(lq))
		sel = 0;
	    refresh();
	}
	if(sel < scroll)
	    scroll = sel;
	if(sel >= scroll + rows)
	    scroll = sel - rows + 1;
    }

    private void run(int i) {
	if((i < 0) || (i >= shown.size()))
	    return;
	Entry e = shown.get(i);
	if(e.cmd != null) {
	    close();
	    e.cmd.run.run();
	} else if(e.cat) {
	    scope = e.btn.pag;
	    input.settext("");
	    sel = 0;
	} else {
	    close();
	    gui.menu.use(e.btn, new MenuGrid.Interaction(), false);
	}
    }

    private void back() {
	if(scope != null) {
	    try {
		scope = scope.parent();
	    } catch(Loading l) {
		scope = null;
	    }
	    sel = 0;
	}
    }

    public boolean keydown(KeyDownEvent ev) {
	switch(ev.code) {
	case KeyEvent.VK_ESCAPE:
	    if(scope != null)
		back();
	    else
		close();
	    return(true);
	case KeyEvent.VK_DOWN:
	    sel = Math.min(sel + 1, Math.max(0, shown.size() - 1));
	    return(true);
	case KeyEvent.VK_UP:
	    sel = Math.max(sel - 1, 0);
	    return(true);
	case KeyEvent.VK_ENTER:
	    run(sel);
	    return(true);
	case KeyEvent.VK_BACK_SPACE:
	    if(input.text().isEmpty() && (scope != null)) {
		back();
		return(true);
	    }
	    break;
	}
	return(super.keydown(ev));
    }

    private Coord listul() {
	return(Coord.of(pad, pad + inh + UI.scale(6)));
    }

    private int rowat(Coord c) {
	Coord lu = listul();
	if(!c.isect(lu, Coord.of(sz.x - (pad * 2), rows * rowh)))
	    return(-1);
	int i = scroll + ((c.y - lu.y) / rowh);
	return((i < shown.size()) ? i : -1);
    }

    private Tex icon(MenuGrid.PagButton b, int isz) {
	Tex t = icons.get(b);
	if(t == null) {
	    try {
		java.awt.image.BufferedImage img = b.img();
		if(img != null)
		    icons.put(b, t = new TexI(PUtils.uiscale(img, Coord.of(isz, isz))));
	    } catch(Loading l) {
	    }
	}
	return(t);
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	super.draw(g);
	if(input.text().isEmpty()) {
	    String hint = (scope == null) ? "Search actions, recipes, windows and commands" : "Browsing a category — Esc or Backspace goes back";
	    Text h = HlTheme.body.render(hint, HlTheme.faint);
	    g.image(h.tex(), input.c.add(UI.scale(10), (input.sz.y - h.sz().y) / 2));
	    h.dispose();
	}
	Coord lu = listul();
	int isz = rowh - UI.scale(6);
	for(int r = 0; r < rows; r++) {
	    int i = scroll + r;
	    if(i >= shown.size())
		break;
	    Entry e = shown.get(i);
	    Coord ul = lu.add(0, r * rowh);
	    if(i == sel) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 50));
		g.frect(ul, Coord.of(sz.x - (pad * 2), rowh - UI.scale(2)));
		g.chcolor(HlTheme.accent);
		g.frect(ul, Coord.of(UI.scale(2), rowh - UI.scale(2)));
		g.chcolor();
	    } else if(e == hover) {
		g.chcolor(255, 255, 255, 12);
		g.frect(ul, Coord.of(sz.x - (pad * 2), rowh - UI.scale(2)));
		g.chcolor();
	    }
	    Coord ic = ul.add(UI.scale(6), UI.scale(2));
	    if(e.btn != null) {
		Tex t = icon(e.btn, isz);
		if(t != null)
		    g.image(t, ic);
	    } else {
		HlIcons.draw(g, e.cmd.icon, ic.add(isz / 2, isz / 2), UI.scale(18), HlTheme.hot);
	    }
	    if(e.tname == null) {
		e.tname = HlTheme.body.render(e.cat ? (e.name + "  ›") : e.name, e.cat ? HlTheme.hot : HlTheme.text);
		e.tkind = HlTheme.small.render(e.kind, HlTheme.faint);
	    }
	    g.image(e.tname.tex(), ul.add(isz + UI.scale(14), (rowh - e.tname.sz().y) / 2 - UI.scale(1)));
	    g.aimage(e.tkind.tex(), ul.add(sz.x - (pad * 2) - UI.scale(8), rowh / 2), 1.0, 0.5);
	}
	if(shown.isEmpty()) {
	    Text t = HlTheme.body.render("No matches", HlTheme.faint);
	    g.image(t.tex(), lu.add(UI.scale(8), UI.scale(6)));
	    t.dispose();
	}
	if(dragging != null) {
	    final MenuGrid.PagButton d = dragging.btn;
	    ui.drawafter(new UI.AfterDraw() {
		    public void draw(GOut ag) {
			try {
			    GSprite ds = d.spr();
			    ds.draw(ag.reclip(ui.mc.sub(ds.sz().div(2)), ds.sz()));
			} catch(Loading l) {
			}
		    }
		});
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.propagate(this))
	    return(true);
	int i = rowat(ev.c);
	if((ev.b == 1) && (i >= 0)) {
	    pressed = shown.get(i);
	    pressc = ev.c;
	    sel = i;
	    grab = ui.grabmouse(this);
	    return(true);
	}
	if(ev.b == 3) {
	    back();
	    return(true);
	}
	return(checkhit(ev.c));
    }

    public void mousemove(MouseMoveEvent ev) {
	int i = rowat(ev.c);
	hover = (i >= 0) ? shown.get(i) : null;
	if((pressed != null) && (dragging == null) && (pressed.btn != null) && !pressed.cat && (ev.c.dist(pressc) > UI.scale(6)))
	    dragging = pressed;
	super.mousemove(ev);
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((ev.b == 1) && (grab != null)) {
	    grab.remove();
	    grab = null;
	    if(dragging != null) {
		DropTarget.dropthing(ui.root, ui.mc, dragging.btn.pag);
	    } else if((pressed != null) && (rowat(ev.c) >= 0) && (shown.get(rowat(ev.c)) == pressed)) {
		run(shown.indexOf(pressed));
	    }
	    pressed = null;
	    dragging = null;
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public boolean mousewheel(MouseWheelEvent ev) {
	sel = Utils.clip(sel + ev.a, 0, Math.max(0, shown.size() - 1));
	return(true);
    }

    public Object tooltip(Coord c, Widget prev) {
	int i = rowat(c);
	if(i < 0)
	    return(super.tooltip(c, prev));
	Entry e = shown.get(i);
	if(e.btn == null)
	    return(null);
	if(e != tte) {
	    try {
		java.awt.image.BufferedImage ti = e.btn.rendertt(true);
		if(ttt != null)
		    ttt.dispose();
		ttt = (ti == null) ? null : new TexI(ti);
		tte = e;
	    } catch(Loading l) {
		return(null);
	    }
	}
	return(ttt);
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
