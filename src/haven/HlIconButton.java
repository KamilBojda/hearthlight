package haven;

import java.util.function.Supplier;

/* A small square button with a line icon. */
public class HlIconButton extends Widget {
    public final String icon;
    public Runnable action;
    public Supplier<Boolean> on = () -> false;
    private boolean hover = false, press = false;

    public HlIconButton(int s, String icon, String tip, Runnable action) {
	super(Coord.of(s, s));
	this.icon = icon;
	this.action = action;
	settip(tip);
    }

    public HlIconButton on(Supplier<Boolean> on) {
	this.on = on;
	return(this);
    }

    public void draw(GOut g) {
	boolean o = on.get();
	HlDraw.panel(g, Coord.z, sz, press ? HlDraw.darker(HlTheme.bg, 0.2) : ((hover || o) ? HlDraw.lighter(HlTheme.bg, 0.18) : HlDraw.lighter(HlTheme.bg, 0.08)),
		     HlTheme.bg2, (hover || o) ? HlTheme.accent : HlTheme.edge, 4, false);
	HlIcons.draw(g, icon, sz.div(2).add(press ? 1 : 0, press ? 1 : 0), (int)(sz.x * 0.62), o ? HlTheme.hot : (hover ? HlTheme.hot : HlTheme.text));
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.b == 1) {
	    press = true;
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public boolean mouseup(MouseUpEvent ev) {
	if((ev.b == 1) && press) {
	    press = false;
	    if(ev.c.isect(Coord.z, sz) && (action != null))
		action.run();
	    return(true);
	}
	return(super.mouseup(ev));
    }

    public boolean mousehover(MouseHoverEvent ev, boolean on) {
	hover = on;
	return(super.mousehover(ev, on));
    }
}
