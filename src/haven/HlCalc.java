package haven;

/* Small answers for the command palette: arithmetic ("=2*(3+4)^2",
 * "=15% of 80" is written "=0.15*80") and real time to game time and back
 * (game time runs HlOpts.SERVER_RATIO times faster than real time). */
public class HlCalc {
    private final String s;
    private int p = 0;

    private HlCalc(String s) {
	this.s = s.replace(" ", "").replace(",", ".").replace("×", "*").replace("x", "*").replace(":", "/");
    }

    /* The value of an expression, or null when it is not one. */
    public static String eval(String expr) {
	if(expr.trim().isEmpty())
	    return(null);
	try {
	    HlCalc c = new HlCalc(expr);
	    double v = c.sum();
	    if(c.p != c.s.length() || Double.isNaN(v) || Double.isInfinite(v))
		return(null);
	    return(num(v));
	} catch(RuntimeException e) {
	    return(null);
	}
    }

    private static String num(double v) {
	if((v == Math.rint(v)) && (Math.abs(v) < 1e15))
	    return(Long.toString((long)v));
	String r = String.format(java.util.Locale.ROOT, "%.6f", v);
	r = r.replaceAll("0+$", "");
	return(r.endsWith(".") ? r.substring(0, r.length() - 1) : r);
    }

    private char peek() {return((p < s.length()) ? s.charAt(p) : '\0');}

    private double sum() {
	double v = prod();
	while(true) {
	    char c = peek();
	    if(c == '+') {p++; v += prod();}
	    else if(c == '-') {p++; v -= prod();}
	    else return(v);
	}
    }

    private double prod() {
	double v = unary();
	while(true) {
	    char c = peek();
	    if(c == '*') {p++; v *= unary();}
	    else if(c == '/') {p++; v /= unary();}
	    else if(c == '%') {p++; v %= unary();}
	    else return(v);
	}
    }

    /* A sign binds looser than a power, as in maths: -2^2 is -4. */
    private double unary() {
	if(peek() == '-') {p++; return(-unary());}
	if(peek() == '+') {p++; return(unary());}
	return(pow());
    }

    /* Powers group to the right: 2^3^2 is 2^9; the exponent may have a
     * sign (2^-1). */
    private double pow() {
	double v = atom();
	if(peek() == '^') {
	    p++;
	    return(Math.pow(v, unary()));
	}
	return(v);
    }

    private double atom() {
	if(peek() == '(') {
	    p++;
	    double v = sum();
	    if(peek() != ')')
		throw(new IllegalArgumentException("missing )"));
	    p++;
	    return(v);
	}
	int st = p;
	while((p < s.length()) && (Character.isDigit(s.charAt(p)) || (s.charAt(p) == '.')))
	    p++;
	if(st == p)
	    throw(new IllegalArgumentException("number expected"));
	return(Double.parseDouble(s.substring(st, p)));
    }

    /* "3h real" -> game time, "2h game" -> real time. */
    public static String time(double v, String unit, boolean real) {
	double secs;
	switch(unit) {
	case "d": secs = v * 86400; break;
	case "h": secs = v * 3600; break;
	case "m": case "min": secs = v * 60; break;
	default: secs = v; break;
	}
	double out = real ? (secs * HlOpts.SERVER_RATIO) : (secs / HlOpts.SERVER_RATIO);
	return("= " + dur(out) + (real ? " game time" : " real time"));
    }

    private static String dur(double secs) {
	long t = Math.round(secs);
	long d = t / 86400, h = (t % 86400) / 3600, m = (t % 3600) / 60, s = t % 60;
	StringBuilder b = new StringBuilder();
	if(d > 0) b.append(d).append("d ");
	if((h > 0) || (d > 0)) b.append(h).append("h ");
	if((d == 0) && ((m > 0) || (h > 0))) b.append(m).append("m ");
	if((d == 0) && (h == 0)) b.append(s).append("s");
	return(b.toString().trim());
    }
}
