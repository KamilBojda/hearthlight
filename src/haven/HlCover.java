package haven;

import java.lang.reflect.Field;

/* Mine support coverage kept on: the game draws which tiles the mine
 * supports hold up when its own "mine-support display" action is on. This
 * presses that action for you when the setting and the game differ, and
 * remembers the setting between logins. When you press the game's action
 * yourself, the setting follows it. */
public class HlCover {
    public static volatile boolean on = Utils.getprefb("hl-mscover", false);
    private static Boolean applied = null;	/* what was last set, this session */
    private static Object sess = null;
    private static MenuGrid.Pagina pag = null;
    private static double last = 0;

    public static void on(boolean v) {
	on = v;
	Utils.setprefb("hl-mscover", v);
    }

    /* The game's action, a button made by its own code. */
    private static MenuGrid.Pagina find(GameUI gui) {
	if(gui.menu == null)
	    return(null);
	synchronized(gui.menu.paginae) {
	    for(MenuGrid.Pagina p : gui.menu.paginae) {
		try {
		    MenuGrid.PagButton b = p.button();
		    if((b != null) && b.getClass().getName().endsWith("mscover.ShowCover"))
			return(p);
		} catch(Loading l) {
		} catch(RuntimeException e) {
		}
	    }
	}
	return(null);
    }

    private static Boolean shown(MenuGrid.PagButton b) {
	try {
	    Field f = b.getClass().getField("show");
	    return(f.getBoolean(null));
	} catch(ReflectiveOperationException | RuntimeException e) {
	    return(null);
	}
    }

    public static void tick(GameUI gui) {
	double now = Utils.rtime();
	if(now - last < 1.0)
	    return;
	last = now;
	if(gui.ui.sess != sess) {
	    sess = gui.ui.sess;
	    applied = null;
	    pag = null;
	}
	if(pag == null) {
	    if(!on)
		return;	/* nothing to keep on: no need to look for it */
	    pag = find(gui);
	    if(pag == null)
		return;
	}
	MenuGrid.PagButton b;
	try {
	    b = pag.button();
	} catch(Loading l) {
	    return;
	}
	Boolean st = shown(b);
	if(st == null)
	    return;
	if((applied != null) && (st != applied)) {
	    /* pressed in the game's own menu: follow it */
	    on(st);
	    applied = st;
	} else if(st != on) {
	    b.use(new MenuGrid.Interaction(1, 0));
	    applied = on;
	} else {
	    applied = st;
	}
    }
}
