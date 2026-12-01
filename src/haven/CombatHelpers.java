package haven;

import java.util.*;

/* Helpers for the normal combat interface: going peaceful at once when a
 * fight starts (useful for taming), and starting a fight again with animals
 * that dropped out of it. */
public class CombatHelpers {
    public static volatile boolean autopeace = Utils.getprefb("combat-autopeace", false);
    public static volatile boolean reaggro = Utils.getprefb("combat-reaggro", false);

    public static void autopeace(boolean v) {
	autopeace = v;
	Utils.setprefb("combat-autopeace", v);
    }

    public static void reaggro(boolean v) {
	reaggro = v;
	Utils.setprefb("combat-reaggro", v);
    }

    /* Whether the object looks knocked out or dead. */
    private static boolean down(Gob g) {
	Drawable d = g.getattr(Drawable.class);
	if(d instanceof Composite) {
	    Composite c = (Composite)d;
	    return(c.hasPose("/knock") || c.hasPose("/dead") || c.hasPose("/waterdead"));
	}
	return(false);
    }

    private static final double reach = 200;	/* game units, about 18 tiles */

    private static class Step {
	final long id;
	int stage = 0;
	double t = 0;

	Step(long id) {
	    this.id = id;
	}
    }

    private static final Deque<Step> queue = new ArrayDeque<>();

    /* An animal left the fight: queue starting it again, if it is worth it. */
    public static void left(GameUI gui, long gobid) {
	if(!reaggro || (gui.map == null))
	    return;
	Gob g = gui.ui.sess.glob.oc.getgob(gobid);
	Gob pl = gui.map.player();
	if((g == null) || (pl == null) || down(g) || (g.rc.dist(pl.rc) > reach))
	    return;
	Drawable d = g.getattr(Drawable.class);
	try {
	    if((d == null) || (d.getres() == null) || !d.getres().name.contains("gfx/kritter/"))
		return;
	} catch(Loading l) {
	    return;
	}
	synchronized(queue) {
	    queue.add(new Step(gobid));
	}
    }

    private static Coord screen(GameUI gui, Coord2d p) {
	Coord3f sc = gui.map.screenxf(new Coord3f((float)p.x, (float)p.y, (float)gui.ui.sess.glob.map.getcz(p.x, p.y)));
	return((sc == null) ? Coord.z : Coord.of((int)sc.x, (int)sc.y));
    }

    /* Called every frame. One animal at a time: pick the attack action, click the animal, drop the cursor. */
    public static void tick(GameUI gui) {
	Step s;
	synchronized(queue) {
	    s = queue.peek();
	}
	if(s == null)
	    return;
	double now = Utils.rtime();
	Gob g = gui.ui.sess.glob.oc.getgob(s.id);
	Gob pl = (gui.map == null) ? null : gui.map.player();
	if((g == null) || (pl == null)) {
	    synchronized(queue) {queue.poll();}
	    return;
	}
	try {
	    if(s.stage == 0) {
		MenuGrid.Pagina atk = HlUtil.pagina(gui, "paginae/act/atk");
		if(atk == null) {
		    synchronized(queue) {queue.poll();}
		    return;
		}
		atk.button().use(new MenuGrid.Interaction());
		s.stage = 1;
		s.t = now;
	    } else if((s.stage == 1) && (now - s.t > 0.12)) {
		Coord2d rc = g.rc;
		gui.map.wdgmsg("click", screen(gui, rc), rc.floor(OCache.posres), 1, 0, 0, (int)g.id, rc.floor(OCache.posres), 0, -1);
		s.stage = 2;
		s.t = now;
	    } else if((s.stage == 2) && (now - s.t > 0.12)) {
		gui.map.wdgmsg("click", Coord.z, pl.rc.floor(OCache.posres), 3, 0);
		synchronized(queue) {queue.poll();}
	    }
	} catch(Loading l) {
	}
    }
}
