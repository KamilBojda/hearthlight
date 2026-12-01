package haven;

import java.util.*;

/* The two hand slots of the equipment, shown on the action bar. Items can
 * be taken from and dropped onto them like in the equipment window. */
public class HlHands extends Widget implements DTarget {
    public static final int LHAND = 6, RHAND = 7;
    private static final int[] slots = {LHAND, RHAND};
    private final int pitch = Inventory.sqsz.x + UI.scale(2);
    public Equipory equ;
    private final Map<Integer, WItem> shown = new HashMap<>();

    public HlHands() {
	super(Coord.z);
	resize(Coord.of(pitch + Inventory.invsq.sz().x, Inventory.invsq.sz().y));
    }

    private Coord slotpos(int i) {
	return(Coord.of(i * pitch, 0));
    }

    public void tick(double dt) {
	super.tick(dt);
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
		shown.put(slots[i], add(new WItem(g), slotpos(i).add(1, 1)));
	}
    }

    public void draw(GOut g) {
	for(int i = 0; i < slots.length; i++) {
	    Inventory.drawsq(g, slotpos(i));
	    if(!shown.containsKey(slots[i]))
		HlIcons.draw(g, "hand", slotpos(i).add(Inventory.invsq.sz().div(2)), UI.scale(16), HlTheme.faint);
	}
	super.draw(g);
    }

    private int slotat(Coord c) {
	for(int i = 0; i < slots.length; i++) {
	    if(c.isect(slotpos(i), Inventory.invsq.sz()))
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
	int s = slotat(c);
	return((s == LHAND) ? "Left hand" : (s == RHAND) ? "Right hand" : null);
    }
}
