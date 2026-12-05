package haven;

/* How the command palette matches what is typed against names. Kept apart
 * from the palette so that it can be tested on its own. */
public class HlMatch {
    /* How well a name matches a query, lower is better, -1 not at all.
     * Every word of the query has to match: at the start of the name (0),
     * at the start of a word (1), as initials (2), inside a word (3), as
     * letters in order (5) or with one letter wrong (6). */
    public static int rank(String name, String q) {
	String n = name.toLowerCase();
	q = q.toLowerCase();
	int worst = 0;
	for(String t : q.split("\\s+")) {
	    if(t.isEmpty())
		continue;
	    int s = tokrank(n, t);
	    if(s < 0)
		return(-1);
	    worst = Math.max(worst, s);
	}
	return(worst);
    }

    static int tokrank(String n, String t) {
	if(n.startsWith(t))
	    return(0);
	if(n.contains(" " + t) || n.contains("-" + t) || n.contains("'" + t))
	    return(1);
	if((t.length() >= 2) && initials(n).startsWith(t))
	    return(2);
	if(n.contains(t))
	    return(3);
	if((t.length() >= 3) && inorder(n, t))
	    return(5);
	if(t.length() >= 4) {
	    for(String w : n.split("[\\s\\-']+")) {
		if(near(w, t))
		    return(6);
	    }
	}
	return(-1);
    }

    static String initials(String n) {
	StringBuilder b = new StringBuilder();
	for(String w : n.split("[\\s\\-']+")) {
	    if(!w.isEmpty())
		b.append(w.charAt(0));
	}
	return(b.toString());
    }

    static boolean inorder(String n, String t) {
	int i = 0;
	for(int j = 0; (j < n.length()) && (i < t.length()); j++) {
	    if(n.charAt(j) == t.charAt(i))
		i++;
	}
	return(i == t.length());
    }

    /* The start of a word written with one letter wrong, missing or extra. */
    static boolean near(String w, String t) {
	for(int len = t.length() - 1; len <= t.length() + 1; len++) {
	    if((len < 1) || (len > w.length()))
		continue;
	    if(dist1(w.substring(0, len), t))
		return(true);
	}
	return(false);
    }

    /* Whether two words differ by at most one letter changed, missing,
     * extra, or two neighbouring letters swapped. */
    static boolean dist1(String a, String b) {
	int la = a.length(), lb = b.length();
	if(Math.abs(la - lb) > 1)
	    return(false);
	int i = 0, j = 0, d = 0;
	while((i < la) && (j < lb)) {
	    if(a.charAt(i) == b.charAt(j)) {
		i++; j++;
		continue;
	    }
	    if(++d > 1)
		return(false);
	    if((la == lb) && (i + 1 < la) && (a.charAt(i) == b.charAt(j + 1)) && (a.charAt(i + 1) == b.charAt(j))) {
		/* two letters swapped */
		i += 2; j += 2;
		continue;
	    }
	    if(la > lb) i++;
	    else if(lb > la) j++;
	    else {i++; j++;}
	}
	return((d + (la - i) + (lb - j)) <= 1);
    }
}
