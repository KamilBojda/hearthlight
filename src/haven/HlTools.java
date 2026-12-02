package haven;

import java.util.*;
import java.util.function.*;

/* The Tools window: the client's switches in two columns, as rows with an
 * icon, a name and a small switch (or a state text for multi-way ones). */
public class HlTools extends Widget {
    private final List<Row> rows = new ArrayList<>();
    private final int rowh = UI.scale(24), colw = UI.scale(250), cgap = UI.scale(14), headh = UI.scale(22);
    private Row hover = null;

    private class Row {
	final String label, icon;
	final Supplier<Boolean> on;
	final Supplier<String> state;
	final Runnable click;
	final boolean head, newcol;
	Runnable dec, inc;
	TextEntry field;
	HlIconButton reset;
	int h() {return(head ? headh : ((field != null) ? (rowh * 2) : rowh));}
	Text tx;
	Coord c;

	Row(String label, String icon, Supplier<Boolean> on, Supplier<String> state, Runnable click, boolean head, boolean newcol) {
	    this.label = label; this.icon = icon; this.on = on; this.state = state; this.click = click; this.head = head; this.newcol = newcol;
	}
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
	r.field = add(new TextEntry(colw - UI.scale(56), get.get()) {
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

    public HlTools(GameUI gui) {
	super(Coord.z);
	head("World", false);
	sw("Hide trees", "tree", () -> TreeHide.enabled, v -> TreeHide.enabled = v);
	cyc("Hitboxes", "box", TreeHide::hbname, TreeHide::cyclehb);
	sw("Object information", "info", () -> ObjInfo.enabled, ObjInfo::enabled);
	sw("Hide ground clutter", "grass", () -> HlOpts.hideflavor, HlOpts::hideflavor);
	sw("Extra radar icons", "radar", () -> Radar.enabled, Radar::enabled);
	sw("Dangerous animal rings", "ring", () -> MobRings.enabled, MobRings::enabled);
	text("Ring these animals", "ring", MobRings::species, MobRings::species, MobRings.defspecies);
	val("Ring radius", "ring", () -> String.format("%.1f tiles", MobRings.radius()),
	    () -> MobRings.radius(Math.max(0.5, MobRings.radius() - 0.5)), () -> MobRings.radius(Math.min(8, MobRings.radius() + 0.5)));
	sw("Speed pad rings", "ring", () -> Auras.speed, v -> Auras.set("speed", v));
	sw("Rabbit rings", "ring", () -> Auras.rabbit, v -> Auras.set("rabbit", v));
	sw("Critter rings", "ring", () -> Auras.critter, v -> Auras.set("critter", v));
	head("Combat", false);
	sw("Auto peace", "shield", () -> CombatHelpers.autopeace, CombatHelpers::autopeace);
	sw("Re-aggro on flee", "sword", () -> CombatHelpers.reaggro, CombatHelpers::reaggro);
	sw("Clear my damage after a fight", "burst", () -> DamageNumbers.clearmine, DamageNumbers::clearmine);
	sw("Clear all damage after a fight", "burst", () -> DamageNumbers.clearall, DamageNumbers::clearall);
	act("Clear damage numbers now", "x", DamageNumbers::clearall);
	head("Automation", true);
	sw("Auto drink", "cup", () -> AutoDrink.enabled, AutoDrink::enabled);
	val("Drink below stamina", "cup", () -> AutoDrink.threshold + "%",
	    () -> AutoDrink.threshold(AutoDrink.threshold - 5), () -> AutoDrink.threshold(AutoDrink.threshold + 5));
	val("Auto-pick radius", "hand", () -> String.format("%.0f tiles", AutoPick.radius),
	    () -> AutoPick.radius(AutoPick.radius - 1), () -> AutoPick.radius(AutoPick.radius + 1));
	for(int i = 0; i < AutoPick.kinds.length; i++) {
	    final String k = AutoPick.kinds[i];
	    sw("Pick " + AutoPick.kindnames[i].toLowerCase(), "hand", () -> AutoPick.kind(k), v -> AutoPick.kind(k, v));
	}
	sw("Pick only what the minimap shows", "radar", () -> AutoPick.onlyicons, AutoPick::onlyicons);
	val("Light fire range", "fire", () -> String.format("%.1f tiles", LightFire.range),
	    () -> LightFire.range(LightFire.range - 0.5), () -> LightFire.range(LightFire.range + 0.5));
	text("Light fire on objects named", "fire", LightFire::targets, LightFire::targets, LightFire.deftargets);
	val("Water search range", "drop", () -> DrinkRefill.seekrange() + " tiles",
	    () -> DrinkRefill.seekrange(Math.max(1, DrinkRefill.seekrange() - 1)), () -> DrinkRefill.seekrange(Math.min(25, DrinkRefill.seekrange() + 1)));
	text("Water tiles for refilling", "drop", DrinkRefill::tilelist, DrinkRefill::tilelist, DrinkRefill.deftiles);
	head("Actions", false);
	act("Light fire", "fire", () -> LightFire.run(gui));
	act("Auto-pick nearby", "hand", () -> AutoPick.run(gui));
	act("Refill all drinks", "drop", () -> DrinkRefill.run(gui));
	act("Drop junk", "trash", () -> JunkDrop.run(gui));
	act("Junk list...", "list", () -> JunkWindow.toggle(gui));
	act("Timers...", "clock", () -> TimerWindow.toggle(gui));
	head("Items", true);
	sw("Quality on items", "info", () -> ItemQuality.show, ItemQuality::set);
	sw("Quality in tier colours", "info", () -> ItemQuality.colored, ItemQuality::colored);
	for(int i = 0; i < ItemQuality.thr.length; i++) {
	    final int ti = i;
	    val(ItemQuality.tiernames[i + 1] + " from quality", "info", () -> Integer.toString(ItemQuality.thr[ti]),
		() -> ItemQuality.threshold(ti, Math.max(0, ItemQuality.thr[ti] - 5)), () -> ItemQuality.threshold(ti, ItemQuality.thr[ti] + 5));
	}
	act("Reset the quality tiers", "back", ItemQuality::resetthresholds);
	sw("Full tooltips at once", "info", () -> HlOpts.fulltt, HlOpts::fulltt);
	sw("Leave the stacking help out", "stack", () -> HlOpts.hidestackhelp, HlOpts::hidestackhelp);
	sw("Curiosity times in real time", "clock", () -> HlOpts.realcurio, HlOpts::realcurio);
	sw("Curiosity time left in tooltip", "clock", () -> HlOpts.curiorem, HlOpts::curiorem);
	sw("Curiosity time left on the icon", "clock", () -> HlOpts.curiometer, HlOpts::curiometer);
	sw("Learning points per hour and weight", "book", () -> HlOpts.curiolph, HlOpts::curiolph);
	head("Object information shows", false);
	for(int i = 0; i < ObjInfo.partids.length; i++) {
	    final String pid = ObjInfo.partids[i];
	    sw(ObjInfo.partnames[i], "info", () -> ObjInfo.part(pid), v -> ObjInfo.part(pid, v));
	}
	layout();
    }

    private void layout() {
	int x = 0, y = 0, maxy = 0;
	for(Row r : rows) {
	    if(r.newcol) {
		maxy = Math.max(maxy, y);
		x += colw + cgap;
		y = 0;
	    }
	    r.c = Coord.of(x, y);
	    if(r.field != null) {
		r.field.c = Coord.of(x + UI.scale(26), y + rowh - UI.scale(2));
		r.reset.c = Coord.of(x + colw - r.reset.sz.x - UI.scale(2), r.field.c.y + ((r.field.sz.y - r.reset.sz.y) / 2));
	    }
	    y += r.h();
	}
	resize(Coord.of(x + colw, Math.max(maxy, y)));
    }

    public void draw(GOut g) {
	for(Row r : rows) {
	    if(r.tx == null)
		r.tx = r.head ? HlTheme.label.render(r.label, HlTheme.dim) : HlTheme.body.render(r.label, HlTheme.text);
	    if(r.head) {
		g.image(r.tx.tex(), r.c.add(UI.scale(2), headh - r.tx.sz().y - UI.scale(4)));
		g.chcolor(HlTheme.alpha(HlTheme.edge, 160));
		g.frect(r.c.add(r.tx.sz().x + UI.scale(8), headh - UI.scale(10)), Coord.of(colw - r.tx.sz().x - UI.scale(10), Math.max(1, UI.scale(1))));
		g.chcolor();
		continue;
	    }
	    if((r == hover) && (r.field == null)) {
		g.chcolor(HlTheme.alpha(HlTheme.accent, 28));
		g.frect(r.c, Coord.of(colw, rowh - UI.scale(2)));
		g.chcolor();
	    }
	    boolean on = (r.on != null) && r.on.get();
	    int cy = r.c.y + ((rowh - UI.scale(2)) / 2);
	    HlIcons.draw(g, r.icon, Coord.of(r.c.x + UI.scale(12), cy), UI.scale(15), on ? HlTheme.hot : HlTheme.dim);
	    g.image(r.tx.tex(), Coord.of(r.c.x + UI.scale(26), cy - (r.tx.sz().y / 2)));
	    int rx = r.c.x + colw - UI.scale(4);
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
	    if(!r.head && (r.field == null) && c.isect(r.c, Coord.of(colw, rowh)))
		return(r);
	}
	return(null);
    }

    public boolean mousedown(MouseDownEvent ev) {
	if(ev.propagate(this))
	    return(true);
	Row r = at(ev.c);
	if((ev.b == 1) && (r != null)) {
	    if(r.dec != null) {
		/* the right half increases, the left half of the value decreases */
		int rx = r.c.x + colw - UI.scale(4), bs = UI.scale(18);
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
