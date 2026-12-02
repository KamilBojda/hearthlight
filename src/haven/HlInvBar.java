package haven;

import java.awt.event.KeyEvent;

/* The bar under an inventory: a search field that dims the items that do
 * not match, and a button that sorts the items. */
public class HlInvBar extends Widget {
    public final Inventory inv;
    private final TextEntry field;
    private final HlIconButton sort, stack, listb;
    private final int h = UI.scale(24), gap = UI.scale(4);

    public HlInvBar(Inventory inv) {
	super(Coord.z);
	this.inv = inv;
	field = add(new TextEntry(UI.scale(80), "") {
		protected void changed() {
		    super.changed();
		    HlInvBar.this.inv.filter = text().trim().toLowerCase();
		}

		public boolean keydown(KeyDownEvent ev) {
		    if(ev.code == KeyEvent.VK_ESCAPE) {
			settext("");
			HlInvBar.this.inv.filter = "";
			GameUI gui = getparent(GameUI.class);
			if((gui != null) && (gui.map != null))
			    gui.setfocus(gui.map);
			return(true);
		    }
		    return(super.keydown(ev));
		}
	    }, Coord.z);
	sort = add(new HlIconButton(h, "sort", "Sort by name (click again to stop)", inv::sort), Coord.z);
	sort.on(inv::sorting);
	stack = add(new HlIconButton(h, "stack", "Stack loose items of a kind (click again to stop)", inv::stackall), Coord.z);
	stack.on(inv::stacking);
	listb = add(new HlIconButton(h, "list", "Show the list of what this holds", inv::togglelist), Coord.z);
	listb.on(() -> inv.list != null);
	fit();
    }

    /* Match the width of the inventory. */
    public void fit() {
	/* Under the inventory, and under its list too when it is shown. */
	int w = Math.max(inv.sz.x + ((inv.list != null) ? (UI.scale(6) + HlInvList.width) : 0), UI.scale(150));
	field.resize(w - (h * 3) - (gap * 3), h);
	field.c = Coord.z;
	listb.c = Coord.of(w - (h * 3) - (gap * 2), 0);
	stack.c = Coord.of(w - (h * 2) - gap, 0);
	sort.c = Coord.of(w - h, 0);
	resize(Coord.of(w, h));
    }

    public void draw(GOut g) {
	super.draw(g);
	if(field.text().isEmpty() && !field.hasfocus) {
	    Text t = HlTheme.small.render("Search", HlTheme.faint);
	    HlIcons.draw(g, "search", Coord.of(UI.scale(12), h / 2), UI.scale(12), HlTheme.faint);
	    g.image(t.tex(), Coord.of(UI.scale(22), (h - t.sz().y) / 2));
	    t.dispose();
	}
    }
}
