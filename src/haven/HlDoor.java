package haven;

/* Goes through the nearest doorway, as right-clicking it does: into or
 * out of a building, up or down its stairs, into or out of a cellar, down
 * a mine hole or up a mine ladder. Whichever is nearest is used, so one
 * key does for all of them. */
public class HlDoor {
    /* Houses are measured from their middle, which is a few tiles from
     * their door. */
    public static final double range = 6.0;	/* tiles */

    private static final String arch = "gfx/terobjs/arch/";
    private static final String[] houses = {"logcabin", "timberhouse", "stonestead", "stonemansion", "greathall"};
    private static final String[] ways = {"upstairs", "downstairs", "cellardoor", "cellarstairs"};
    private static final String[] mine = {"gfx/terobjs/minehole", "gfx/terobjs/ladder"};

    static boolean doorway(String nm) {
	if(nm == null)
	    return(false);
	for(String m : mine) {
	    if(nm.equals(m))
		return(true);
	}
	if(!nm.startsWith(arch))
	    return(false);
	String n = nm.substring(arch.length());
	/* the door inside a building, e.g. "logcabin-door" */
	if(n.endsWith("-door"))
	    return(true);
	for(String s : houses) {
	    if(n.equals(s))
		return(true);
	}
	for(String s : ways) {
	    if(n.equals(s))
		return(true);
	}
	return(false);
    }

    public static void run(GameUI gui) {
	for(Gob g : HlUtil.near(gui, range)) {
	    if(doorway(HlUtil.resname(g))) {
		HlUtil.rclick(gui, g, 0);
		return;
	    }
	}
	gui.error("No door, stairs, cellar or mine hole within " + (int)range + " tiles.");
    }
}
