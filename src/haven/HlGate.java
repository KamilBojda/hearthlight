package haven;


/* Opens or closes the nearest gate, as right-clicking it does (as
 * KamiClient's "Toggle closest gate"). Visitor gates are left out. */
public class HlGate {
    public static final double range = 3.0;	/* tiles */

    private static boolean gate(Gob g) {
	String nm = HlUtil.resname(g);
	return((nm != null) && nm.startsWith("gfx/terobjs/arch/") && nm.endsWith("gate"));
    }

    /* A visitor gate carries a visitor flag (gfx/terobjs/arch/visflag) as
     * an equipped overlay, made by game code, so it is read reflectively. */
    private static boolean visitor(Gob g) {
	synchronized(g.ols) {
	    for(Gob.Overlay ol : g.ols) {
		Sprite e = HlUtil.equipped(ol);
		if((e != null) && (e.res != null) && "gfx/terobjs/arch/visflag".equals(e.res.name))
		    return(true);
	    }
	}
	return(false);
    }

    public static void run(GameUI gui) {
	for(Gob g : HlUtil.near(gui, range)) {
	    if(gate(g) && !visitor(g)) {
		HlUtil.rclick(gui, g, 0);
		return;
	    }
	}
	gui.error("No gate within " + (int)range + " tiles.");
    }
}
