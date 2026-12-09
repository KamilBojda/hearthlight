package haven;

import java.awt.Color;

/* Hotkeys of the client's tools; unbound until set in the options. */
public class HlKeys {
    public static final KeyBinding kb_tools = KeyBinding.get("hl-tools", KeyMatch.nil);
    public static final KeyBinding kb_nextcam = KeyBinding.get("hl-nextcam", KeyMatch.nil);
    public static final KeyBinding kb_trees = KeyBinding.get("client-hidetrees", KeyMatch.nil);
    public static final KeyBinding kb_hitboxes = KeyBinding.get("client-hitboxes", KeyMatch.nil);
    public static final KeyBinding kb_objinfo = KeyBinding.get("client-objinfo", KeyMatch.nil);
    public static final KeyBinding kb_cleardmg = KeyBinding.get("client-cleardmg", KeyMatch.nil);
    public static final KeyBinding kb_light = KeyBinding.get("client-lightfire", KeyMatch.nil);
    public static final KeyBinding kb_autopick = KeyBinding.get("client-autopick", KeyMatch.nil);
    public static final KeyBinding kb_refill = KeyBinding.get("client-refill", KeyMatch.nil);
    public static final KeyBinding kb_dropjunk = KeyBinding.get("client-dropjunk", KeyMatch.nil);
    public static final KeyBinding kb_autodrink = KeyBinding.get("client-autodrink", KeyMatch.nil);
    public static final KeyBinding kb_craftwin = KeyBinding.get("client-craftwin", KeyMatch.nil);
    public static final KeyBinding kb_book = KeyBinding.get("client-recipebook", KeyMatch.nil);
    public static final KeyBinding kb_timers = KeyBinding.get("client-timers", KeyMatch.nil);
    public static final KeyBinding kb_quality = KeyBinding.get("client-quality", KeyMatch.nil);
    public static final KeyBinding kb_drink = KeyBinding.get("hl-drink", KeyMatch.nil);
    public static final KeyBinding kb_door = KeyBinding.get("hl-door", KeyMatch.nil);
    public static final KeyBinding kb_gate = KeyBinding.get("hl-gate", KeyMatch.nil);
    public static final KeyBinding kb_mount = KeyBinding.get("hl-mount", KeyMatch.nil);
    public static final KeyBinding[] kb_deck = new KeyBinding[5];
    static {
	for(int i = 0; i < kb_deck.length; i++)
	    kb_deck[i] = KeyBinding.get("hl-deck" + (i + 1), KeyMatch.nil);
    }

    /* Switch to a saved combat deck (as choosing it in the character
     * sheet's Martial Arts does). */
    public static void deck(GameUI gui, int n) {
	FightWnd f = (gui.chrwdg == null) ? null : gui.chrwdg.fight;
	String nm = (f == null) ? null : f.deckname(n);
	if(nm == null) {
	    gui.error("Combat deck " + (n + 1) + " is not saved.");
	    return;
	}
	f.load(n);
	f.use(n);
	gui.ui.msg("Deck: " + nm + ".", Color.WHITE, null);
    }

    /* The game's own Drink action: drinks from a container at hand. */
    public static void drink(GameUI gui) {
	gui.wdgmsg("act", "drink");
    }

    public static void nextcam(GameUI gui) {
	if(gui.map == null)
	    return;
	gui.map.nextcam();
	gui.ui.msg("Camera: " + gui.map.camlabel() + ".", Color.WHITE, null);
    }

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
	} else if(kb_nextcam.key().match(ev)) {
	    nextcam(gui);
	} else if(kb_trees.key().match(ev)) {
	    toggletrees(gui);
	} else if(kb_hitboxes.key().match(ev)) {
	    cyclehitboxes(gui);
	} else if(kb_objinfo.key().match(ev)) {
	    toggleobjinfo(gui);
	} else if(kb_cleardmg.key().match(ev)) {
	    cleardmg(gui);
	} else if(kb_timers.key().match(ev)) {
	    TimerWindow.toggle(gui);
	} else if(kb_quality.key().match(ev)) {
	    ItemQuality.set(!ItemQuality.show);
	    gui.ui.msg("Item quality: " + (ItemQuality.show ? "shown" : "hidden") + ".", Color.WHITE, null);
	} else if(kb_craftwin.key().match(ev)) {
	    CraftWindow.toggle(gui);
	} else if(kb_book.key().match(ev)) {
	    if(HlOpts.expbook)
		CraftWindow.open(gui, CraftWindow.TAB_BOOK);
	    else
		gui.error("The recipe book is experimental: turn it on in Options \u2192 Experimental features.");
	} else if(kb_light.key().match(ev)) {
	    LightFire.run(gui);
	} else if(kb_autopick.key().match(ev)) {
	    AutoPick.run(gui);
	} else if(kb_refill.key().match(ev)) {
	    DrinkRefill.run(gui);
	} else if(kb_dropjunk.key().match(ev)) {
	    JunkDrop.run(gui);
	} else if(kb_drink.key().match(ev)) {
	    drink(gui);
	} else if(kb_door.key().match(ev)) {
	    HlDoor.run(gui);
	} else if(kb_gate.key().match(ev)) {
	    HlGate.run(gui);
	} else if(kb_mount.key().match(ev)) {
	    HlMount.run(gui);
	} else if(kb_autodrink.key().match(ev)) {
	    AutoDrink.enabled(!AutoDrink.enabled);
	    gui.ui.msg("Auto drink: " + (AutoDrink.enabled ? "on" : "off") + ".", Color.WHITE, null);
	} else {
	    for(int i = 0; i < kb_deck.length; i++) {
		if(kb_deck[i].key().match(ev)) {
		    deck(gui, i);
		    return(true);
		}
	    }
	    return(false);
	}
	return(true);
    }
}
