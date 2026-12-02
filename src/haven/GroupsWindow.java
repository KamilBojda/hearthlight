package haven;

import java.awt.Color;
import java.util.*;

/* Shows which kinds of items count for which ingredient; a kind can be taken out. */
public class GroupsWindow extends Window {
    private static GroupsWindow inst = null;
    private List<Row> rows = new ArrayList<>();
    private int seen = -1;

    private static class Row {
	final RecipeBook.Group g;
	final String item, itemname;

	Row(RecipeBook.Group g, String item, String itemname) {
	    this.g = g;
	    this.item = item;
	    this.itemname = itemname;
	}
    }

    private class RowList extends SListBox<Row, Widget> {
	RowList(Coord sz) {
	    super(sz, UI.scale(24));
	}

	protected List<Row> items() {return(rows);}

	protected Widget makeitem(Row r, int idx, Coord sz) {
	    return(new Widget(sz) {
		    final Text t = Text.render((r.item == null) ? r.g.name : ("  " + r.itemname),
					       (r.item == null) ? HlTheme.hot : HlTheme.text);

		    {
			if(r.item != null) {
			    add(new Button(UI.scale(22), "x", () -> {
					RecipeBook.removealias(r.g.res, r.item);
					refresh();
				    }), sz.x - UI.scale(26), UI.scale(1)).settip("Stop counting this item for the ingredient");
			}
		    }

		    public void draw(GOut g) {
			g.image(t.tex(), Coord.of(UI.scale(4), (sz.y - t.sz().y) / 2));
			super.draw(g);
		    }

		    public boolean mousedown(MouseDownEvent ev) {
			return(ev.propagate(this) || super.mousedown(ev));
		    }
		});
	}
    }

    private GroupsWindow() {
	super(Coord.z, "Ingredient groups", true);
	Widget prev = add(new Label("Items that count for an ingredient (learned from the crafting"), 0, 0);
	prev = add(new Label("panel, or chosen by clicking an ingredient in the recipe book):"), prev.pos("bl"));
	add(new RowList(UI.scale(330, 260)), prev.pos("bl").adds(0, 4));
	pack();
	refresh();
    }

    private void refresh() {
	List<Row> out = new ArrayList<>();
	for(RecipeBook.Group g : RecipeBook.groups()) {
	    out.add(new Row(g, null, null));
	    for(Map.Entry<String, String> e : g.members.entrySet())
		out.add(new Row(g, e.getKey(), e.getValue()));
	}
	rows = out;
	seen = RecipeBook.rev;
    }

    public void tick(double dt) {
	super.tick(dt);
	if(seen != RecipeBook.rev)
	    refresh();
    }

    public static void toggle(GameUI gui) {
	if((inst == null) || (inst.parent == null)) {
	    inst = gui.add(new GroupsWindow(), Utils.getprefc("wndc-groups", new Coord(UI.scale(200), UI.scale(150))));
	    inst.reqclose(() -> {Utils.setprefc("wndc-groups", inst.c); inst.hide();});
	    inst.raise();
	    return;
	}
	if(inst.visible()) {
	    Utils.setprefc("wndc-groups", inst.c);
	    inst.hide();
	} else {
	    inst.show();
	    inst.raise();
	}
    }
}
