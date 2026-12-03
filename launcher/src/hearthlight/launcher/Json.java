package hearthlight.launcher;

import java.util.*;

/* A small JSON reader for the GitHub API's answers: objects become maps,
 * arrays lists, numbers doubles. */
public class Json {
    private final String s;
    private int p = 0;

    private Json(String s) {this.s = s;}

    public static Object parse(String s) {
	Json j = new Json(s);
	Object ret = j.value();
	j.ws();
	if(j.p != s.length())
	    throw(j.fail("trailing data"));
	return(ret);
    }

    private RuntimeException fail(String msg) {
	return(new IllegalArgumentException("JSON: " + msg + " at " + p));
    }

    private void ws() {
	while((p < s.length()) && Character.isWhitespace(s.charAt(p)))
	    p++;
    }

    private Object value() {
	ws();
	if(p >= s.length())
	    throw(fail("unexpected end"));
	char c = s.charAt(p);
	switch(c) {
	case '{': return(object());
	case '[': return(array());
	case '"': return(string());
	case 't': lit("true"); return(Boolean.TRUE);
	case 'f': lit("false"); return(Boolean.FALSE);
	case 'n': lit("null"); return(null);
	default: return(number());
	}
    }

    private void lit(String w) {
	if(!s.startsWith(w, p))
	    throw(fail("expected " + w));
	p += w.length();
    }

    private Map<String, Object> object() {
	Map<String, Object> ret = new LinkedHashMap<>();
	p++;
	ws();
	if(s.charAt(p) == '}') {p++; return(ret);}
	while(true) {
	    ws();
	    String k = string();
	    ws();
	    if(s.charAt(p++) != ':')
		throw(fail("expected :"));
	    ret.put(k, value());
	    ws();
	    char c = s.charAt(p++);
	    if(c == '}')
		return(ret);
	    if(c != ',')
		throw(fail("expected , or }"));
	}
    }

    private List<Object> array() {
	List<Object> ret = new ArrayList<>();
	p++;
	ws();
	if(s.charAt(p) == ']') {p++; return(ret);}
	while(true) {
	    ret.add(value());
	    ws();
	    char c = s.charAt(p++);
	    if(c == ']')
		return(ret);
	    if(c != ',')
		throw(fail("expected , or ]"));
	}
    }

    private String string() {
	if(s.charAt(p) != '"')
	    throw(fail("expected string"));
	p++;
	StringBuilder b = new StringBuilder();
	while(true) {
	    char c = s.charAt(p++);
	    if(c == '"')
		return(b.toString());
	    if(c != '\\') {
		b.append(c);
		continue;
	    }
	    char e = s.charAt(p++);
	    switch(e) {
	    case 'n': b.append('\n'); break;
	    case 't': b.append('\t'); break;
	    case 'r': b.append('\r'); break;
	    case 'b': b.append('\b'); break;
	    case 'f': b.append('\f'); break;
	    case 'u': b.append((char)Integer.parseInt(s.substring(p, p + 4), 16)); p += 4; break;
	    default: b.append(e);
	    }
	}
    }

    private Double number() {
	int st = p;
	while((p < s.length()) && ("+-0123456789.eE".indexOf(s.charAt(p)) >= 0))
	    p++;
	if(st == p)
	    throw(fail("unexpected character"));
	return(Double.valueOf(s.substring(st, p)));
    }
}
