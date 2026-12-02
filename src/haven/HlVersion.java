package haven;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;

/* The Hearthlight version the jar was built as (written by the build into
 * /hearthlight-version, kept out of the buildinfo the game sends to the
 * server), and its release channel:
 *   0.2.0           stable
 *   0.2.0-rc.1      release candidate
 *   0.2.0-test.7    test build
 *   0.2.0-dev+rev   built locally */
public class HlVersion {
    public static final String version;
    static {
	String v = null;
	try(InputStream in = HlVersion.class.getResourceAsStream("/hearthlight-version")) {
	    if(in != null)
		v = new String(Utils.readall(in), "UTF-8").trim();
	} catch(IOException e) {
	}
	version = ((v == null) || v.isEmpty()) ? "dev" : v;
    }

    public static String channel() {
	if(version.contains("-test"))
	    return("test");
	if(version.contains("-rc"))
	    return("rc");
	if(version.contains("dev"))
	    return("dev");
	return("stable");
    }

    private static Tex tex = null;

    /* "Hearthlight 0.2.0-test.7" with a coloured badge for the channel
     * (TEST red, RC amber, DEV grey; none for a stable release). */
    public static Tex tex() {
	if(tex == null) {
	    Text t = HlTheme.body.render("Hearthlight " + version, HlTheme.dim);
	    String ch = channel();
	    if(ch.equals("stable")) {
		tex = t.tex();
	    } else {
		Color bc = ch.equals("test") ? new Color(196, 64, 48) : ch.equals("rc") ? new Color(214, 150, 40) : new Color(110, 100, 90);
		Text b = HlTheme.label.render(ch.toUpperCase(), Color.WHITE);
		int px = UI.scale(5), py = UI.scale(1), gap = UI.scale(6);
		int bw = b.sz().x + (px * 2), bh = b.sz().y + (py * 2);
		int h = Math.max(bh, t.sz().y);
		BufferedImage img = TexI.mkbuf(Coord.of(bw + gap + t.sz().x, h));
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(bc);
		g.fillRoundRect(0, (h - bh) / 2, bw, bh, UI.scale(6), UI.scale(6));
		g.drawImage(b.img, px, ((h - bh) / 2) + py, null);
		g.drawImage(t.img, bw + gap, (h - t.sz().y) / 2, null);
		g.dispose();
		tex = new TexI(img);
	    }
	}
	return(tex);
    }
}
