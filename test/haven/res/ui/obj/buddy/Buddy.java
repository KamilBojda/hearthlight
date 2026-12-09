package haven.res.ui.obj.buddy;

import haven.*;

/* A stand-in for the game's kin mark (made by its own code, from
 * ui/obj/buddy), for the tests only. */
public class Buddy extends GAttrib {
    public final int id;
    public Buddy(Gob gob, int id) {super(gob); this.id = id;}
}
