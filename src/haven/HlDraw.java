package haven;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/* Drawing helpers for the rustic style: rounded panels with a vertical
 * gradient, a thin metal border and a soft shadow, rendered once with
 * Java2D and cached as textures. */
public class HlDraw {
    /* A card: the standard Hearthlight panel with a shadow. */
    public static void card(GOut g, Coord ul, Coord sz) {
	panel(g, ul, sz, HlTheme.bg, HlTheme.bg2, HlTheme.edge, HlTheme.radius, true);
    }

    /* A flat inner panel without a shadow. */
    public static void inset(GOut g, Coord ul, Coord sz) {
	panel(g, ul, sz, HlTheme.bg, HlTheme.bg2, HlTheme.edge, HlTheme.radius, false);
    }

    private static final Map<String, Tex> cache = new HashMap<>();
    private static int cacherev = -1;

    private static String key(String kind, Coord sz, int rev, Color... cols) {
	StringBuilder b = new StringBuilder(kind).append(':').append(sz.x).append('x').append(sz.y).append(':').append(rev);
	for(Color c : cols)
	    b.append(':').append(c.getRGB());
	return(b.toString());
    }

    private static Tex get(String k, java.util.function.Supplier<BufferedImage> mk) {
	synchronized(cache) {
	    if(cache.size() > 300) {
		for(Tex t : cache.values())
		    t.dispose();
		cache.clear();
	    }
	    Tex ret = cache.get(k);
	    if(ret == null)
		cache.put(k, ret = new TexI(mk.get()));
	    return(ret);
	}
    }

    private static Graphics2D aa(BufferedImage img) {
	Graphics2D g = img.createGraphics();
	g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	return(g);
    }

    private static Color mix(Color a, Color b, double f) {
	return(new Color((int)(a.getRed() + ((b.getRed() - a.getRed()) * f)), (int)(a.getGreen() + ((b.getGreen() - a.getGreen()) * f)),
			 (int)(a.getBlue() + ((b.getBlue() - a.getBlue()) * f))));
    }

    public static Color lighter(Color c, double f) {
	return(mix(c, Color.WHITE, f));
    }

    public static Color darker(Color c, double f) {
	return(mix(c, Color.BLACK, f));
    }

    /* A rounded panel: top and bottom fill colors, a border color, and a
     * highlight line along the top edge. With a shadow, the image is
     * larger than the panel by the shadow margin on every side. */
    public static void panel(GOut g, Coord ul, Coord sz, Color top, Color bot, Color border, int radius, boolean shadow) {
	final int sm = shadow ? UI.scale(4) : 0;
	final int r = UI.scale(radius);
	final Coord isz = sz.add(sm * 2, sm * 2);
	Tex t = get(key("panel" + (shadow ? "s" : ""), sz, r, top, bot, border), () -> {
		BufferedImage img = TexI.mkbuf(isz);
		Graphics2D gr = aa(img);
		if(shadow) {
		    for(int i = sm; i >= 1; i--) {
			gr.setColor(new Color(0, 0, 0, 14 + ((sm - i) * 3)));
			gr.fill(new RoundRectangle2D.Double(sm - i, sm - i + 1, sz.x + (i * 2), sz.y + (i * 2), r + i, r + i));
		    }
		}
		RoundRectangle2D.Double rr = new RoundRectangle2D.Double(sm, sm, sz.x, sz.y, r * 2, r * 2);
		gr.setPaint(new GradientPaint(0, sm, top, 0, sm + sz.y, bot));
		gr.fill(rr);
		gr.setColor(lighter(top, 0.10));
		gr.setStroke(new BasicStroke(1f));
		gr.draw(new RoundRectangle2D.Double(sm + 1.5, sm + 1.5, sz.x - 3, sz.y - 3, Math.max(0, (r * 2) - 3), Math.max(0, (r * 2) - 3)));
		gr.setColor(border);
		gr.setStroke(new BasicStroke(Math.max(1f, UI.scale(1))));
		gr.draw(new RoundRectangle2D.Double(sm + 0.5, sm + 0.5, sz.x - 1, sz.y - 1, r * 2, r * 2));
		gr.dispose();
		return(img);
	    });
	g.image(t, ul.sub(sm, sm));
    }

    public static void panel(GOut g, Coord ul, Coord sz, Color col, Color border, int radius) {
	panel(g, ul, sz, lighter(col, 0.06), darker(col, 0.10), border, radius, false);
    }

    /* A sunken parchment field. */
    public static void field(GOut g, Coord ul, Coord sz, Color col, Color border, int radius) {
	final int r = UI.scale(radius);
	Tex t = get(key("field", sz, r, col, border), () -> fieldimg(sz, col, border, radius));
	g.image(t, ul);
    }

    /* The image of a sunken field, for textures made once (the game's own
     * code draws item slots with Inventory.invsq). */
    public static BufferedImage fieldimg(Coord sz, Color col, Color border, int radius) {
	final int r = UI.scale(radius);
	BufferedImage img = TexI.mkbuf(sz);
	Graphics2D gr = aa(img);
	RoundRectangle2D.Double rr = new RoundRectangle2D.Double(0, 0, sz.x, sz.y, r * 2, r * 2);
	gr.setPaint(new GradientPaint(0, 0, darker(col, 0.14), 0, Math.min(sz.y, UI.scale(5)), col));
	gr.fill(rr);
	gr.setColor(border);
	gr.setStroke(new BasicStroke(Math.max(1f, UI.scale(1))));
	gr.draw(new RoundRectangle2D.Double(0.5, 0.5, sz.x - 1, sz.y - 1, r * 2, r * 2));
	gr.dispose();
	return(img);
    }

    /* The image of a plain rounded panel, for widgets drawn into images. */
    public static BufferedImage panelimg(Coord sz, Color top, Color bot, Color border, int radius) {
	int r = UI.scale(radius);
	BufferedImage img = TexI.mkbuf(sz);
	Graphics2D gr = aa(img);
	gr.setPaint(new GradientPaint(0, 0, top, 0, sz.y, bot));
	gr.fill(new RoundRectangle2D.Double(0, 0, sz.x, sz.y, r * 2, r * 2));
	gr.setColor(lighter(top, 0.12));
	gr.setStroke(new BasicStroke(1f));
	gr.draw(new RoundRectangle2D.Double(1.5, 1.5, sz.x - 3, sz.y - 3, Math.max(0, (r * 2) - 3), Math.max(0, (r * 2) - 3)));
	gr.setColor(border);
	gr.setStroke(new BasicStroke(Math.max(1f, UI.scale(1))));
	gr.draw(new RoundRectangle2D.Double(0.5, 0.5, sz.x - 1, sz.y - 1, r * 2, r * 2));
	gr.dispose();
	return(img);
    }

    /* An item slot: a dark sunken square in the theme's colors. */
    public static void slot(GOut g, Coord ul, Coord sz) {
	field(g, ul, sz, HlTheme.slot, HlTheme.slotedge, 3);
    }

    /* A rounded outline, with a thin highlight inside, drawn over content. */
    public static void frame(GOut g, Coord ul, Coord sz, Color border, Color inner, int radius) {
	final int r = UI.scale(radius);
	Tex t = get(key("frame", sz, r, border, inner), () -> {
		BufferedImage img = TexI.mkbuf(sz);
		Graphics2D gr = aa(img);
		float w = Math.max(2f, UI.scale(2));
		gr.setColor(border);
		gr.setStroke(new BasicStroke(w));
		gr.draw(new RoundRectangle2D.Double(w / 2, w / 2, sz.x - w, sz.y - w, r * 2, r * 2));
		gr.setColor(inner);
		gr.setStroke(new BasicStroke(1f));
		gr.draw(new RoundRectangle2D.Double(w + 0.5, w + 0.5, sz.x - (w * 2) - 1, sz.y - (w * 2) - 1, Math.max(0, (r * 2) - (w * 2)), Math.max(0, (r * 2) - (w * 2))));
		gr.dispose();
		return(img);
	    });
	g.image(t, ul);
    }

    /* The box round the drawn pixels of an image (alpha above a little),
     * or null when it is empty: text images have room above and below. */
    public static Area inkbox(java.awt.image.BufferedImage img) {
	int x0 = img.getWidth(), y0 = img.getHeight(), x1 = -1, y1 = -1;
	for(int y = 0; y < img.getHeight(); y++) {
	    for(int x = 0; x < img.getWidth(); x++) {
		if(((img.getRGB(x, y) >>> 24) & 0xff) > 24) {
		    x0 = Math.min(x0, x); y0 = Math.min(y0, y);
		    x1 = Math.max(x1, x); y1 = Math.max(y1, y);
		}
	    }
	}
	return((x1 < 0) ? null : Area.sized(Coord.of(x0, y0), Coord.of(x1 - x0 + 1, y1 - y0 + 1)));
    }
}
