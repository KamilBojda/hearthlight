package haven;

import java.util.*;

/* Equipment slots shown on the action bar: the hands, and optionally the
 * pouches and the belt. Items can be taken from and dropped onto them like
 * in the equipment window. */
public class HlHands extends Widget implements DTarget {
    public static final int LHAND = 6, RHAND = 7, BELT = 5, LPOUCH = 19, RPOUCH = 20;
    private final int pitch = Inventory.sqsz.x + UI.scale(2), groupgap = UI.scale(8);
    public Equipory equ;
    private final Map<Integer, WItem> shown = new HashMap<>();
    private int[] slots = new int[0];
    private Coord[] pos = new Coord[0];
    private boolean lpouches, lbelt;

    public HlHands() {
	super(Coord.z);
	rebuild();
    }

    /* The slots in groups: hands, then pouches, then the belt. */
    private void rebuild() {
	List<int[]> groups = new ArrayList<>();
	groups.add(new int[] {LHAND, RHAND});
	if(HlOpts.barpouches)
	    groups.add(new int[] {LPOUCH, RPOUCH});
	if(HlOpts.barbelt)
	    groups.add(new int[] {BELT});
	List<Integer> sl = new ArrayList<>();
	List<Coord> ps = new ArrayList<>();
	int x = 0;
	for(int g = 0; g < groups.size(); g++) {
	    if(g > 0)
		x += groupgap;
	    for(int s : groups.get(g)) {
		sl.add(s);
		ps.add(Coord.of(x, 0));
		x += pitch;
	    }
	}
	slots = sl.stream().mapToInt(Integer::intValue).toArray();
	pos = ps.toArray(new Coord[0]);
	lpouches = HlOpts.barpouches;
	lbelt = HlOpts.barbelt;
	for(WItem w : shown.values())
	    ui.destroy(w);
	shown.clear();
	resize(Coord.of(x - pitch + Inventory.invsq.sz().x, Inventory.invsq.sz().y));
    }

    public void tick(double dt) {
	super.tick(dt);
	if((lpouches != HlOpts.barpouches) || (lbelt != HlOpts.barbelt))
	    rebuild();
	if(equ == null)
	    return;
	for(int i = 0; i < slots.length; i++) {
	    GItem g = equ.slotitems[slots[i]];
	    WItem cur = shown.get(slots[i]);
	    if((cur != null) && (cur.item != g)) {
		ui.destroy(cur);
		shown.remove(slots[i]);
		cur = null;
	    }
	    if((g != null) && (cur == null))
		shown.put(slots[i], add(new WItem(g), pos[i].add(1, 1)));
	}
    }

    private static String slotname(int s) {
	switch(s) {
	case LHAND: return("Left hand");
	case RHAND: return("Right hand");
	case LPOUCH: return("Left pouch");
	case RPOUCH: return("Right pouch");
	case BELT: return("Belt");
	default: return(null);
	}
    }

    private static String slotIcon(int s) {
	switch(s) {
	case BELT: return("stack");
	case LPOUCH: case RPOUCH: return("inv");
	default: return("hand");
	}
    }

    public void draw(GOut g) {
	for(int i = 0; i < slots.length; i++) {
	    Inventory.drawsq(g, pos[i]);
	    if(!shown.containsKey(slots[i]))
		HlIcons.draw(g, slotIcon(slots[i]), pos[i].add(Inventory.invsq.sz().div(2)), UI.scale(16), HlTheme.faint);
	}
	super.draw(g);
    }

    private int slotat(Coord c) {
	for(int i = 0; i < slots.length; i++) {
	    if(c.isect(pos[i], Inventory.invsq.sz()))
		return(slots[i]);
	}
	return(-1);
    }

    public boolean drop(Coord cc, Coord ul) {
	int s = slotat(cc);
	if((s < 0) || (equ == null))
	    return(false);
	equ.wdgmsg("drop", s);
	return(true);
    }

    public boolean iteminteract(Coord cc, Coord ul) {
	return(false);
    }

    public Object tooltip(Coord c, Widget prev) {
	Object ret = super.tooltip(c, prev);
	if(ret != null)
	    return(ret);
	return(slotname(slotat(c)));
    }
}
