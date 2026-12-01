package haven;

import java.awt.Color;

/* The colors, fonts and sizes of the Hearthlight interface: charred wood
 * panels, amber and brass accents, light warm text. */
public class HlTheme {
    public static final Color bg = new Color(48, 34, 25, 236);
    public static final Color bg2 = new Color(34, 24, 18, 236);
    public static final Color edge = new Color(120, 82, 30);
    public static final Color accent = new Color(239, 159, 39);
    public static final Color hot = new Color(250, 199, 117);
    public static final Color text = new Color(241, 236, 226);
    public static final Color dim = new Color(180, 170, 155);
    public static final Color faint = new Color(120, 110, 98);
    public static final Color slot = new Color(22, 15, 11);
    public static final Color slotedge = new Color(88, 56, 20);
    public static final Color field = new Color(24, 17, 12);
    public static final Color danger = new Color(196, 64, 48);
    public static final int radius = 6;

    public static final Text.Foundry body = new Text.Foundry(Text.dfont, 12).aa(true);
    public static final Text.Foundry small = new Text.Foundry(Text.dfont, 11).aa(true);
    public static final Text.Foundry bold = new Text.Foundry(Text.dfont.deriveFont(java.awt.Font.BOLD), 12).aa(true);
    public static final Text.Foundry label = new Text.Foundry(Text.dfont.deriveFont(java.awt.Font.BOLD), 11).aa(true);
    public static final Text.Foundry title = new Text.Foundry(Text.dfont.deriveFont(java.awt.Font.BOLD), 13).aa(true);

    /* Gaps used around the screen edges and between cards. */
    public static final int marg = UI.scale(8), gap = UI.scale(6), pad = UI.scale(8);

    public static Color alpha(Color c, int a) {
	return(new Color(c.getRed(), c.getGreen(), c.getBlue(), a));
    }
}
