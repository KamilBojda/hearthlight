package haven;

import java.util.*;
import java.util.function.Supplier;

/* The vertical bar of icons on the left that opens the drawers. */
public class HlRail extends Widget {
    public static class Item {
	public final String icon, tip;
	public final Supplier<Boolean> on;
	public final Runnable click;

	public Item(String icon, String tip, Supplier<Boolean> on, Runnable click) {
	    this.icon = icon; this.tip = tip; this.on = on; this.click = click;
	}
    }

    private static final int cell = UI.scale(38), pad = UI.scale(4);
    private final List<Item> items;
    private Item hover = null;

    public HlRail(List<Item> items) {
	super(Coord.of(cell + (pad * 2), (cell * items.size()) + (pad * 2)));
	this.items = items;
    }

    private Item at(Coord c) {
	if(!c.isect(Coord.of(pad, pad), Coord.of(cell, cell * items.size())))
	    return(null);
	return(items.get((c.y - pad) / cell));
    }

    public void draw(GOut g) {
	HlDraw.card(g, Coord.z, sz);
	for(int i = 0; i < items.size(); i++) {
	    Item it = items.get(i);
	    Coord ul = Coord.of(pad, pad + (i * cell));
	    boolean on = it.on.get();
	    if(on) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 46));
		g.frect(ul.add(UI.scale(3), UI.scale(3)), Coord.of(cell - UI.scale(6), cell - UI.scale(6)));
		g.chcolor(HlTheme.accent);
		g.frect(Coord.of(0, ul.y + UI.scale(8)), Coord.of(UI.scale(2), cell - UI.scale(16)));
		g.chcolor();
	    } else if(it == hover) {
		g.chcolor(255, 255, 255, 16);
		g.frect(ul.add(UI.scale(3), UI.scale(3)), Coord.of(cell - UI.scale(6), cell - UI.scale(6)));
		g.chcolor();
	    }
	    HlIcons.draw(g, it.icon, ul.add(cell / 2, cell / 2), UI.scale(22), on ? HlTheme.hot : ((it == hover) ? HlTheme.text : HlTheme.dim));
	}
    }

    public boolean mousedown(MouseDownEvent ev) {
	Item it = at(ev.c);
	if((ev.b == 1) && (it != null)) {
	    it.click.run();
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	hover = at(ev.c);
	super.mousemove(ev);
    }

    public boolean mousehover(MouseHoverEvent ev, boolean on) {
	if(!on)
	    hover = null;
	return(super.mousehover(ev, on));
    }

    public Object tooltip(Coord c, Widget prev) {
	Item it = at(c);
	return((it == null) ? super.tooltip(c, prev) : it.tip);
    }

    public boolean checkhit(Coord c) {
	return(c.isect(Coord.z, sz));
    }
}
