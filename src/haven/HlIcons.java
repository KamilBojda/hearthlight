package haven;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/* Minimalistic line icons drawn with Java2D at any size, in the colors
 * of the current theme. Each icon is painted in a unit square. */
public class HlIcons {
    private static final Map<String, Tex> cache = new HashMap<>();

    /* Draw the named icon centered at c with the given size. */
    public static void draw(GOut g, String name, Coord c, int size, Color col) {
	String key = name + ":" + size + ":" + col.getRGB();
	Tex t;
	synchronized(cache) {
	    if(cache.size() > 200) {
		for(Tex o : cache.values())
		    o.dispose();
		cache.clear();
	    }
	    t = cache.get(key);
	    if(t == null)
		cache.put(key, t = new TexI(image(name, size, col)));
	}
	g.image(t, c.sub(size / 2, size / 2));
    }

    private static Path2D.Double poly(double... p) {
	Path2D.Double ret = new Path2D.Double();
	ret.moveTo(p[0], p[1]);
	for(int i = 2; i < p.length; i += 2)
	    ret.lineTo(p[i], p[i + 1]);
	return(ret);
    }

    public static BufferedImage image(String name, int s, Color col) {
	BufferedImage img = TexI.mkbuf(Coord.of(s, s));
	Graphics2D g = img.createGraphics();
	g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	g.scale(s, s);
	g.setColor(col);
	g.setStroke(new BasicStroke(0.075f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
	switch(name) {
	case "inv": {	/* a satchel */
	    g.draw(new RoundRectangle2D.Double(0.16, 0.34, 0.68, 0.50, 0.14, 0.14));
	    g.draw(new Arc2D.Double(0.32, 0.12, 0.36, 0.40, 0, 180, Arc2D.OPEN));
	    g.draw(new Line2D.Double(0.16, 0.52, 0.84, 0.52));
	    g.fill(new Ellipse2D.Double(0.45, 0.48, 0.10, 0.10));
	    break;
	}
	case "equ": {	/* a tunic */
	    g.draw(poly(0.36, 0.14, 0.14, 0.28, 0.22, 0.46, 0.30, 0.40, 0.30, 0.86, 0.70, 0.86, 0.70, 0.40, 0.78, 0.46, 0.86, 0.28, 0.64, 0.14));
	    g.draw(new Arc2D.Double(0.36, 0.06, 0.28, 0.22, 180, 180, Arc2D.OPEN));
	    break;
	}
	case "chr": {	/* a person */
	    g.draw(new Ellipse2D.Double(0.35, 0.14, 0.30, 0.30));
	    g.draw(new Arc2D.Double(0.18, 0.52, 0.64, 0.64, 0, 180, Arc2D.OPEN));
	    break;
	}
	case "bud": {	/* two people */
	    g.draw(new Ellipse2D.Double(0.20, 0.20, 0.24, 0.24));
	    g.draw(new Arc2D.Double(0.08, 0.52, 0.48, 0.46, 0, 180, Arc2D.OPEN));
	    g.draw(new Ellipse2D.Double(0.56, 0.26, 0.20, 0.20));
	    g.draw(new Arc2D.Double(0.50, 0.56, 0.42, 0.40, 0, 180, Arc2D.OPEN));
	    break;
	}
	case "opt": {	/* a gear */
	    Path2D.Double p = new Path2D.Double();
	    double ro = 0.36, ri = 0.27;
	    for(int k = 0; k < 8; k++) {
		double a0 = k * Math.PI / 4;
		double[][] pts = {{a0 - 0.24, ri}, {a0 - 0.15, ro}, {a0 + 0.15, ro}, {a0 + 0.24, ri}};
		for(double[] q : pts) {
		    double x = 0.5 + (Math.cos(q[0]) * q[1]), y = 0.5 + (Math.sin(q[0]) * q[1]);
		    if(p.getCurrentPoint() == null) p.moveTo(x, y); else p.lineTo(x, y);
		}
	    }
	    p.closePath();
	    g.draw(p);
	    g.draw(new Ellipse2D.Double(0.40, 0.40, 0.20, 0.20));
	    break;
	}
	case "claim": {	/* a flag */
	    g.draw(new Line2D.Double(0.26, 0.14, 0.26, 0.88));
	    g.draw(poly(0.26, 0.18, 0.78, 0.18, 0.64, 0.34, 0.78, 0.50, 0.26, 0.50));
	    break;
	}
	case "vil": {	/* a house */
	    g.draw(poly(0.14, 0.48, 0.5, 0.16, 0.86, 0.48));
	    g.draw(poly(0.24, 0.42, 0.24, 0.84, 0.76, 0.84, 0.76, 0.42));
	    g.draw(new Rectangle2D.Double(0.43, 0.58, 0.14, 0.26));
	    break;
	}
	case "rlm": {	/* a crown */
	    g.draw(poly(0.14, 0.76, 0.14, 0.34, 0.34, 0.54, 0.5, 0.24, 0.66, 0.54, 0.86, 0.34, 0.86, 0.76, 0.14, 0.76));
	    g.draw(new Line2D.Double(0.14, 0.84, 0.86, 0.84));
	    break;
	}
	case "map": {	/* a folded map */
	    g.draw(poly(0.12, 0.24, 0.36, 0.16, 0.64, 0.26, 0.88, 0.18, 0.88, 0.76, 0.64, 0.84, 0.36, 0.74, 0.12, 0.82, 0.12, 0.24));
	    g.draw(new Line2D.Double(0.36, 0.16, 0.36, 0.74));
	    g.draw(new Line2D.Double(0.64, 0.26, 0.64, 0.84));
	    break;
	}
	case "ico": {	/* a map pin */
	    Path2D.Double p = new Path2D.Double();
	    p.moveTo(0.5, 0.88);
	    p.curveTo(0.18, 0.54, 0.22, 0.14, 0.5, 0.14);
	    p.curveTo(0.78, 0.14, 0.82, 0.54, 0.5, 0.88);
	    g.draw(p);
	    g.draw(new Ellipse2D.Double(0.41, 0.31, 0.18, 0.18));
	    break;
	}
	case "sun": {
	    g.fill(new Ellipse2D.Double(0.32, 0.32, 0.36, 0.36));
	    for(int k = 0; k < 8; k++) {
		double a0 = k * Math.PI / 4;
		g.draw(new Line2D.Double(0.5 + Math.cos(a0) * 0.28, 0.5 + Math.sin(a0) * 0.28, 0.5 + Math.cos(a0) * 0.42, 0.5 + Math.sin(a0) * 0.42));
	    }
	    break;
	}
	case "next": g.draw(poly(0.38, 0.22, 0.66, 0.5, 0.38, 0.78)); break;
	case "tree": g.draw(poly(0.5, 0.12, 0.22, 0.56, 0.78, 0.56, 0.5, 0.12)); g.draw(poly(0.5, 0.36, 0.16, 0.76, 0.84, 0.76, 0.5, 0.36)); g.draw(new Line2D.Double(0.5, 0.76, 0.5, 0.9)); break;
	case "box": g.draw(new Rectangle2D.Double(0.2, 0.2, 0.6, 0.6)); g.draw(new Line2D.Double(0.2, 0.2, 0.8, 0.8)); break;
	case "info": g.draw(new Ellipse2D.Double(0.14, 0.14, 0.72, 0.72)); g.draw(new Line2D.Double(0.5, 0.46, 0.5, 0.7)); g.fill(new Ellipse2D.Double(0.45, 0.28, 0.1, 0.1)); break;
	case "burst": g.draw(poly(0.5, 0.1, 0.58, 0.38, 0.88, 0.3, 0.66, 0.52, 0.86, 0.78, 0.56, 0.66, 0.44, 0.9, 0.4, 0.62, 0.12, 0.7, 0.32, 0.48, 0.14, 0.24, 0.42, 0.34, 0.5, 0.1)); break;
	case "ring": g.draw(new Ellipse2D.Double(0.14, 0.3, 0.72, 0.42)); g.fill(new Ellipse2D.Double(0.42, 0.44, 0.16, 0.14)); break;
	case "radar": g.draw(new Ellipse2D.Double(0.14, 0.14, 0.72, 0.72)); g.draw(new Ellipse2D.Double(0.34, 0.34, 0.32, 0.32)); g.draw(new Line2D.Double(0.5, 0.5, 0.78, 0.24)); break;
	case "grass": g.draw(poly(0.2, 0.84, 0.26, 0.4)); g.draw(poly(0.4, 0.84, 0.46, 0.22)); g.draw(poly(0.6, 0.84, 0.56, 0.3)); g.draw(poly(0.8, 0.84, 0.74, 0.46)); g.draw(new Line2D.Double(0.12, 0.84, 0.88, 0.84)); break;
	case "cup": g.draw(poly(0.22, 0.26, 0.3, 0.84, 0.66, 0.84, 0.74, 0.26, 0.22, 0.26)); g.draw(new Arc2D.Double(0.62, 0.38, 0.24, 0.26, 90, -180, Arc2D.OPEN)); break;
	case "shield": g.draw(poly(0.5, 0.12, 0.82, 0.24, 0.78, 0.56, 0.5, 0.88, 0.22, 0.56, 0.18, 0.24, 0.5, 0.12)); break;
	case "sword": g.draw(new Line2D.Double(0.22, 0.78, 0.8, 0.2)); g.draw(new Line2D.Double(0.24, 0.56, 0.44, 0.76)); g.draw(new Line2D.Double(0.14, 0.86, 0.26, 0.74)); break;
	case "fire": {
	    Path2D.Double p = new Path2D.Double();
	    p.moveTo(0.5, 0.88);
	    p.curveTo(0.2, 0.86, 0.16, 0.56, 0.36, 0.38);
	    p.curveTo(0.36, 0.52, 0.44, 0.56, 0.48, 0.5);
	    p.curveTo(0.42, 0.34, 0.5, 0.2, 0.58, 0.12);
	    p.curveTo(0.6, 0.32, 0.84, 0.44, 0.8, 0.66);
	    p.curveTo(0.78, 0.8, 0.66, 0.88, 0.5, 0.88);
	    g.draw(p);
	    break;
	}
	case "hand": g.draw(poly(0.3, 0.86, 0.22, 0.52, 0.3, 0.46, 0.38, 0.58, 0.38, 0.2, 0.46, 0.2, 0.48, 0.48, 0.5, 0.16, 0.58, 0.16, 0.6, 0.48, 0.64, 0.22, 0.72, 0.24, 0.72, 0.52, 0.78, 0.36, 0.84, 0.4, 0.78, 0.7, 0.66, 0.86, 0.3, 0.86)); break;
	case "drop": {
	    Path2D.Double p = new Path2D.Double();
	    p.moveTo(0.5, 0.12);
	    p.curveTo(0.5, 0.12, 0.22, 0.48, 0.22, 0.62);
	    p.curveTo(0.22, 0.78, 0.34, 0.88, 0.5, 0.88);
	    p.curveTo(0.66, 0.88, 0.78, 0.78, 0.78, 0.62);
	    p.curveTo(0.78, 0.48, 0.5, 0.12, 0.5, 0.12);
	    g.draw(p);
	    break;
	}
	case "trash": g.draw(new Line2D.Double(0.18, 0.28, 0.82, 0.28)); g.draw(poly(0.4, 0.28, 0.42, 0.16, 0.58, 0.16, 0.6, 0.28)); g.draw(poly(0.26, 0.28, 0.32, 0.86, 0.68, 0.86, 0.74, 0.28)); break;
	case "list": for(int i = 0; i < 3; i++) {g.fill(new Ellipse2D.Double(0.14, 0.24 + i * 0.24, 0.09, 0.09)); g.draw(new Line2D.Double(0.34, 0.285 + i * 0.24, 0.86, 0.285 + i * 0.24));} break;
	case "clock": g.draw(new Ellipse2D.Double(0.14, 0.14, 0.72, 0.72)); g.draw(poly(0.5, 0.28, 0.5, 0.5, 0.66, 0.6)); break;
	case "hammer": g.draw(new Line2D.Double(0.3, 0.86, 0.6, 0.42)); g.draw(poly(0.42, 0.22, 0.64, 0.12, 0.86, 0.4, 0.7, 0.52, 0.42, 0.22)); break;
	case "book": g.draw(poly(0.5, 0.26, 0.5, 0.84)); g.draw(poly(0.5, 0.26, 0.32, 0.18, 0.12, 0.2, 0.12, 0.76, 0.32, 0.74, 0.5, 0.84, 0.68, 0.74, 0.88, 0.76, 0.88, 0.2, 0.68, 0.18, 0.5, 0.26)); break;
	case "eye": {
	    Path2D.Double p = new Path2D.Double();
	    p.moveTo(0.1, 0.5); p.quadTo(0.5, 0.1, 0.9, 0.5); p.quadTo(0.5, 0.9, 0.1, 0.5);
	    g.draw(p);
	    g.draw(new Ellipse2D.Double(0.39, 0.39, 0.22, 0.22));
	    break;
	}
	case "window": g.draw(new RoundRectangle2D.Double(0.14, 0.2, 0.72, 0.6, 0.1, 0.1)); g.draw(new Line2D.Double(0.14, 0.36, 0.86, 0.36)); break;
	case "flagplus": g.draw(new Line2D.Double(0.24, 0.14, 0.24, 0.88)); g.draw(poly(0.24, 0.18, 0.66, 0.18, 0.56, 0.32, 0.66, 0.46, 0.24, 0.46)); g.draw(new Line2D.Double(0.72, 0.62, 0.72, 0.88)); g.draw(new Line2D.Double(0.59, 0.75, 0.85, 0.75)); break;
	case "search": g.draw(new Ellipse2D.Double(0.16, 0.16, 0.48, 0.48)); g.draw(new Line2D.Double(0.56, 0.56, 0.84, 0.84)); break;
	case "sort": g.draw(new Line2D.Double(0.18, 0.28, 0.82, 0.28)); g.draw(new Line2D.Double(0.18, 0.5, 0.64, 0.5)); g.draw(new Line2D.Double(0.18, 0.72, 0.46, 0.72)); break;
	case "tools": g.draw(new Line2D.Double(0.24, 0.8, 0.56, 0.48)); g.draw(new Arc2D.Double(0.48, 0.16, 0.38, 0.38, 135, 270, Arc2D.OPEN)); break;
	case "stack": g.draw(new RoundRectangle2D.Double(0.18, 0.5, 0.64, 0.3, 0.1, 0.1)); g.draw(poly(0.26, 0.5, 0.26, 0.38, 0.74, 0.38, 0.74, 0.5)); g.draw(poly(0.34, 0.38, 0.34, 0.26, 0.66, 0.26, 0.66, 0.38)); break;
	case "back": g.draw(poly(0.62, 0.22, 0.34, 0.5, 0.62, 0.78)); break;
	case "down": g.draw(poly(0.22, 0.38, 0.5, 0.66, 0.78, 0.38)); break;
	case "up": g.draw(poly(0.22, 0.62, 0.5, 0.34, 0.78, 0.62)); break;
	case "x": g.draw(new Line2D.Double(0.25, 0.25, 0.75, 0.75)); g.draw(new Line2D.Double(0.75, 0.25, 0.25, 0.75)); break;
	case "plus": g.draw(new Line2D.Double(0.5, 0.2, 0.5, 0.8)); g.draw(new Line2D.Double(0.2, 0.5, 0.8, 0.5)); break;
	case "minus": g.draw(new Line2D.Double(0.2, 0.5, 0.8, 0.5)); break;
	case "chat": {	/* a speech bubble */
	    Path2D.Double p = new Path2D.Double();
	    p.moveTo(0.20, 0.22);
	    p.lineTo(0.80, 0.22); p.quadTo(0.88, 0.22, 0.88, 0.30);
	    p.lineTo(0.88, 0.56); p.quadTo(0.88, 0.64, 0.80, 0.64);
	    p.lineTo(0.46, 0.64); p.lineTo(0.28, 0.82); p.lineTo(0.28, 0.64);
	    p.lineTo(0.20, 0.64); p.quadTo(0.12, 0.64, 0.12, 0.56);
	    p.lineTo(0.12, 0.30); p.quadTo(0.12, 0.22, 0.20, 0.22);
	    g.draw(p);
	    break;
	}
	case "home": g.draw(poly(0.14, 0.48, 0.5, 0.16, 0.86, 0.48)); g.draw(poly(0.24, 0.42, 0.24, 0.84, 0.76, 0.84, 0.76, 0.42)); break;
	case "door":	/* an arched door with a knob */
	    g.draw(poly(0.30, 0.86, 0.30, 0.34));
	    g.draw(new Arc2D.Double(0.30, 0.14, 0.40, 0.40, 0, 180, Arc2D.OPEN));
	    g.draw(poly(0.70, 0.34, 0.70, 0.86));
	    g.draw(poly(0.18, 0.86, 0.82, 0.86));
	    g.fill(new Ellipse2D.Double(0.56, 0.54, 0.08, 0.08));
	    break;
	case "grid": {	/* a three by three grid */
	    g.draw(new Rectangle2D.Double(0.16, 0.16, 0.68, 0.68));
	    for(double v : new double[] {0.387, 0.613}) {
		g.draw(new Line2D.Double(v, 0.16, v, 0.84));
		g.draw(new Line2D.Double(0.16, v, 0.84, v));
	    }
	    break;
	}
	case "ore": {	/* a rock with a vein */
	    g.draw(poly(0.14, 0.7, 0.26, 0.34, 0.52, 0.2, 0.8, 0.32, 0.88, 0.66, 0.66, 0.84, 0.32, 0.84, 0.14, 0.7));
	    g.fill(new Ellipse2D.Double(0.36, 0.44, 0.13, 0.13));
	    g.fill(new Ellipse2D.Double(0.56, 0.56, 0.1, 0.1));
	    g.fill(new Ellipse2D.Double(0.6, 0.38, 0.08, 0.08));
	    break;
	}
	case "check": g.draw(poly(0.22, 0.52, 0.42, 0.72, 0.8, 0.3)); break;
	case "rotate": g.draw(new Arc2D.Double(0.2, 0.2, 0.6, 0.6, 90, 270, Arc2D.OPEN)); g.draw(poly(0.4, 0.1, 0.52, 0.2, 0.4, 0.3)); break;
	case "lock": {	/* a padlock */
	    g.draw(new Rectangle2D.Double(0.22, 0.46, 0.56, 0.4));
	    g.draw(new Arc2D.Double(0.32, 0.14, 0.36, 0.44, 0, 180, Arc2D.OPEN));
	    g.draw(new Line2D.Double(0.32, 0.36, 0.32, 0.46));
	    g.draw(new Line2D.Double(0.68, 0.36, 0.68, 0.46));
	    g.fill(new Ellipse2D.Double(0.45, 0.6, 0.1, 0.1));
	    break;
	}
	default: {
	    if(name.startsWith("moon")) {	/* the lit part of the moon by phase 0..7 */
		int ph = Integer.parseInt(name.substring(4));
		java.awt.geom.Area disc = new java.awt.geom.Area(new Ellipse2D.Double(0.14, 0.14, 0.72, 0.72));
		g.setStroke(new BasicStroke(0.05f));
		g.draw(disc);
		if(ph != 0) {
		    double f = Math.cos(ph * Math.PI / 4);	/* 1 new .. -1 full */
		    boolean waxing = ph < 4;
		    java.awt.geom.Area half = new java.awt.geom.Area(new Rectangle2D.Double(waxing ? 0.5 : 0.1, 0.1, 0.4, 0.8));
		    if(ph == 4) {
			g.fill(disc);
		    } else {
			java.awt.geom.Area l = new java.awt.geom.Area(disc); l.intersect(half);
			double ew = Math.abs(f) * 0.36;
			java.awt.geom.Area ell = new java.awt.geom.Area(new Ellipse2D.Double(0.5 - ew, 0.14, ew * 2, 0.72));
			if(f > 0) l.subtract(ell); else l.add(ell.createTransformedArea(new AffineTransform()));
			g.fill(l);
		    }
		}
		break;
	    }
	    g.draw(new Ellipse2D.Double(0.2, 0.2, 0.6, 0.6));
	}
	}
	g.dispose();
	return(img);
    }

    /* The center and the larger side of the opaque area of an image. */
    public static int[] bbox(BufferedImage b) {
	if(b.getRaster().getNumBands() < 4)
	    return(new int[] {b.getWidth() / 2, b.getHeight() / 2, Math.min(b.getWidth(), b.getHeight())});
	int x0 = b.getWidth(), y0 = b.getHeight(), x1 = -1, y1 = -1;
	for(int y = 0; y < b.getHeight(); y++) {
	    for(int x = 0; x < b.getWidth(); x++) {
		if(b.getRaster().getSample(x, y, 3) >= 128) {
		    x0 = Math.min(x0, x); x1 = Math.max(x1, x);
		    y0 = Math.min(y0, y); y1 = Math.max(y1, y);
		}
	    }
	}
	if(x1 < 0)
	    return(new int[] {b.getWidth() / 2, b.getHeight() / 2, Math.min(b.getWidth(), b.getHeight())});
	return(new int[] {(x0 + x1) / 2, (y0 + y1) / 2, Math.max(x1 - x0, y1 - y0)});
    }
}
