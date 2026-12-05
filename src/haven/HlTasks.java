package haven;

import java.awt.Color;

/* The running automation. Only one runs at a time, since they share the
 * hand and the character; Esc stops it, and a small card above the action
 * bar says what it is doing. */
public class HlTasks {
    private static String name = null, status = "";
    private static Runnable canceller = null;

    /* Start a task; false (with a message) if one is running already, also
     * one of the same name (stacking or sorting in another inventory). */
    public static synchronized boolean begin(GameUI gui, String nm, Runnable cancel) {
	if(name != null) {
	    gui.error(name + " is running; press Esc to stop it first.");
	    return(false);
	}
	name = nm;
	status = "";
	canceller = cancel;
	return(true);
    }

    public static synchronized void status(String st) {
	status = (st == null) ? "" : st;
    }

    public static synchronized void end(String nm) {
	if((name != null) && name.equals(nm)) {
	    name = null;
	    status = "";
	    canceller = null;
	}
    }

    public static synchronized String running() {
	return(name);
    }

    public static synchronized String line() {
	if(name == null)
	    return(null);
	return(status.isEmpty() ? name : (name + " — " + status));
    }

    /* Esc: stop the running task. */
    public static boolean cancel() {
	Runnable c;
	synchronized(HlTasks.class) {
	    c = canceller;
	}
	if(c == null)
	    return(false);
	c.run();
	return(true);
    }

    /* The card above the action bar. */
    public static class Card extends Widget {
	private String lline = null;
	private Text tx, hint;

	public Card() {
	    super(Coord.z);
	    hint = HlTheme.small.render("Esc stops", HlTheme.faint);
	}

	public void tick(double dt) {
	    super.tick(dt);
	    String l = line();
	    if(!java.util.Objects.equals(l, lline)) {
		lline = l;
		if(l == null) {
		    tx = null;
		    resize(Coord.z);
		} else {
		    tx = HlTheme.bold.render(l, HlTheme.text);
		    resize(Coord.of(tx.sz().x + hint.sz().x + UI.scale(48), UI.scale(26)));
		}
	    }
	}

	public void draw(GOut g) {
	    if(tx == null)
		return;
	    HlDraw.card(g, Coord.z, sz);
	    double ph = (Utils.rtime() % 1.2) / 1.2;
	    g.chcolor(HlTheme.alpha(HlTheme.accent, (int)(150 + (100 * Math.sin(ph * Math.PI * 2)))));
	    g.fellipse(Coord.of(UI.scale(14), sz.y / 2), UI.scale(4, 4));
	    g.chcolor();
	    g.image(tx.tex(), Coord.of(UI.scale(26), (sz.y - tx.sz().y) / 2));
	    g.image(hint.tex(), Coord.of(sz.x - hint.sz().x - UI.scale(10), (sz.y - hint.sz().y) / 2));
	}

	public boolean checkhit(Coord c) {
	    return(false);
	}
    }
}
