package haven;

/* Client options that do not belong to one tool. */
public class HlOpts {
    /* Game seconds per real second. */
    public static final double SERVER_RATIO = 3.29;

    /* Hide the decorative objects that the tiles scatter over the ground
     * (grass tufts, flowers, small stones); they have no function. */
    public static volatile boolean hideflavor = Utils.getprefb("ui-hideflavor", false);

    public static void hideflavor(boolean val) {
	hideflavor = val;
	Utils.setprefb("ui-hideflavor", val);
    }

    /* Curiosities: times in real time, the time left, the time left on the
     * icon, and learning points per hour and weight. */
    public static volatile boolean realcurio = Utils.getprefb("ui-realcurio", false);
    public static volatile boolean curiorem = Utils.getprefb("ui-curiorem", true);
    public static volatile boolean curiometer = Utils.getprefb("ui-curiometer", true);
    public static volatile boolean curiolph = Utils.getprefb("ui-curiolph", true);
    /* Bumped when one of them changes, so that open tooltips are made again. */
    public static volatile int curiorev = 0;

    public static void realcurio(boolean v) {realcurio = v; Utils.setprefb("ui-realcurio", v); curiorev++;}
    public static void curiorem(boolean v) {curiorem = v; Utils.setprefb("ui-curiorem", v); curiorev++;}
    public static void curiometer(boolean v) {curiometer = v; Utils.setprefb("ui-curiometer", v); curiorev++;}
    public static void curiolph(boolean v) {curiolph = v; Utils.setprefb("ui-curiolph", v); curiorev++;}

    /* Lock the study: curiosities cannot be taken out of it (#58). */
    public static volatile boolean studylock = Utils.getprefb("hl-studylock", false);
    public static void studylock(boolean v) {studylock = v; Utils.setprefb("hl-studylock", v);}

    /* Items with a progress meter outside the study (pickling, drying,
     * smelting...) show the percentage instead of the circle, as
     * KamiClient does. */
    public static volatile boolean progpct = Utils.getprefb("hl-progpct", true);
    public static void progpct(boolean v) {progpct = v; Utils.setprefb("hl-progpct", v);}

    /* Ore in smelters and bars in the finery forge show the time left
     * (the smelting times are known: 55 min, 41.25 well mined, 9 bars). */
    public static volatile boolean smelttime = Utils.getprefb("hl-smelttime", true);
    public static void smelttime(boolean v) {smelttime = v; Utils.setprefb("hl-smelttime", v);}

    /* Invert the camera's turning and tilting when dragging with the middle
     * mouse button. */
    public static volatile boolean camflipx = Utils.getprefb("hl-camflipx", false);
    public static volatile boolean camflipy = Utils.getprefb("hl-camflipy", false);

    public static void camflipx(boolean v) {camflipx = v; Utils.setprefb("hl-camflipx", v);}
    public static void camflipy(boolean v) {camflipy = v; Utils.setprefb("hl-camflipy", v);}

    /* The action menu grid in the bottom-right corner, and the card that
     * shows which category of the action menu its hotkeys are in. */
    public static volatile boolean showgrid = Utils.getprefb("hl-showgrid", false);
    public static volatile boolean menupath = Utils.getprefb("hl-menupath", true);

    public static void showgrid(boolean v) {showgrid = v; Utils.setprefb("hl-showgrid", v);}
    public static void menupath(boolean v) {menupath = v; Utils.setprefb("hl-menupath", v);}

    /* Equipment slots on the action bar besides the hands. */
    public static volatile boolean barpouches = Utils.getprefb("hl-barpouches", false);
    public static volatile boolean barbelt = Utils.getprefb("hl-barbelt", false);

    /* The floating hotbars: one with the keys F1 to F12, one without keys. */
    public static volatile boolean fbarkeys = Utils.getprefb("hl-fbarkeys", false);
    public static volatile boolean fbarplain = Utils.getprefb("hl-fbarplain", false);

    public static void fbarkeys(boolean v) {fbarkeys = v; Utils.setprefb("hl-fbarkeys", v);}
    public static void fbarplain(boolean v) {fbarplain = v; Utils.setprefb("hl-fbarplain", v);}
    /* Chat: "[Me]" before your own lines, and the time before every line. */
    public static volatile boolean chatme = Utils.getprefb("hl-chatme", true);
    public static void chatme(boolean v) {chatme = v; Utils.setprefb("hl-chatme", v);}
    public static volatile boolean chattime = Utils.getprefb("hl-chattime", false);
    public static void chattime(boolean v) {chattime = v; Utils.setprefb("hl-chattime", v);}

    /* Flat terrain: the ground drawn level (cliffs as low walls). The map
     * is built anew when it changes (flatrev). */
    public static volatile boolean flatterrain = Utils.getprefb("hl-flatterrain", false);
    public static volatile int flatrev = 0;
    public static void flatterrain(boolean v) {flatterrain = v; Utils.setprefb("hl-flatterrain", v); flatrev++;}

    /* Items held on the cursor are dropped on the ground only with Ctrl;
     * a plain click walks. */
    public static volatile boolean dropprot = Utils.getprefb("hl-dropprot", false);
    public static void dropprot(boolean v) {dropprot = v; Utils.setprefb("hl-dropprot", v);}

    /* The flower menu as a numbered list at the cursor. */
    public static volatile boolean flowerlist = Utils.getprefb("hl-flowerlist", false);
    public static void flowerlist(boolean v) {flowerlist = v; Utils.setprefb("hl-flowerlist", v);}

    /* Ctrl+right-click: a menu with only one option is chosen at once (#62). */
    public static volatile boolean ctrlpick = Utils.getprefb("hl-ctrlpick", true);
    public static void ctrlpick(boolean v) {ctrlpick = v; Utils.setprefb("hl-ctrlpick", v);}

    /* Locked floating hotbars can be neither dragged nor turned. */
    public static volatile boolean fbarlock = Utils.getprefb("hl-fbarlock", false);
    public static void fbarlock(boolean v) {fbarlock = v; Utils.setprefb("hl-fbarlock", v);}

    /* The speed set when logging in (0 crawl to 3 sprint, clipped to what
     * the character may use), or -1 for the game's own choice. */
    public static final String[] speednames = {"Crawl", "Walk", "Run", "Sprint"};
    public static volatile int defspeed = Utils.getprefi("hl-defspeed", -1);
    public static void defspeed(int v) {defspeed = Utils.clip(v, -1, 3); Utils.setprefi("hl-defspeed", defspeed);}
    public static String defspeedname() {return((defspeed < 0) ? "Game's choice" : speednames[defspeed]);}

    public static void barpouches(boolean v) {barpouches = v; Utils.setprefb("hl-barpouches", v);}
    public static void barbelt(boolean v) {barbelt = v; Utils.setprefb("hl-barbelt", v);}

    /* Combat openings as blocks of colour with their strength. */
    public static volatile boolean simpleopenings = Utils.getprefb("hl-simpleopenings", true);

    public static void simpleopenings(boolean v) {simpleopenings = v; Utils.setprefb("hl-simpleopenings", v);}

    /* The search, list and sort buttons also on containers with
     * few slots (stations such as drying frames or fireplaces). */
    public static volatile boolean smallinvbar = Utils.getprefb("hl-smallinvbar", false);

    public static void smallinvbar(boolean v) {smallinvbar = v; Utils.setprefb("hl-smallinvbar", v);}

    /* Show the full tooltip at once instead of after a moment. */
    public static volatile boolean fulltt = Utils.getprefb("ui-fulltt", true);

    public static void fulltt(boolean val) {
	fulltt = val;
	Utils.setprefb("ui-fulltt", val);
    }

    public static double ttdelay(double normal) {
	return(fulltt ? 0.0 : normal);
    }

    /* Leave the "how to stack" help out of the tooltips of stacks. */
    public static volatile boolean hidestackhelp = Utils.getprefb("ui-hidestackhelp", true);

    public static void hidestackhelp(boolean val) {
	hidestackhelp = val;
	Utils.setprefb("ui-hidestackhelp", val);
    }

    /* Experimental features: unfinished, off unless turned on in Options ->
     * Experimental features. */

    /* The recipe book: recipes planned in quantities, the ingredients they
     * need, ingredient groups, and crafting the whole book. */
    public static volatile boolean expbook = Utils.getprefb("hl-exp-recipebook", false);

    public static void expbook(boolean v) {expbook = v; Utils.setprefb("hl-exp-recipebook", v);}
}
