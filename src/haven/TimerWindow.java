package haven;

import java.awt.Color;
import java.util.*;

/* The list of timers, with start/stop and delete for each, and a button to add one. */
public class TimerWindow extends Window {
    private static TimerWindow inst = null;
    private final GameUI gui;
    private List<Timers.Timer> shown = new ArrayList<>();
    private int seen = -1;

    private class TList extends SListBox<Timers.Timer, Widget> {
	TList(Coord sz) {
	    super(sz, UI.scale(30));
	}

	protected List<Timers.Timer> items() {return(shown);}

	protected Widget makeitem(Timers.Timer t, int idx, Coord sz) {
	    return(new Row(t, sz));
	}
    }

    private class Row extends Widget {
	final Timers.Timer t;
	final Text nt;
	Text tt = null;
	String last = null;
	final Button toggle;

	Row(Timers.Timer t, Coord sz) {
	    super(sz);
	    this.t = t;
	    this.nt = Text.render(t.name, Color.WHITE);
	    int bw = UI.scale(54);
	    add(new Button(bw, "delete", false, () -> {Timers.remove(t); refresh();}), sz.x - bw - UI.scale(4), UI.scale(4));
	    toggle = add(new Button(bw, "start", false, () -> {
			if(t.running())
			    Timers.stop(t);
			else
			    Timers.start(t, gui.ui.sess.glob);
		    }), sz.x - (bw * 2) - UI.scale(8), UI.scale(4));
	}

	public void draw(GOut g) {
	    g.chcolor(255, 255, 255, 18);
	    g.frect(Coord.z, sz);
	    g.chcolor();
	    int nw = Math.max(0, toggle.c.x - UI.scale(8));
	    g.reclip(Coord.of(UI.scale(4), 0), Coord.of(nw, sz.y)).image(nt.tex(), Coord.of(0, UI.scale(2)));
	    String s = t.text() + (t.running() ? "" : "  (stopped)");
	    if(!s.equals(last)) {
		last = s;
		tt = Text.render(s, t.running() ? new Color(160, 255, 160) : new Color(190, 190, 190));
		toggle.change(t.running() ? "stop" : "start");
	    }
	    g.image(tt.tex(), Coord.of(UI.scale(4), sz.y - tt.sz().y - UI.scale(2)));
	    super.draw(g);
	}

	public boolean mousedown(MouseDownEvent ev) {
	    return(ev.propagate(this) || super.mousedown(ev));
	}
    }

    private TimerWindow(GameUI gui) {
	super(Coord.z, "Timers");
	this.gui = gui;
	Widget list = add(new TList(UI.scale(330, 220)), 0, 0);
	add(new Button(UI.scale(110), "Add timer", () -> TimerAdd.open(gui)), list.pos("bl").adds(0, 6));
	pack();
	refresh();
    }

    private void refresh() {
	shown = Timers.all();
	seen = Timers.rev;
    }

    public void tick(double dt) {
	super.tick(dt);
	if(seen != Timers.rev)
	    refresh();
    }

    public static void toggle(GameUI gui) {
	if((inst == null) || (inst.parent == null)) {
	    inst = gui.add(new TimerWindow(gui), Utils.getprefc("wndc-timers", new Coord(UI.scale(250), UI.scale(100))));
	    inst.reqclose(() -> {Utils.setprefc("wndc-timers", inst.c); inst.hide();});
	    inst.raise();
	    return;
	}
	if(inst.visible()) {
	    Utils.setprefc("wndc-timers", inst.c);
	    inst.hide();
	} else {
	    inst.show();
	    inst.raise();
	}
    }

    /* The small window for naming a new timer and giving its length. */
    private static class TimerAdd extends Window {
	private final TextEntry name, hours, minutes, seconds;

	TimerAdd(GameUI gui) {
	    super(Coord.z, "Add timer", true);
	    name = add(new TextEntry(UI.scale(190), "timer"), 0, 0);
	    add(new Label("hours"), UI.scale(0, 28));
	    add(new Label("min"), UI.scale(65, 28));
	    add(new Label("sec"), UI.scale(130, 28));
	    int w = UI.scale(55);
	    hours = add(new TextEntry(w, "0"), UI.scale(0, 46));
	    minutes = add(new TextEntry(w, "0"), UI.scale(65, 46));
	    seconds = add(new TextEntry(w, "0"), UI.scale(130, 46));
	    add(new Button(UI.scale(100), "Add", () -> {
		    long t = num(seconds) + (num(minutes) * 60) + (num(hours) * 3600);
		    if(t <= 0) {
			gui.error("Give the timer a length.");
			return;
		    }
		    Timers.add(name.text().trim().isEmpty() ? "timer" : name.text().trim(), t);
		    reqdestroy();
		}), UI.scale(0, 76));
	    pack();
	}

	private static long num(TextEntry e) {
	    try {
		return(Math.max(0, Long.parseLong(e.text().trim())));
	    } catch(NumberFormatException x) {
		return(0);
	    }
	}

	public void wdgmsg(Widget sender, String msg, Object... args) {
	    if((sender == this) && msg.equals("close")) {
		reqdestroy();
		return;
	    }
	    super.wdgmsg(sender, msg, args);
	}

	static void open(GameUI gui) {
	    TimerAdd w = gui.add(new TimerAdd(gui), new Coord(UI.scale(300), UI.scale(160)));
	    w.raise();
	    gui.setfocus(w.name);
	}
    }
}
