package haven;

/* Client options that do not belong to one tool. */
public class HlOpts {
    /* Hide the decorative objects that the tiles scatter over the ground
     * (grass tufts, flowers, small stones); they have no function. */
    public static volatile boolean hideflavor = Utils.getprefb("ui-hideflavor", false);

    public static void hideflavor(boolean val) {
	hideflavor = val;
	Utils.setprefb("ui-hideflavor", val);
    }
}
