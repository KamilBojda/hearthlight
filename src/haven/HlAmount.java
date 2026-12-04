package haven;

import java.util.*;
import java.util.regex.*;

/* The amount an item's info tells, for its icon: the first number in its
 * name or a line of its info, or in those of what it holds (0.40 kg of
 * ash, 10.00 l of water in a bucket). Items with a number of their own (a
 * stack's count) keep that. */
public class HlAmount {
    public static volatile boolean show = Utils.getprefb("hl-amounts", true);
    public static void show(boolean v) {show = v; Utils.setprefb("hl-amounts", v);}

    private static final Pattern num = Pattern.compile("(?:^|\\s)([0-9]*\\.?[0-9]+\\s*%?)");

    public static String of(List<ItemInfo> info) {
	for(ItemInfo inf : info) {
	    if(inf instanceof GItem.NumberInfo)
		return(null);
	}
	return(find(info));
    }

    private static String find(List<ItemInfo> info) {
	for(ItemInfo inf : info) {
	    String text = null;
	    if(inf instanceof ItemInfo.Contents)
		text = find(((ItemInfo.Contents)inf).sub);
	    else if(inf instanceof ItemInfo.AdHoc)
		text = match(((ItemInfo.AdHoc)inf).str.text);
	    else if(inf instanceof ItemInfo.Name)
		text = match(((ItemInfo.Name)inf).str.text);
	    if(text != null)
		return(text);
	}
	return(null);
    }

    private static String match(String s) {
	if(s == null)
	    return(null);
	Matcher m = num.matcher(s);
	return(m.find() ? m.group(1).trim() : null);
    }
}
