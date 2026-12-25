package haven;

import java.util.*;
import java.util.function.*;

/* The Tools window (switches for while you play, and actions) and the
 * Hearthlight settings page of the Options window: rows on tabs, each with
 * an icon, a name and a small switch (or a value, a text field or a state
 * text).
 * A tab with many rows lays them out in two columns; the window keeps the
 * size of its largest tab. */
public class HlTools extends Widget {
    private final List<Row> rows = new ArrayList<>();
    private final List<String> tabnames = new ArrayList<>();
    private final int rowh = UI.scale(24), mincolw = UI.scale(250), cgap = UI.scale(14), headh = UI.scale(22);
    private final int tabh = UI.scale(30), maxcol = UI.scale(14 * 24);
    private int curtab = -1, tab = 0;
    private Text[] tabon, taboff;
    private int[] tabx;
    private Row hover = null;

    private class Row {
	final String label, icon;
	final Supplier<Boolean> on;
	final Supplier<String> state;
	final Runnable click;
	final boolean head, newcol;
	int tab;
	Runnable dec, inc;
	TextEntry field;
	HlIconButton reset;
	int h() {return(head ? headh : ((field != null) ? (rowh * 2) : rowh));}
	Text tx;
	Coord c;
	/* The width of the row's column. */
	int w;

	Row(String label, String icon, Supplier<Boolean> on, Supplier<String> state, Runnable click, boolean head, boolean newcol) {
	    this.label = label; this.icon = icon; this.on = on; this.state = state; this.click = click; this.head = head; this.newcol = newcol;
	    this.tab = curtab;
	}
    }

    private void tab(String name) {
	tabnames.add(name);
	curtab = tabnames.size() - 1;
    }
    private void head(String label, boolean newcol) {rows.add(new Row(label.toUpperCase(), null, null, null, null, true, newcol));}
    private void sw(String label, String icon, Supplier<Boolean> on, Consumer<Boolean> set) {
	rows.add(new Row(label, icon, on, null, () -> set.accept(!on.get()), false, false));
    }
    private void cyc(String label, String icon, Supplier<String> state, Runnable click) {
	rows.add(new Row(label, icon, null, state, click, false, false));
    }
    private void act(String label, String icon, Runnable click) {rows.add(new Row(label, icon, null, null, click, false, false));}
    /* A list of words in a text field, with a button to restore the default. */
    private void text(String label, String icon, Supplier<String> get, Consumer<String> set, String def) {
	Row r = new Row(label, icon, null, null, null, false, false);
	r.field = add(new TextEntry(mincolw - UI.scale(56), get.get()) {
		protected void changed() {
		    super.changed();
		    set.accept(text());
		}
	    }, Coord.z);
	r.reset = add(new HlIconButton(UI.scale(22), "back", "Restore the default list", () -> {
		    r.field.settext(def);
		    set.accept(def);
		}), Coord.z);
	rows.add(r);
    }

    /* A number with - and + buttons. */
    private void val(String label, String icon, Supplier<String> show, Runnable dec, Runnable inc) {
	Row r = new Row(label, icon, null, show, null, false, false);
	r.dec = dec;
	r.inc = inc;
	rows.add(r);
    }

    private final String tabpref;

    /* The Tools window: switches for while you play, and actions. */
    public HlTools(GameUI gui) {
	this(gui, false);
    }

    /* settings: the settings page of the Options window instead (gui may
     * be null there, before logging in). */
    public HlTools(GameUI gui, boolean settings) {
	super(Coord.z);
	tabpref = settings ? "hl-settings-tab" : "hl-tools-tab";
	tab = Utils.getprefi(tabpref, 0);
	if(settings)
	    settings(gui);
	else
	    tools(gui);
	layout();
    }

    private void tools(GameUI gui) {
	tab("Quick");
	head("World", false);
	sw("Hide trees", "tree", () -> TreeHide.enabled, v -> TreeHide.enabled = v);
	cyc("Hitboxes", "box", TreeHide::hbname, TreeHide::cyclehb);
	sw("Object information", "info", () -> ObjInfo.enabled, ObjInfo::enabled);
	sw("Hide ground clutter", "grass", () -> HlOpts.hideflavor, HlOpts::hideflavor);
	sw("Flat terrain", "grid", () -> HlOpts.flatterrain, HlOpts::flatterrain);
	sw("Mine support coverage", "home", () -> HlCover.on, HlCover::on);
	sw("Minesweeper numbers in mines", "ore", () -> HlSweeper.on, HlSweeper::on);
	head("Maps", false);
	sw("Chunk grid on the maps", "grid", () -> MapHighlight.grid, MapHighlight::grid);
	sw("View distance on the maps", "eye", () -> MapHighlight.view, MapHighlight::view);
	sw("Highlight chosen tiles on the maps", "ore", () -> MapHighlight.tiles, MapHighlight::tiles);
	head("Camera", false);
	camtype(gui);
	head("Play", true);
	sw("Auto drink", "cup", () -> AutoDrink.enabled, AutoDrink::enabled);
	sw("Floating hotbar with keys F1\u2013F12", "window", () -> HlOpts.fbarkeys, HlOpts::fbarkeys);
	sw("Floating hotbar without keys", "window", () -> HlOpts.fbarplain, HlOpts::fbarplain);
	sw("Lock the floating hotbars in place", "lock", () -> HlOpts.fbarlock, HlOpts::fbarlock);
	head("Items", false);
	sw("Quality on items", "info", () -> ItemQuality.show, ItemQuality::set);
	tab("Actions");
	head("Actions", false);
	act("Light fire", "fire", () -> LightFire.run(gui));
	act("Auto-pick nearby", "hand", () -> AutoPick.run(gui));
	act("Refill all drinks", "drop", () -> DrinkRefill.run(gui));
	act("Drink", "cup", () -> HlKeys.drink(gui));
	act("Use the nearest doorway", "door", () -> HlDoor.run(gui));
	act("Open or close the nearest gate", "home", () -> HlGate.run(gui));
	act("Minesweeper: mark tiles", "ore", () -> {if(gui.map != null) HlSweeper.marking(gui.map, !HlSweeper.marking);});
	act("Minesweeper: export marks...", "ore", () -> HlSweeper.export(gui));
	act("Minesweeper: import marks...", "ore", () -> HlSweeper.imp(gui));
	act("Mount the nearest horse", "next", () -> HlMount.run(gui));
	act("Drop junk", "trash", () -> JunkDrop.run(gui));
	act("Clear damage numbers now", "x", DamageNumbers::clearall);
	head("Windows", false);
	act("Junk list...", "list", () -> JunkWindow.toggle(gui));
	act("Timers...", "clock", () -> TimerWindow.toggle(gui));
	act("Choose the highlighted tiles...", "ore", () -> MapTilesWindow.toggle(gui));
    }

    private void camtype(GameUI gui) {
	cyc("Camera type", "eye", () -> ((gui == null) || (gui.map == null)) ? "" : gui.map.camlabel(), () -> {if((gui != null) && (gui.map != null)) gui.map.nextcam();});
    }

    private void settings(GameUI gui) {
	tab("World");
	head("World", false);
	sw("Hide trees", "tree", () -> TreeHide.enabled, v -> TreeHide.enabled = v);
	cyc("Hitboxes", "box", TreeHide::hbname, TreeHide::cyclehb);
	sw("Hide ground clutter", "grass", () -> HlOpts.hideflavor, HlOpts::hideflavor);
	sw("Flat terrain (cliffs as low walls)", "grid", () -> HlOpts.flatterrain, HlOpts::flatterrain);
	sw("Mine support coverage", "home", () -> HlCover.on, HlCover::on);
	sw("Minesweeper numbers in mines", "ore", () -> HlSweeper.on, HlSweeper::on);
	sw("Beehive and trough reach", "ring", () -> Auras.radius, v -> Auras.set("radius", v));
	sw("Extra radar icons", "radar", () -> Radar.enabled, Radar::enabled);
	sw("Dangerous animal rings", "ring", () -> MobRings.enabled, MobRings::enabled);
	text("Ring these animals", "ring", MobRings::species, MobRings::species, MobRings.defspecies);
	val("Ring radius", "ring", () -> String.format("%.1f tiles", MobRings.radius()),
	    () -> MobRings.radius(Math.max(0.5, MobRings.radius() - 0.5)), () -> MobRings.radius(Math.min(8, MobRings.radius() + 0.5)));
	sw("Speed pad rings", "ring", () -> Auras.speed, v -> Auras.set("speed", v));
	sw("Rabbit rings", "ring", () -> Auras.rabbit, v -> Auras.set("rabbit", v));
	sw("Critter rings", "ring", () -> Auras.critter, v -> Auras.set("critter", v));
	head("Objects", false);
	for(int i = 0; i < HlScale.kinds.length; i++) {
	    final int k = i;
	    val(HlScale.kindnames[i], "tree", () -> HlScale.pct(k) + "%",
		() -> HlScale.pct(k, HlScale.pct(k) - 10), () -> HlScale.pct(k, HlScale.pct(k) + 10));
	}
	sw("Cupboard parchments on top (after a reload)", "list", () -> HlScale.decaltop, HlScale::decaltop);
	sw("Clicks leave cupboard parchments on (Shift+right-click takes one)", "list", () -> HlScale.keepdecals, HlScale::keepdecals);
	head("Finished objects and containers", false);
	sw("Tint objects that have finished", "check", () -> HlReady.done, HlReady::done);
	cyc("Finished colour", "check", () -> HlReady.colnames[HlReady.donecol], HlReady::nextdonecol);
	sw("Tint objects still working", "clock", () -> HlReady.work, HlReady::work);
	cyc("Working colour", "clock", () -> HlReady.colnames[HlReady.workcol], HlReady::nextworkcol);
	sw("Tint empty containers", "box", () -> HlReady.empty, HlReady::empty);
	cyc("Empty colour", "box", () -> HlReady.colnames[HlReady.emptycol], HlReady::nextemptycol);
	sw("Tint full containers", "box", () -> HlReady.full, HlReady::full);
	cyc("Full colour", "box", () -> HlReady.colnames[HlReady.fullcol], HlReady::nextfullcol);
	head("Maps", false);
	sw("Chunk grid on the maps", "grid", () -> MapHighlight.grid, MapHighlight::grid);
	sw("View distance on the maps", "eye", () -> MapHighlight.view, MapHighlight::view);
	sw("Highlight chosen tiles on the maps", "ore", () -> MapHighlight.tiles, MapHighlight::tiles);
	sw("Boats on the minimap", "ico", () -> MiniMap.boats, MiniMap::boats);
	sw("Names under map markers", "ico", () -> MiniMap.markernames, MiniMap::markernames);
	sw("Names of party members on the maps", "bud", () -> MiniMap.partynames, MiniMap::partynames);
	tab("Object info");
	head("Object information", false);
	sw("Object information", "info", () -> ObjInfo.enabled, ObjInfo::enabled);
	head("It shows", false);
	for(int i = 0; i < ObjInfo.partids.length; i++) {
	    final String pid = ObjInfo.partids[i];
	    sw(ObjInfo.partnames[i], "info", () -> ObjInfo.part(pid), v -> ObjInfo.part(pid, v));
	}
	tab("Items");
	head("Quality", false);
	sw("Quality on items", "info", () -> ItemQuality.show, ItemQuality::set);
	sw("Quality in tier colours", "info", () -> ItemQuality.colored, ItemQuality::colored);
	sw("Quality of the contents on containers", "info", () -> ItemQuality.contq, ItemQuality::contq);
	for(int i = 0; i < ItemQuality.thr.length; i++) {
	    final int ti = i;
	    val(ItemQuality.tiernames[i + 1] + " from quality", "info", () -> Integer.toString(ItemQuality.thr[ti]),
		() -> ItemQuality.threshold(ti, Math.max(0, ItemQuality.thr[ti] - 5)), () -> ItemQuality.threshold(ti, ItemQuality.thr[ti] + 5));
	}
	act("Reset the quality tiers", "back", ItemQuality::resetthresholds);
	head("Icons", false);
	sw("Wear bar on item icons", "info", () -> HlWear.show, HlWear::show);
	sw("Red border on broken items", "info", () -> HlWear.broken, HlWear::broken);
	sw("Amounts on item icons (kg, litres)", "info", () -> HlAmount.show, HlAmount::show);
	sw("Progress percentage on item icons", "clock", () -> HlOpts.progpct, HlOpts::progpct);
	sw("Smelting time left on ore and bars", "clock", () -> HlOpts.smelttime, HlOpts::smelttime);
	head("Tooltips and containers", true);
	sw("Full tooltips at once", "info", () -> HlOpts.fulltt, HlOpts::fulltt);
	sw("Leave the stacking help out", "stack", () -> HlOpts.hidestackhelp, HlOpts::hidestackhelp);
	sw("Inventory buttons on small containers", "search", () -> HlOpts.smallinvbar, HlOpts::smallinvbar);
	sw("Drop held items only with Ctrl (a click walks)", "drop", () -> HlOpts.dropprot, HlOpts::dropprot);
	head("Curiosities", false);
	sw("Curiosity times in real time", "clock", () -> HlOpts.realcurio, HlOpts::realcurio);
	sw("Curiosity time left in tooltip", "clock", () -> HlOpts.curiorem, HlOpts::curiorem);
	sw("Curiosity time left on the icon", "clock", () -> HlOpts.curiometer, HlOpts::curiometer);
	sw("Learning points per hour and weight", "book", () -> HlOpts.curiolph, HlOpts::curiolph);
	tab("Interface");
	head("Action menu", false);
	sw("Show the action menu grid", "list", () -> HlOpts.showgrid, HlOpts::showgrid);
	sw("Show the category the action hotkeys are in", "list", () -> HlOpts.menupath, HlOpts::menupath);
	head("Chat", false);
	sw("[Me] before your own lines", "chat", () -> HlOpts.chatme, HlOpts::chatme);
	sw("Time before every line", "clock", () -> HlOpts.chattime, HlOpts::chattime);
	head("Flower menu", false);
	sw("Flower menu as a numbered list", "list", () -> HlOpts.flowerlist, HlOpts::flowerlist);
	sw("Ctrl+right-click picks a menu's only option", "hand", () -> HlOpts.ctrlpick, HlOpts::ctrlpick);
	head("Action bar", false);
	sw("Pouches on the action bar", "inv", () -> HlOpts.barpouches, HlOpts::barpouches);
	sw("Belt on the action bar", "stack", () -> HlOpts.barbelt, HlOpts::barbelt);
	head("Hotbars", true);
	sw("Floating hotbar with keys F1\u2013F12", "window", () -> HlOpts.fbarkeys, HlOpts::fbarkeys);
	sw("Floating hotbar without keys", "window", () -> HlOpts.fbarplain, HlOpts::fbarplain);
	sw("Lock the floating hotbars in place", "lock", () -> HlOpts.fbarlock, HlOpts::fbarlock);
	head("Status strip", false);
	sw("Always show when dewy mantle comes", "sun", () -> HlStatus.dewyalways, HlStatus::dewyalways);
	head("Movement", false);
	val("Speed at login", "next", HlOpts::defspeedname,
	    () -> HlOpts.defspeed(HlOpts.defspeed - 1), () -> HlOpts.defspeed(HlOpts.defspeed + 1));
	head("Camera", false);
	camtype(gui);
	sw("Invert sideways drag (turning)", "eye", () -> HlOpts.camflipx, HlOpts::camflipx);
	sw("Invert up/down drag (tilting)", "eye", () -> HlOpts.camflipy, HlOpts::camflipy);
	tab("Combat");
	head("Combat", false);
	sw("Auto peace", "shield", () -> CombatHelpers.autopeace, CombatHelpers::autopeace);
	sw("Re-aggro on flee", "sword", () -> CombatHelpers.reaggro, CombatHelpers::reaggro);
	sw("Show openings as colours", "burst", () -> HlOpts.simpleopenings, HlOpts::simpleopenings);
	sw("Clear my damage after a fight", "burst", () -> DamageNumbers.clearmine, DamageNumbers::clearmine);
	sw("Clear all damage after a fight", "burst", () -> DamageNumbers.clearall, DamageNumbers::clearall);
	head("Strangers", false);
	sw("Warn when an unknown player comes into view", "bud", () -> HlStrangers.on, HlStrangers::on);
	sw("Ring a bell with the warning", "bud", () -> HlStrangers.sound, HlStrangers::sound);
	tab("Automation");
	head("Drinking", false);
	sw("Auto drink", "cup", () -> AutoDrink.enabled, AutoDrink::enabled);
	val("Drink below stamina", "cup", () -> AutoDrink.threshold + "%",
	    () -> AutoDrink.threshold(AutoDrink.threshold - 5), () -> AutoDrink.threshold(AutoDrink.threshold + 5));
	val("Water search range", "drop", () -> DrinkRefill.seekrange() + " tiles",
	    () -> DrinkRefill.seekrange(Math.max(1, DrinkRefill.seekrange() - 1)), () -> DrinkRefill.seekrange(Math.min(25, DrinkRefill.seekrange() + 1)));
	text("Water tiles for refilling", "drop", DrinkRefill::tilelist, DrinkRefill::tilelist, DrinkRefill.deftiles);
	head("Auto-pick", true);
	val("Auto-pick radius", "hand", () -> String.format("%.0f tiles", AutoPick.radius),
	    () -> AutoPick.radius(AutoPick.radius - 1), () -> AutoPick.radius(AutoPick.radius + 1));
	for(int i = 0; i < AutoPick.kinds.length; i++) {
	    final String k = AutoPick.kinds[i];
	    sw("Pick " + AutoPick.kindnames[i].toLowerCase(), "hand", () -> AutoPick.kind(k), v -> AutoPick.kind(k, v));
	}
	sw("Pick only what the minimap shows", "radar", () -> AutoPick.onlyicons, AutoPick::onlyicons);
	head("Light fire", false);
	val("Light fire range", "fire", () -> String.format("%.1f tiles", LightFire.range),
	    () -> LightFire.range(LightFire.range - 0.5), () -> LightFire.range(LightFire.range + 0.5));
	text("Light fire on objects named", "fire", LightFire::targets, LightFire::targets, LightFire.deftargets);
    }

    /* A row as the command palette offers it: a switch, a choice or a
     * value, with the tab it is on. */
    public static class Setting {
	public final String name, tab, icon;
	private final Row r;

	Setting(Row r, String tab) {
	    this.r = r;
	    this.name = r.label;
	    this.icon = r.icon;
	    this.tab = tab;
	}

	/* "On"/"Off", the choice or the value. */
	public String state() {
	    if(r.on != null)
		return(r.on.get() ? "On" : "Off");
	    return((r.state != null) ? r.state.get() : null);
	}

	public boolean on() {return((r.on != null) && r.on.get());}
	public boolean adjustable() {return(r.dec != null);}
	/* Enter: switch it or go to the next choice. */
	public void click() {
	    if(r.click != null)
		r.click.run();
	}
	public void dec() {if(r.dec != null) r.dec.run();}
	public void inc() {if(r.inc != null) r.inc.run();}
    }

    /* The switches, choices and values of these rows (not the headings,
     * actions or text fields). */
    public List<Setting> catalog() {
	List<Setting> ret = new ArrayList<>();
	for(Row r : rows) {
	    if(r.head || (r.field != null) || ((r.on == null) && (r.state == null)))
		continue;
	    ret.add(new Setting(r, tabnames.get(r.tab)));
	}
	return(ret);
    }

    /* The width a row needs: icon, name, a gap and its control. Values
     * and states change, so they get some room to spare. */
    private int need(Row r) {
	int lw = HlTheme.body.strsize(r.label).x;
	if(r.head)
	    return(UI.scale(2) + HlTheme.label.strsize(r.label).x + UI.scale(30));
	int ctl;
	if(r.field != null)
	    ctl = 0;
	else if(r.on != null)
	    ctl = UI.scale(30);
	else if(r.dec != null)
	    ctl = UI.scale(18 * 2 + 12) + Math.max(HlTheme.body.strsize(r.state.get()).x + UI.scale(20), UI.scale(60));
	else if(r.state != null)
	    ctl = Math.max(HlTheme.body.strsize(r.state.get()).x + UI.scale(20), UI.scale(80));
	else
	    ctl = UI.scale(16);
	return(UI.scale(26) + lw + UI.scale(16) + ctl);
    }

    /* Lay out each tab: one column, or two when the rows do not fit in
     * one; the second column starts at a heading marked for it, or else
     * at the row where the first passes half the height. Columns are as
     * wide as their longest row needs (fonts differ between systems), and
     * fill the width of the window. */
    private void layout() {
	int colw = mincolw;
	for(Row r : rows)
	    colw = Math.max(colw, need(r));
	tabon = new Text[tabnames.size()];
	taboff = new Text[tabnames.size()];
	tabx = new int[tabnames.size() + 1];
	for(int t = 0; t < tabnames.size(); t++) {
	    tabon[t] = HlTheme.title.render(tabnames.get(t), HlTheme.hot);
	    taboff[t] = HlTheme.title.render(tabnames.get(t), HlTheme.dim);
	    tabx[t + 1] = tabx[t] + tabon[t].sz().x + UI.scale(20);
	}
	List<List<Row>> tabrows = new ArrayList<>();
	boolean[] two = new boolean[tabnames.size()];
	int[] total = new int[tabnames.size()];
	int w = tabx[tabnames.size()];
	for(int t = 0; t < tabnames.size(); t++) {
	    List<Row> l = new ArrayList<>();
	    for(Row r : rows) {
		if(r.tab == t) {
		    l.add(r);
		    total[t] += r.h();
		}
	    }
	    tabrows.add(l);
	    two[t] = total[t] > maxcol;
	    w = Math.max(w, two[t] ? ((colw * 2) + cgap) : colw);
	}
	int h = 0;
	for(int t = 0; t < tabnames.size(); t++) {
	    int cw = two[t] ? ((w - cgap) / 2) : w;
	    int x = 0, y = tabh, maxy = tabh;
	    boolean second = false;
	    for(Row r : tabrows.get(t)) {
		if(two[t] && !second && (r.newcol || ((y - tabh) >= ((total[t] + 1) / 2) && r.head))) {
		    second = true;
		    maxy = Math.max(maxy, y);
		    x = cw + cgap;
		    y = tabh;
		}
		r.c = Coord.of(x, y);
		r.w = cw;
		if(r.field != null) {
		    r.field.resize(cw - UI.scale(56));
		    r.field.c = Coord.of(x + UI.scale(26), y + rowh - UI.scale(2));
		    r.reset.c = Coord.of(x + cw - r.reset.sz.x - UI.scale(2), r.field.c.y + ((r.field.sz.y - r.reset.sz.y) / 2));
		}
		y += r.h();
	    }
	    maxy = Math.max(maxy, y);
	    h = Math.max(h, maxy);
	}
	resize(Coord.of(w, h));
	settab(Utils.clip(tab, 0, tabnames.size() - 1));
    }

    private void settab(int t) {
	tab = t;
	Utils.setprefi(tabpref, t);
	for(Row r : rows) {
	    if(r.field != null) {
		r.field.show(r.tab == t);
		r.reset.show(r.tab == t);
	    }
	}
	hover = null;
    }

    public void draw(GOut g) {
	for(int t = 0; t < tabnames.size(); t++) {
	    Text tx = (t == tab) ? tabon[t] : taboff[t];
	    g.image(tx.tex(), Coord.of(tabx[t] + ((tabx[t + 1] - tabx[t] - tx.sz().x) / 2), (tabh - UI.scale(6) - tx.sz().y) / 2));
	    if(t == tab) {
		g.chcolor(HlTheme.accent);
		g.frect(Coord.of(tabx[t] + UI.scale(4), tabh - UI.scale(8)), Coord.of(tabx[t + 1] - tabx[t] - UI.scale(8), UI.scale(2)));
		g.chcolor();
	    }
	}
	g.chcolor(HlTheme.alpha(HlTheme.edge, 120));
	g.frect(Coord.of(0, tabh - UI.scale(5)), Coord.of(sz.x, Math.max(1, UI.scale(1))));
	g.chcolor();
	for(Row r : rows) {
	    if(r.tab != tab)
		continue;
	    if(r.tx == null)
		r.tx = r.head ? HlTheme.label.render(r.label, HlTheme.dim) : HlTheme.body.render(r.label, HlTheme.text);
	    if(r.head) {
		g.image(r.tx.tex(), r.c.add(UI.scale(2), headh - r.tx.sz().y - UI.scale(4)));
		g.chcolor(HlTheme.alpha(HlTheme.edge, 160));
		g.frect(r.c.add(r.tx.sz().x + UI.scale(8), headh - UI.scale(10)), Coord.of(r.w - r.tx.sz().x - UI.scale(10), Math.max(1, UI.scale(1))));
		g.chcolor();
		continue;
	    }
	    if((r == hover) && (r.field == null)) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 28));
		g.frect(r.c, Coord.of(r.w, rowh - UI.scale(2)));
		g.chcolor();
	    }
	    boolean on = (r.on != null) && r.on.get();
	    int cy = r.c.y + ((rowh - UI.scale(2)) / 2);
	    HlIcons.draw(g, r.icon, Coord.of(r.c.x + UI.scale(12), cy), UI.scale(15), on ? HlTheme.hot : HlTheme.dim);
	    g.image(r.tx.tex(), Coord.of(r.c.x + UI.scale(26), cy - (r.tx.sz().y / 2)));
	    int rx = r.c.x + r.w - UI.scale(4);
	    if(r.on != null) {
		Coord ssz = UI.scale(26, 14), sc = Coord.of(rx - ssz.x, cy - (ssz.y / 2));
		HlDraw.field(g, sc, ssz, on ? HlDraw.darker(HlTheme.accent, 0.35) : HlTheme.slot, on ? HlTheme.accent : HlTheme.slotedge, 7);
		int kd = ssz.y - UI.scale(4);
		Coord kc = Coord.of(on ? (sc.x + ssz.x - UI.scale(2) - kd / 2) : (sc.x + UI.scale(2) + kd / 2), cy);
		g.chcolor(on ? HlTheme.hot : HlTheme.dim);
		g.fellipse(kc, Coord.of(kd / 2, kd / 2));
		g.chcolor();
	    } else if(r.field != null) {
	    } else if(r.dec != null) {
		Text st = HlTheme.body.render(r.state.get(), HlTheme.hot);
		int bs = UI.scale(18);
		HlDraw.panel(g, Coord.of(rx - bs, cy - (bs / 2)), Coord.of(bs, bs), HlDraw.lighter(HlTheme.bg, 0.1), HlTheme.bg2, HlTheme.edge, 3, false);
		HlIcons.draw(g, "plus", Coord.of(rx - (bs / 2), cy), UI.scale(10), HlTheme.text);
		int vx = rx - bs - UI.scale(4);
		g.aimage(st.tex(), Coord.of(vx, cy), 1.0, 0.5);
		int mx = vx - st.sz().x - UI.scale(4) - bs;
		HlDraw.panel(g, Coord.of(mx, cy - (bs / 2)), Coord.of(bs, bs), HlDraw.lighter(HlTheme.bg, 0.1), HlTheme.bg2, HlTheme.edge, 3, false);
		HlIcons.draw(g, "minus", Coord.of(mx + (bs / 2), cy), UI.scale(10), HlTheme.text);
		st.dispose();
	    } else if(r.state != null) {
		Text st = HlTheme.body.render(r.state.get(), HlTheme.hot);
		g.aimage(st.tex(), Coord.of(rx, cy), 1.0, 0.5);
		st.dispose();
	    } else {
		HlIcons.draw(g, "next", Coord.of(rx - UI.scale(6), cy), UI.scale(12), HlTheme.dim);
	    }
	}
	super.draw(g);
    }

    private Row at(Coord c) {
	for(Row r : rows) {
	    if((r.tab == tab) && !r.head && (r.field == null) && c.isect(r.c, Coord.of(r.w, rowh)))
		return(r);
	}
	return(null);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.propagate(this))
	    return(true);
	if((ev.b == 1) && (ev.c.y < tabh - UI.scale(4))) {
	    for(int t = 0; t < tabnames.size(); t++) {
		if((ev.c.x >= tabx[t]) && (ev.c.x < tabx[t + 1])) {
		    settab(t);
		    return(true);
		}
	    }
	}
	Row r = at(ev.c);
	if((ev.b == 1) && (r != null)) {
	    if(r.dec != null) {
		/* the right half increases, the left half of the value decreases */
		int rx = r.c.x + r.w - UI.scale(4), bs = UI.scale(18);
		int tw = HlTheme.body.strsize(r.state.get()).x;
		int mx = rx - bs - UI.scale(4) - tw - UI.scale(4) - bs;
		if(ev.c.x >= rx - bs)
		    r.inc.run();
		else if((ev.c.x >= mx) && (ev.c.x < mx + bs))
		    r.dec.run();
		return(true);
	    }
	    r.click.run();
	    return(true);
	}
	return(super.mousedown(ev));
    }

    public void mousemove(MouseMoveEvent ev) {
	hover = at(ev.c);
	super.mousemove(ev);
    }

    public boolean mousehover(MouseHoverEvent ev, boolean on) {
	if(!on)
	    hover = null;
	return(super.mousehover(ev, on));
    }
}
