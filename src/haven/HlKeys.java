package haven;

import java.awt.Color;

/* Hotkeys of the client's tools; unbound until set in the options. */
public class HlKeys {
    public static final KeyBinding kb_tools = KeyBinding.get("hl-tools", KeyMatch.nil);
    public static final KeyBinding kb_trees = KeyBinding.get("client-hidetrees", KeyMatch.nil);
    public static final KeyBinding kb_hitboxes = KeyBinding.get("client-hitboxes", KeyMatch.nil);
    public static final KeyBinding kb_objinfo = KeyBinding.get("client-objinfo", KeyMatch.nil);
    public static final KeyBinding kb_cleardmg = KeyBinding.get("client-cleardmg", KeyMatch.nil);

    public static void toggletrees(GameUI gui) {
	TreeHide.toggle();
	gui.ui.msg(TreeHide.enabled ? "Trees hidden; only their hitboxes are shown." : "Trees shown.", Color.WHITE, null);
    }

    public static void cyclehitboxes(GameUI gui) {
	TreeHide.cyclehb();
	gui.ui.msg("Hitboxes: " + TreeHide.hbname() + ".", Color.WHITE, null);
    }

    public static void toggleobjinfo(GameUI gui) {
	ObjInfo.enabled(!ObjInfo.enabled);
	gui.ui.msg("Object info: " + (ObjInfo.enabled ? "shown" : "hidden") + ".", Color.WHITE, null);
    }

    public static void cleardmg(GameUI gui) {
	DamageNumbers.clearall();
	gui.ui.msg("Damage numbers cleared.", Color.WHITE, null);
    }

    public static boolean globtype(GameUI gui, Widget.GlobKeyEvent ev) {
	if(kb_tools.key().match(ev)) {
	    gui.toggletools();
	} else if(kb_trees.key().match(ev)) {
	    toggletrees(gui);
	} else if(kb_hitboxes.key().match(ev)) {
	    cyclehitboxes(gui);
	} else if(kb_objinfo.key().match(ev)) {
	    toggleobjinfo(gui);
	} else if(kb_cleardmg.key().match(ev)) {
	    cleardmg(gui);
	} else {
	    return(false);
	}
	return(true);
    }
}
