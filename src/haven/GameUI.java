/*
 *  This file is part of the Haven & Hearth game client.
 *  Copyright (C) 2009 Fredrik Tolf <fredrik@dolda2000.com>, and
 *                     Björn Johannessen <johannessen.bjorn@gmail.com>
 *
 *  Redistribution and/or modification of this file is subject to the
 *  terms of the GNU Lesser General Public License, version 3, as
 *  published by the Free Software Foundation.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Other parts of this source tree adhere to other copying
 *  rights. Please see the file `COPYING' in the root directory of the
 *  source tree for details.
 *
 *  A copy the GNU Lesser General Public License is distributed along
 *  with the source tree of which this file is a part in the file
 *  `doc/LPGL-3'. If it is missing for any reason, please see the Free
 *  Software Foundation's website at <http://www.fsf.org/>, or write
 *  to the Free Software Foundation, Inc., 59 Temple Place, Suite 330,
 *  Boston, MA 02111-1307 USA
 */

package haven;

import java.util.*;
import java.util.function.*;
import java.awt.Color;
import java.awt.event.KeyEvent;
import java.awt.image.WritableRaster;
import haven.render.Location;
import static haven.Inventory.invsq;
import static haven.PType.*;

public class GameUI extends ConsoleHost implements Console.Directory, UI.Notice.Handler {
    public final String chrid, genus;
    public final long plid;
    /* The Hearthlight shell. */
    private HlRail rail;
    private HlStatus status;
    private HlVitals vitals;
    private HlCard mapcard, qqcard, fightcard, menucard;
    /* The floating hotbars: one with the F-keys, one without keys. */
    public final HlFloatBar[] fbars = new HlFloatBar[2];
    private boolean fbplaced = false;
    private HlMenuPath menupath;
    private HlActionBar bar;
    private HlPalette palette;
    private Widget party;
    public Equipory equipory;
    private HlTasks.Card taskcard;
    private Window toolswnd;
    private final List<Window> docked = new ArrayList<>();
    /* The windows opened from the rail, by name, and which of them float. */
    private final Map<Window, String> managed = new LinkedHashMap<>();
    private final Set<Window> floating = new HashSet<>();
    private final Map<Window, Coord> dockpos = new HashMap<>();
    private boolean olclaim = false, olvil = false, olrlm = false;
    public Widget portrait;
    public MenuGrid menu;
    public MapView map;
    public GobIcon.Settings iconconf;
    public MiniMap mmap;
    public Fightview fv;
    private List<Widget> meters = new LinkedList<Widget>();
    private Text lastmsg;
    private double msgtime;
    private Window invwnd, equwnd, makewnd, iconwnd;
    private Coord makewndc = Utils.getprefc("makewndc", new Coord(400, 200));
    public Inventory maininv;
    public CharWnd chrwdg;
    public MapWnd mapfile;
    private Widget qqview;
    public BuddyWnd buddies;
    private Zergwnd zerg;
    public HelpWnd help;
    public OptWnd opts;
    public Collection<DraggedItem> hand = new LinkedList<DraggedItem>();
    public WItem vhand;
    public ChatUI chat;
    public ChatUI.Channel syslog;
    public Progress prog = null;
    private boolean afk = false;
    public BeltSlot[] belt = new BeltSlot[144];
    public Belt beltwdg;
    public final Map<Integer, String> polowners = new HashMap<Integer, String>();
    public Bufflist buffs;

    public static abstract class BeltSlot {
	public final int idx;

	public BeltSlot(int idx) {
	    this.idx = idx;
	}

	public abstract void draw(GOut g);
	public abstract void use(MenuGrid.Interaction iact);
    }

    private static final OwnerContext.ClassResolver<ResBeltSlot> beltctxr = new OwnerContext.ClassResolver<ResBeltSlot>()
	.add(GameUI.class, slot -> slot.wdg())
	.add(Glob.class, slot -> slot.wdg().ui.sess.glob)
	.add(Session.class, slot -> slot.wdg().ui.sess);
    public class ResBeltSlot extends BeltSlot implements GSprite.Owner, RandomSource {
	public final ResData rdt;

	public ResBeltSlot(int idx, ResData rdt) {
	    super(idx);
	    this.rdt = rdt;
	}

	private GSprite spr = null;
	public GSprite spr() {
	    GSprite ret = this.spr;
	    if(ret == null)
		ret = this.spr = GSprite.create(this, rdt.res.get(), new MessageBuf(rdt.sdt));
	    return(ret);
	}

	public void draw(GOut g) {
	    try {
		spr().draw(g);
	    } catch(Loading l) {}
	}

	public void use(MenuGrid.Interaction iact) {
	    Object[] args = {idx, iact.btn, iact.modflags};
	    if(iact.mc != null) {
		args = Utils.extend(args, iact.mc.floor(OCache.posres));
		if(iact.click != null)
		    args = Utils.extend(args, iact.click.clickargs());
	    }
	    GameUI.this.wdgmsg("belt", args);
	}

	public Resource getres() {return(rdt.res.get());}
	public Random mkrandoom() {return(new Random(System.identityHashCode(this)));}
	public <T> T context(Class<T> cl) {return(beltctxr.context(cl, this));}
	private GameUI wdg() {return(GameUI.this);}
    }

    /* A hotbar slot the server keeps as text: one of Hearthlight's menu
     * buttons, found by name once the menu is there; others' text is left
     * empty. */
    public class StrBeltSlot extends BeltSlot {
	public final String data;
	private MenuGrid.Pagina pag = null;

	public StrBeltSlot(int idx, String data) {
	    super(idx);
	    this.data = data;
	}

	private MenuGrid.Pagina pag() {
	    if(pag == null)
		pag = HlMenu.fromslot(menu, data);
	    return(pag);
	}

	public void draw(GOut g) {
	    MenuGrid.Pagina p = pag();
	    if(p == null)
		return;
	    try {
		MenuGrid.PagButton btn = p.button();
		btn.draw(g, btn.spr());
	    } catch(Loading l) {
	    }
	}

	public void use(MenuGrid.Interaction iact) {
	    MenuGrid.Pagina p = pag();
	    if(p == null)
		return;
	    try {
		p.scm.use(p.button(), iact, false);
	    } catch(Loading l) {
	    }
	}
    }

    public static class PagBeltSlot extends BeltSlot {
	public final MenuGrid.Pagina pag;

	public PagBeltSlot(int idx, MenuGrid.Pagina pag) {
	    super(idx);
	    this.pag = pag;
	}

	public void draw(GOut g) {
	    try {
		MenuGrid.PagButton btn = pag.button();
		btn.draw(g, btn.spr());
	    } catch(Loading l) {
	    }
	}

	public void use(MenuGrid.Interaction iact) {
	    try {
		pag.scm.use(pag.button(), iact, false);
	    } catch(Loading l) {
	    }
	}

	public static MenuGrid.Pagina resolve(MenuGrid scm, Indir<Resource> resid) {
	    Resource res = resid.get();
	    Resource.AButton act = res.layer(Resource.action);
	    /* XXX: This is quite a hack. Is there a better way? */
	    if((act != null) && (act.ad.length == 0))
		return(scm.paginafor(res.indir()));
	    return(scm.paginafor(resid));
	}
    }

    /* XXX: Remove me */
    public BeltSlot mkbeltslot(int idx, ResData rdt) {
	Resource res = rdt.res.get();
	Resource.AButton act = res.layer(Resource.action);
	if(act != null) {
	    if(act.ad.length == 0)
		return(new PagBeltSlot(idx, menu.paginafor(res.indir())));
	    return(new PagBeltSlot(idx, menu.paginafor(rdt.res)));
	}
	return(new ResBeltSlot(idx, rdt));
    }

    public abstract class Belt extends Widget implements DTarget, DropTarget {
	public Belt(Coord sz) {
	    super(sz);
	}

	public void act(int idx, MenuGrid.Interaction iact) {
	    if(belt[idx] != null)
		belt[idx].use(iact);
	}

	public void keyact(int slot) {
	    if(map != null) {
		BeltSlot si = belt[slot];
		Coord mvc = map.rootxlate(ui.mc);
		if(mvc.isect(Coord.z, map.sz)) {
		    map.new Hittest(mvc) {
			    protected void hit(Coord pc, Coord2d mc, ClickData inf) {
				act(slot, new MenuGrid.Interaction(1, ui.modflags(), mc, inf));
			    }
			    
			    protected void nohit(Coord pc) {
				act(slot, new MenuGrid.Interaction(1, ui.modflags()));
			    }
			}.run();
		}
	    }
	}

	public abstract int beltslot(Coord c);

	public boolean mousedown(MouseDownEvent ev) {
	    int slot = beltslot(ev.c);
	    if(slot != -1) {
		if(ev.b == 1)
		    act(slot, new MenuGrid.Interaction(1, ui.modflags()));
		if(ev.b == 3)
		    GameUI.this.wdgmsg("setbelt", slot, null);
		return(true);
	    }
	    return(super.mousedown(ev));
	}

	public boolean drop(Coord c, Coord ul) {
	    int slot = beltslot(c);
	    if(slot != -1) {
		GameUI.this.wdgmsg("setbelt", slot, 0);
		return(true);
	    }
	    return(false);
	}

	public boolean iteminteract(Coord c, Coord ul) {return(false);}

	public boolean dropthing(Coord c, Object thing) {
	    int slot = beltslot(c);
	    if(slot != -1) {
		if(thing instanceof MenuGrid.Pagina) {
		    MenuGrid.Pagina pag = (MenuGrid.Pagina)thing;
		    if(pag instanceof HlMenu.Pag) {
			/* Hearthlight's own: the server keeps it as text */
			GameUI.this.wdgmsg("setbelt", slot, "str", "pag:" + ((Resource.Named)pag.res).name);
			return(true);
		    }
		    try {
			if(pag.id instanceof Indir)
			    GameUI.this.wdgmsg("setbelt", slot, "res", pag.res().name);
			else
			    GameUI.this.wdgmsg("setbelt", slot, "pag", pag.id);
		    } catch(Loading l) {
		    }
		    return(true);
		}
	    }
	    return(false);
	}
    }
    
    @RName("gameui")
    public static class $_ implements Factory {
	public Widget create(UI ui, Object[] args) {
	    String chrid = (String)args[0];
	    long plid = Utils.uiv(args[1]);
	    String genus = "";
	    if(args.length > 2)
		genus = (String)args[2];
	    return(new GameUI(chrid, plid, genus));
	}
    }
    
    public GameUI(String chrid, long plid, String genus) {
	this.chrid = chrid;
	this.plid = plid;
	this.genus = genus;
	setcanfocus(true);
	setfocusctl(true);
	chat = add(new ChatUI());
	chat.show(Utils.getprefb("chatvis", true));
	syslog = chat.add(new ChatUI.Log("System"));
	portrait = add(Frame.with(new Avaview(Avaview.dasz, plid, "avacam"), false), Coord.of(-10000, -10000));
	portrait.hide();
	status = add(new HlStatus());
	vitals = add(new HlVitals(this));
	buffs = add(new Bufflist());
	mapcard = add(new HlCard(null));
	qqcard = add(new HlCard("Objectives"));
	qqcard.hide();
	fightcard = add(new HlCard(null));
	fightcard.hide();
	/* The action menu grid: hidden unless chosen (its hotkeys work either way). */
	menucard = add(new HlCard(null));
	menucard.hide();
	menupath = add(new HlMenuPath(this));
	bar = add(new HlActionBar(this));
	beltwdg = bar;
	/* Belt pages 11 and 12, which the main bar does not reach: the F-key
	 * bar on 12, the other on 11, where other clients (KamiClient) keep
	 * them, so a belt set up there carries over. */
	fbars[0] = add(new HlFloatBar(this, 0, true, 11));
	fbars[1] = add(new HlFloatBar(this, 1, false, 10));
	for(HlFloatBar fb : fbars)
	    fb.hide();
	List<HlRail.Item> ri = new ArrayList<>();
	ri.add(new HlRail.Item("inv", "Inventory (Tab)", () -> wndstate(invwnd), () -> dockwnd(invwnd)));
	ri.add(new HlRail.Item("equ", "Equipment (Ctrl+E)", () -> wndstate(equwnd), () -> dockwnd(equwnd)));
	ri.add(new HlRail.Item("chr", "Character (Ctrl+T)", () -> wndstate(chrwdg), () -> dockwnd(chrwdg)));
	ri.add(new HlRail.Item("bud", "Kith & Kin (Ctrl+B)", () -> wndstate(zerg), () -> dockwnd(zerg)));
	ri.add(new HlRail.Item("hammer", "Crafting", () -> (CraftWindow.get() != null) && CraftWindow.get().visible(), () -> CraftWindow.toggle(this)));
	ri.add(new HlRail.Item("map", "Map (Ctrl+A)", () -> wndstate(mapfile), this::togglemap));
	ri.add(new HlRail.Item("tools", "Tools", () -> wndstate(toolswnd), this::toggletools));
	ri.add(new HlRail.Item("opt", "Options (Ctrl+O)", () -> wndstate(opts), () -> dockwnd(opts)));
	rail = add(new HlRail(ri));
	opts = add(new OptWnd());
	opts.hide();
	zerg = add(new Zergwnd(), Utils.getprefc("wndc-zerg", UI.scale(new Coord(187, 50))));
	zerg.hide();
	toolswnd = add(new Hidewnd(Coord.z, "Tools"), Coord.z);
	toolswnd.add(new HlTools(this), Coord.z);
	toolswnd.pack();
	toolswnd.hide();
	manage(zerg, "kin");
	manage(opts, "opt");
	manage(toolswnd, "tools");
	taskcard = add(new HlTasks.Card());
	palette = add(new HlPalette(this, hlcmds = commands()));
	palette.hide();
    }

    /* The commands that the palette offers besides the actions; also in
     * the game menu's Hearthlight folder (HlMenu). */
    private List<HlPalette.Command> hlcmds = Collections.emptyList();
    private List<HlPalette.Command> commands() {
	List<HlPalette.Command> l = new ArrayList<>();
	l.add(new HlPalette.Command("Inventory", "inv", "Window", () -> dockwnd(invwnd)));
	l.add(new HlPalette.Command("Equipment", "equ", "Window", () -> dockwnd(equwnd)));
	l.add(new HlPalette.Command("Character sheet", "chr", "Window", () -> dockwnd(chrwdg)));
	l.add(new HlPalette.Command("Kith & Kin", "bud", "Window", () -> dockwnd(zerg)));
	l.add(new HlPalette.Command("Map", "map", "Window", this::togglemap));
	l.add(new HlPalette.Command("Options", "opt", "Window", () -> dockwnd(opts)));
	l.add(new HlPalette.Command("Icon settings", "ico", "Window", this::toggleicons));
	l.add(new HlPalette.Command("Chat", "chat", "Toggle", this::togglechat));
	l.add(new HlPalette.Command("Personal claims", "claim", "Overlay", () -> olclaim = toggleol("cplot", !olclaim)).on(() -> olclaim));
	l.add(new HlPalette.Command("Village claims", "vil", "Overlay", () -> olvil = toggleol("vlg", !olvil)).on(() -> olvil));
	l.add(new HlPalette.Command("Provinces", "rlm", "Overlay", () -> olrlm = toggleol("prov", !olrlm)).on(() -> olrlm));
	l.add(new HlPalette.Command("Tools", "tools", "Window", this::toggletools));
	l.add(new HlPalette.Command("Next camera type", "eye", "Camera", () -> HlKeys.nextcam(this)));
	l.add(new HlPalette.Command("Action menu grid", "list", "Toggle", () -> HlOpts.showgrid(!HlOpts.showgrid)).on(() -> HlOpts.showgrid));
	l.add(new HlPalette.Command("Hide trees", "tree", "Tool", () -> HlKeys.toggletrees(this)).on(() -> TreeHide.enabled).menu());
	l.add(new HlPalette.Command("Hitboxes", "box", "Tool", () -> HlKeys.cyclehitboxes(this)).menu());
	l.add(new HlPalette.Command("Object information", "info", "Tool", () -> HlKeys.toggleobjinfo(this)).on(() -> ObjInfo.enabled).menu());
	l.add(new HlPalette.Command("Clear damage numbers", "burst", "Tool", () -> HlKeys.cleardmg(this)).in("Combat").menu());
	l.add(new HlPalette.Command("Light fire", "fire", "Tool", () -> LightFire.run(this)).menu());
	l.add(new HlPalette.Command("Auto-pick nearby", "hand", "Tool", () -> AutoPick.run(this)).menu());
	l.add(new HlPalette.Command("Refill all drinks", "drop", "Tool", () -> DrinkRefill.run(this)).menu());
	l.add(new HlPalette.Command("Drop junk", "trash", "Tool", () -> JunkDrop.run(this)).menu());
	l.add(new HlPalette.Command("Junk list", "list", "Window", () -> JunkWindow.toggle(this)).menu());
	l.add(new HlPalette.Command("Crafting window", "hammer", "Window", () -> CraftWindow.toggle(this)).menu());
	l.add(new HlPalette.Command("Recipe book", "book", "Window", () -> CraftWindow.open(this, CraftWindow.TAB_BOOK)).when(() -> HlOpts.expbook).menu());
	l.add(new HlPalette.Command("Craft the recipe book", "book", "Tool", () -> BookCraft.craftbook(this)).when(() -> HlOpts.expbook).menu());
	l.add(new HlPalette.Command("Ingredient groups", "list", "Window", () -> GroupsWindow.toggle(this)).when(() -> HlOpts.expbook).menu());
	l.add(new HlPalette.Command("Timers", "clock", "Window", () -> TimerWindow.toggle(this)).menu());
	l.add(new HlPalette.Command("Chunk grid on the maps", "grid", "Toggle", () -> MapHighlight.grid(!MapHighlight.grid)).on(() -> MapHighlight.grid));
	l.add(new HlPalette.Command("View distance on the maps", "eye", "Toggle", () -> MapHighlight.view(!MapHighlight.view)).on(() -> MapHighlight.view));
	l.add(new HlPalette.Command("Highlight tiles on the maps", "ore", "Toggle", () -> MapHighlight.toggletiles(this)).on(() -> MapHighlight.tiles));
	l.add(new HlPalette.Command("Map highlights", "ore", "Window", () -> MapTilesWindow.toggle(this)));
	l.add(new HlPalette.Command("Floating hotbar with F-keys", "window", "Toggle", () -> HlOpts.fbarkeys(!HlOpts.fbarkeys)).on(() -> HlOpts.fbarkeys));
	l.add(new HlPalette.Command("Floating hotbar without keys", "window", "Toggle", () -> HlOpts.fbarplain(!HlOpts.fbarplain)).on(() -> HlOpts.fbarplain));
	l.add(new HlPalette.Command("Lock the floating hotbars", "lock", "Toggle", () -> HlOpts.fbarlock(!HlOpts.fbarlock)).on(() -> HlOpts.fbarlock));
	l.add(new HlPalette.Command("Flat terrain", "grid", "Toggle", () -> HlOpts.flatterrain(!HlOpts.flatterrain)).on(() -> HlOpts.flatterrain).menu());
	l.add(new HlPalette.Command("Mine support coverage", "home", "Toggle", () -> HlCover.on(!HlCover.on)).on(() -> HlCover.on).in("Mining").menu());
	l.add(new HlPalette.Command("Minesweeper numbers", "ore", "Toggle", () -> HlSweeper.on(!HlSweeper.on)).on(() -> HlSweeper.on).in("Mining").menu());
	l.add(new HlPalette.Command("Minesweeper: mark tiles", "ore", "Action", () -> {if(map != null) HlSweeper.marking(map, !HlSweeper.marking);}).on(() -> HlSweeper.marking).in("Mining").menu());
	l.add(new HlPalette.Command("Minesweeper: export marks...", "ore", "Action", () -> HlSweeper.export(this)).in("Mining"));
	l.add(new HlPalette.Command("Minesweeper: import marks...", "ore", "Action", () -> HlSweeper.imp(this)).in("Mining"));
	l.add(new HlPalette.Command("Drink", "cup", "Tool", () -> HlKeys.drink(this)));
	l.add(new HlPalette.Command("Lock study", "lock", "Toggle", () -> HlOpts.studylock(!HlOpts.studylock)).on(() -> HlOpts.studylock));
	l.add(new HlPalette.Command("Use the nearest doorway", "door", "Tool", () -> HlDoor.run(this)).menu());
	l.add(new HlPalette.Command("Open or close the nearest gate", "home", "Tool", () -> HlGate.run(this)).menu());
	l.add(new HlPalette.Command("Mount the nearest horse", "next", "Tool", () -> HlMount.run(this)).menu());
	for(int i = 0; i < HlKeys.kb_deck.length; i++) {
	    final int d = i;
	    l.add(new HlPalette.Command("Combat deck " + (i + 1), "sword", "Combat", () -> HlKeys.deck(this, d)).menu());
	}
	l.add(new HlPalette.Command("Quality on items", "info", "Toggle", () -> {
		    ItemQuality.set(!ItemQuality.show);
		    ui.msg("Item quality: " + (ItemQuality.show ? "shown" : "hidden") + ".", Color.WHITE, null);
		}).on(() -> ItemQuality.show));
	l.add(new HlPalette.Command("Auto drink", "cup", "Toggle", () -> {
		    AutoDrink.enabled(!AutoDrink.enabled);
		    ui.msg("Auto drink: " + (AutoDrink.enabled ? "on" : "off") + ".", Color.WHITE, null);
		}).on(() -> AutoDrink.enabled).menu());
	l.add(new HlPalette.Command("Hide interface", "eye", "Toggle", this::toggleui));
	l.add(new HlPalette.Command("Switch character", "chr", "Session", () -> act("lo", "cs")));
	l.add(new HlPalette.Command("Log out", "x", "Session", () -> act("lo")));
	return(l);
    }

    public List<Widget> meterlist() {
	return(meters);
    }

    /* The fill (0 to 1) of the first status meter whose resource ends with the given text. */
    public double meterfill(String suffix) {
	for(Widget m : meters) {
	    if(m instanceof IMeter) {
		try {
		    if(((IMeter)m).bg.get().name.endsWith(suffix)) {
			List<LayerMeter.Meter> l = ((IMeter)m).meters;
			return(l.isEmpty() ? 0 : l.get(0).a);
		    }
		} catch(Loading e) {
		}
	    }
	}
	return(0);
    }

    /* The claim and province overlays, by name: claim, vil or rlm. */
    boolean olstate(String nm) {
	return(nm.equals("claim") ? olclaim : nm.equals("vil") ? olvil : olrlm);
    }

    void oltoggle(String nm) {
	if(nm.equals("claim"))
	    olclaim = toggleol("cplot", !olclaim);
	else if(nm.equals("vil"))
	    olvil = toggleol("vlg", !olvil);
	else
	    olrlm = toggleol("prov", !olrlm);
    }

    private boolean toggleol(String tag, boolean a) {
	if(map != null) {
	    if(a)
		map.enol(tag);
	    else
		map.disol(tag);
	}
	return(a);
    }

    public void palette(boolean show) {
	if(show)
	    palette.open();
	else
	    palette.close();
    }

    private void opencraft() {
	palette.open();
	if(menu != null) {
	    for(MenuGrid.PagButton b : menu.children((MenuGrid.Pagina)null)) {
		try {
		    if(b.name().equalsIgnoreCase("Craft")) {
			paletteScope(b.pag);
			break;
		    }
		} catch(Loading l) {
		}
	    }
	}
    }

    private void paletteScope(MenuGrid.Pagina p) {
	palette.scope(p);
    }

    /* The crafting panel that is open, if any. */
    public Makewindow makewindow() {
	CraftWindow cw = CraftWindow.get();
	if((cw != null) && cw.visible() && (cw.mk != null))
	    return(cw.mk);
	if(makewnd == null)
	    return(null);
	for(Widget w = makewnd.child; w != null; w = w.next) {
	    if(w instanceof Makewindow)
		return((Makewindow)w);
	}
	return(null);
    }

    void toggletools() {
	dockwnd(toolswnd);
    }

    void togglemap() {
	togglewnd(mapfile);
	if(mapfile != null)
	    Utils.setprefb("wndvis-map", mapfile.visible());
    }

    void toggleicons() {
	if(iconconf == null)
	    return;
	if(iconwnd == null) {
	    iconwnd = new GobIcon.SettingsWindow(iconconf).reqclose(() -> {
		    if(iconwnd != null)
			iconwnd.reqdestroy();
		    iconwnd = null;
		});
	    fitwdg(GameUI.this.add(iconwnd, Utils.getprefc("wndc-icon", new Coord(200, 200))));
	} else {
	    iconwnd.reqclose();
	}
    }

    private void togglechat() {
	if(chat.targetshow) {
	    chat.sshow(false);
	} else {
	    chat.sshow(true);
	    setfocus(chat);
	}
	Utils.setprefb("chatvis", chat.targetshow);
	hllayout();
    }

    /* Open a window docked next to the rail, or close it. A docked window
     * that is dragged away floats from then on, until it is opened from
     * the rail again. */
    Window invwnd() {
	return(invwnd);
    }

    void dockwnd(Window wnd) {
	if(wnd == null)
	    return;
	if(wnd.visible()) {
	    wnd.hide();
	    return;
	}
	if(!floating.contains(wnd) && !docked.contains(wnd))
	    docked.add(wnd);
	dockpos.remove(wnd);
	if(floating.contains(wnd))
	    fitwdg(wnd);
	wnd.show();
	wnd.raise();
	setfocus(wnd);
	docklayout();
    }

    private void docklayout() {
	if(rail == null)
	    return;
	int x = rail.c.x + rail.sz.x + HlTheme.gap, y = rail.c.y;
	for(Window w : new ArrayList<>(docked)) {
	    if(w.parent == null) {
		docked.remove(w);
		continue;
	    }
	    if(!w.visible())
		continue;
	    Coord had = dockpos.get(w);
	    if((had != null) && (had.dist(w.c) > UI.scale(16))) {
		docked.remove(w);
		dockpos.remove(w);
		if(managed.containsKey(w))
		    floating.add(w);
		continue;
	    }
	    Coord want = Coord.of(x, y);
	    w.c = want;
	    dockpos.put(w, want);
	    x += w.sz.x + HlTheme.gap;
	}
    }

    /* A floating window let go of next to the rail docks again. */
    private void redock() {
	int edge = rail.c.x + rail.sz.x + HlTheme.gap + UI.scale(24);
	for(Window w : new ArrayList<>(floating)) {
	    if((w.parent == null) || !w.visible() || w.dragging())
		continue;
	    if((w.c.x <= edge) && (w.c.y + w.sz.y > rail.c.y) && (w.c.y < rail.c.y + rail.sz.y)) {
		floating.remove(w);
		if(!docked.contains(w))
		    docked.add(w);
		dockpos.remove(w);
	    }
	}
    }

    /* Start a rail window the way it was left: docked or floating, open or not. */
    private void manage(Window w, String id) {
	managed.put(w, id);
	String mode = Utils.getpref("hl-wndmode-" + id, "d");
	Coord pos = Utils.getprefc("hl-wndc-" + id, null);
	if(mode.equals("f") && (pos != null)) {
	    floating.add(w);
	    w.c = pos;
	    fitwdg(w);
	} else {
	    /* Keep the docked order of the last session. */
	    List<String> order = Utils.getprefsl("hl-docked", new String[0]);
	    int idx = order.indexOf(id), at = docked.size();
	    if(idx >= 0) {
		for(int i = 0; i < docked.size(); i++) {
		    int oi = order.indexOf(managed.get(docked.get(i)));
		    if((oi < 0) || (oi > idx)) {
			at = i;
			break;
		    }
		}
	    }
	    docked.add(at, w);
	}
	if(Utils.getprefb("hl-wndvis-" + id, false))
	    w.show();
	else
	    w.hide();
    }

    /* Place the shell around the edges of the screen. */
    public void hllayout() {
	if((rail == null) || (sz.x == 0))
	    return;
	int m = HlTheme.marg, gap = HlTheme.gap;
	status.c = Coord.of((sz.x - status.sz.x) / 2, m);
	vitals.c = Coord.of(m, m);
	buffs.c = Coord.of(m, vitals.c.y + vitals.sz.y + gap);
	if(party != null)
	    party.c = Coord.of(m, buffs.c.y + Math.max(buffs.sz.y, UI.scale(36)) + gap);
	rail.c = Coord.of(m, Math.max(UI.scale(170), (sz.y - rail.sz.y) / 2 - UI.scale(60)));
	int rx = sz.x - m, ry = m;
	if(uimode != 2)
	    fightcard.show((fv != null) && !fv.lsrel.isEmpty());
	for(HlCard c : new HlCard[] {mapcard, fightcard}) {
	    if((c.cont == null) || !c.visible())
		continue;
	    c.c = Coord.of(rx - c.sz.x, ry);
	    ry += c.sz.y + gap;
	}
	int cw = Math.min(UI.scale(440), sz.x / 3);
	chat.resize(cw);
	chat.move(Coord.of(m, sz.y - m));
	int bx = (sz.x - bar.sz.x) / 2;
	if(chat.visible())
	    bx = Math.max(bx, m + cw + gap);
	bar.c = Coord.of(Math.min(bx, sz.x - bar.sz.x - m), sz.y - bar.sz.y - m);
	/* The objectives sit above the chat, where there is room for their width. */
	int qy = chat.visible() ? chat.c.y : sz.y - m;
	qqcard.c = Coord.of(m, qy - qqcard.sz.y - gap);
	redock();
	palette.c = Coord.of((sz.x - palette.sz.x) / 2, (int)(sz.y * 0.16));
	taskcard.c = Coord.of(bar.c.x + ((bar.sz.x - taskcard.sz.x) / 2), bar.c.y - taskcard.sz.y - HlTheme.gap);
	if(menucard.cont != null) {
	    menucard.show(HlOpts.showgrid && (uimode != 2));
	    menucard.c = Coord.of(sz.x - menucard.sz.x - m, sz.y - menucard.sz.y - m);
	}
	menupath.c = Coord.of(bar.c.x, bar.c.y - menupath.sz.y - HlTheme.gap);
	fbarlayout();
	docklayout();
    }

    /* The floating hotbars where they were left, or at first above the
     * action bar, one over the other; always on the screen. */
    private void fbarlayout() {
	if(!fbplaced && (sz.x > 0) && (sz.y > 0)) {
	    int y = bar.c.y - UI.scale(48);
	    for(HlFloatBar fb : fbars) {
		y -= fb.sz.y + HlTheme.gap;
		if(!fb.load()) {
		    /* kept by an older version as a point from the top left */
		    Coord old = Utils.getprefc("hl-fbar" + fb.id + "-c", null);
		    fb.c = (old != null) ? old : Coord.of(bar.c.x, y);
		    fb.keepin();
		    fb.anchor(old != null);
		}
	    }
	    fbplaced = true;
	}
	for(HlFloatBar fb : fbars) {
	    boolean want = (fb.keys ? HlOpts.fbarkeys : HlOpts.fbarplain) && (uimode != 2);
	    if(fb.visible() != want)
		fb.show(want);
	    fb.place();
	}
    }

    protected void attached() {
	iconconf = loadiconconf();
	super.attached();
    }

    protected void added() {
	resize(parent.sz);
	ui.cons.out = new java.io.PrintWriter(new java.io.Writer() {
		StringBuilder buf = new StringBuilder();
		
		public void write(char[] src, int off, int len) {
		    List<String> lines = new ArrayList<String>();
		    synchronized(this) {
			buf.append(src, off, len);
			int p;
			while((p = buf.indexOf("\n")) >= 0) {
			    String ln = buf.substring(0, p).replace("\t", "        ");
			    lines.add(ln);
			    buf.delete(0, p + 1);
			}
		    }
		    for(String ln : lines) {
			syslog.append(ln, Color.WHITE);
		    }
		}
		
		public void close() {}
		public void flush() {}
	    });
	Debug.log = ui.cons.out;
	opts.c = sz.sub(opts.sz).div(2);
    }

    public void dispose() {
	savewndpos();
	Debug.log = new java.io.PrintWriter(System.err);
	ui.cons.clearout();
	super.dispose();
    }
    
    public static class Hidewnd extends Window {
	public Hidewnd(Coord sz, String cap, boolean lg) {
	    super(sz, cap, lg);
	}

	public Hidewnd(Coord sz, String cap) {
	    super(sz, cap);
	}

	public void reqclose() {
	    hide();
	}
    }

    public static class Zergwnd extends Hidewnd {
	public final Tabs tabs = new Tabs(Coord.z, Coord.z, this);
	public final TButton kin;
	public final Collection<PTab<Category>> types = new ArrayList<>();

	public static class Category extends Widget {
	    public final String id;
	    public final List<Polity> pols = new ArrayList<>();
	    public final Widget cap;
	    public Widget sel = null;
	    private Coord polc = Coord.z;

	    public Category(String id, String name) {
		this.id = id;
		cap = add(new Img(CharWnd.catf.render(name).tex()));
	    }

	    public class Selector extends SDropBox<Polity, Widget> {
		public Selector() {
		    super(BuddyWnd.width, UI.scale(75), Polity.nmf.height());
		    for(Widget ch : Category.this.children()) {
			if((ch instanceof Polity) && ch.visible()) {
			    super.change((Polity)ch);
			    break;
			}
		    }
		}

		protected List<Polity> items() {return(pols);}
		protected Widget makeitem(Polity pol, int idx, Coord sz) {
		    return(TextItem.of(sz, Polity.nmf, () -> pol.name));
		}

		public void change(Polity pol) {
		    super.change(pol);
		    select(pol);
		}
	    }

	    private void updsel() {
		if(sel != null)
		    sel.destroy();
		if(pols.isEmpty()) {
		    sel = null;
		} else if(pols.size() == 1) {
		    sel = new Label(pols.get(0).name, Polity.nmf);
		} else {
		    sel = new Selector();
		}
		Coord c = cap.pos("bl").adds(0, 2);
		if(sel != null)
		    c = add(sel, c).pos("bl").adds(0, 5);
		if(!Utils.eq(c, polc)) {
		    polc = c;
		    for(Polity pol : pols)
			pol.move(polc);
		    pack();
		}
	    }

	    public void select(Polity sel) {
		for(Polity pol : pols)
		    pol.show(pol == sel);
		pack();
	    }

	    public void cresize(Widget ch) {
		pack();
	    }

	    public void addpol(Polity p) {
		pols.add(add(p));
		if(sel != null)
		    p.move(polc);
		select(p);
		updsel();
	    }

	    public void cdestroy(Widget w) {
		if(pols.contains(w)) {
		    pols.remove(w);
		    updsel();
		    if(pols.isEmpty()) {
			destroy();
		    } else {
			if(w.visible) {
			    if(pols.size() > 1)
				((Selector)sel).change(pols.get(0));
			    else
				pols.get(0).show(true);
			}
		    }
		}
	    }
	}

	class PTab<W extends Widget> extends Tabs.Tab {
	    public final W main;
	    public final TButton tb;

	    public PTab(W main, TButton tb) {
		tabs.super();
		this.main = main;
		this.tb = tb;
	    }

	    public void cdestroy(Widget w) {
		if(w == main) {
		    destroy();
		    tb.destroy();
		    Zergwnd.this.types.remove(this);
		    repack();
		    if(tabs.curtab == this) {
			tabs.showtab(kin.tab);
			repack();
		    }
		}
	    }

	    public void cresize(Widget ch) {
		repack();
	    }
	}

	class TButton extends IButton {
	    public final Resource.Image upimg;
	    public PTab tab = null;

	    TButton(String nm) {
		super("gfx/hud/buttons/" + nm, "u", "d", null);
		upimg = Resource.loadrimg("gfx/hud/buttons/" + nm + "u");
		Resource.Tooltip tt = upimg.getres().layer(Resource.tooltip);
		if(tt != null)
		    settip(tt.t);
	    }

	    public void click() {
		if(tab != null) {
		    tabs.showtab(tab);
		    repack();
		}
	    }

	    protected void depress() {
		ui.sfx(Button.clbtdown.stream());
	    }

	    protected void unpress() {
		ui.sfx(Button.clbtup.stream());
	    }
	}

	Zergwnd() {
	    super(Coord.z, "Kith & Kin", true);
	    kin = add(new TButton("kin"));
	    kin.tooltip = Text.render("Kin");
	}

	private void repack() {
	    tabs.indpack();
	    kin.move(Coord.of(0, tabs.curtab.contentsz().y + UI.scale(20)));
	    List<TButton> pbtns = new ArrayList<>();
	    for(Widget ch : children()) {
		if((ch instanceof TButton) && (ch != kin))
		    pbtns.add((TButton)ch);
	    }
	    pbtns.sort((a, b) -> a.upimg.z - b.upimg.z);
	    Widget lf = kin, prev = lf;
	    int x = 1;
	    for(TButton pbtn : pbtns) {
		if(x < 3) {
		    pbtn.move(prev.pos("ur").adds(10, 0));
		    prev = pbtn;
		    x++;
		} else {
		    pbtn.move(lf.pos("bl").adds(0, 10));
		    lf = prev = pbtn;
		    x = 0;
		}
	    }
	    this.pack();
	}

	public <W extends Widget> PTab<W> ntab(W ch, TButton tb) {
	    PTab<W> tab = add(new PTab<>(ch, tb), tabs.c);
	    tab.add(ch, Coord.z);
	    tb.tab = tab;
	    repack();
	    return(tab);
	}

	private PTab<Category> getptab(String name) {
	    PTab<Category> tab = null;
	    for(PTab<Category> cur : types) {
		if(Utils.eq(cur.main.id, name)) {
		    tab = cur;
		    break;
		}
	    }
	    if(tab == null) {
		TButton tb = add(new TButton(name));
		tab = ntab(new Category(name, tb.upimg.getres().flayer(Resource.tooltip).t), tb);
		types.add(tab);
	    }
	    return(tab);
	}

	public void addpol(Polity p) {
	    getptab(p.type()).main.addpol(p);
	}
    }

    static class DraggedItem {
	final GItem item;
	final Coord dc;

	DraggedItem(GItem item, Coord dc) {
	    this.item = item; this.dc = dc;
	}
    }

    private void updhand() {
	if((hand.isEmpty() && (vhand != null)) || ((vhand != null) && !hand.contains(vhand.item))) {
	    ui.destroy(vhand);
	    vhand = null;
	}
	if(!hand.isEmpty() && (vhand == null)) {
	    DraggedItem fi = hand.iterator().next();
	    vhand = add(new ItemDrag(fi.dc, fi.item));
	}
    }

    private String mapfilename() {
	StringBuilder buf = new StringBuilder();
	buf.append(genus);
	String chrid = Utils.getpref("mapfile/" + this.chrid, "");
	if(!chrid.equals("")) {
	    if(buf.length() > 0) buf.append('/');
	    buf.append(chrid);
	}
	return(buf.toString());
    }

    public Coord optplacement(Widget child, Coord org) {
	Set<Window> closed = new HashSet<>();
	Set<Coord> open = new HashSet<>();
	open.add(org);
	Coord opt = null;
	double optscore = Double.NEGATIVE_INFINITY;
	Coord plc = null;
	{
	    Gob pl = map.player();
	    if(pl != null) {
		Coord3f raw = pl.placed.getc();
		if(raw != null)
		    plc = map.screenxf(raw).round2();
	    }
	}
	Area parea = Area.sized(Coord.z, sz);
	while(!open.isEmpty()) {
	    Coord cur = Utils.take(open);
	    double score = 0;
	    Area tarea = Area.sized(cur, child.sz);
	    if(parea.isects(tarea)) {
		double outside = 1.0 - (((double)parea.overlap(tarea).area()) / ((double)tarea.area()));
		if((outside > 0.75) && !cur.equals(org))
		    continue;
		score -= Math.pow(outside, 2) * 100;
	    } else {
		if(!cur.equals(org))
		    continue;
		score -= 100;
	    }
	    {
		boolean any = false;
		for(Widget wdg = this.child; wdg != null; wdg = wdg.next) {
		    if(!(wdg instanceof Window))
			continue;
		    Window wnd = (Window)wdg;
		    if(!wnd.visible())
			continue;
		    Area warea = wnd.parentarea(this);
		    if(warea.isects(tarea)) {
			any = true;
			score -= ((double)warea.overlap(tarea).area()) / ((double)tarea.area());
			if(!closed.contains(wnd)) {
			    open.add(new Coord(wnd.c.x - child.sz.x, cur.y));
			    open.add(new Coord(cur.x, wnd.c.y - child.sz.y));
			    open.add(new Coord(wnd.c.x + wnd.sz.x, cur.y));
			    open.add(new Coord(cur.x, wnd.c.y + wnd.sz.y));
			    closed.add(wnd);
			}
		    }
		}
		if(!any)
		    score += 10;
	    }
	    if(plc != null) {
		if(tarea.contains(plc))
		    score -= 100;
		else
		    score -= (1 - Math.pow(tarea.closest(plc).dist(plc) / sz.dist(Coord.z), 0.5)) * 1.5;
	    }
	    score -= (cur.dist(org) / sz.dist(Coord.z)) * 0.75;
	    if(score > optscore) {
		optscore = score;
		opt = cur;
	    }
	}
	return(opt);
    }

    private void savewndpos() {
	List<String> order = new ArrayList<>();
	for(Window w : docked) {
	    String id = managed.get(w);
	    if(id != null)
		order.add(id);
	}
	Utils.setprefsl("hl-docked", order);
	for(Map.Entry<Window, String> e : managed.entrySet()) {
	    Window w = e.getKey();
	    String id = e.getValue();
	    if(w.parent == null)
		continue;
	    Utils.setprefb("hl-wndvis-" + id, w.visible());
	    Utils.setpref("hl-wndmode-" + id, floating.contains(w) ? "f" : "d");
	    if(floating.contains(w))
		Utils.setprefc("hl-wndc-" + id, w.c);
	}
	if(invwnd != null)
	    Utils.setprefc("wndc-inv", invwnd.c);
	if(equwnd != null)
	    Utils.setprefc("wndc-equ", equwnd.c);
	if(chrwdg != null)
	    Utils.setprefc("wndc-chr", chrwdg.c);
	if(zerg != null)
	    Utils.setprefc("wndc-zerg", zerg.c);
	if(mapfile != null) {
	    Utils.setprefc("wndc-map", mapfile.c);
	    Utils.setprefc("wndsz-map", mapfile.csz());
	}
    }

    private final BMap<String, Window> wndids = new HashBMap<String, Window>();

    public void addchild(Widget child, Object... args) {
	String place = ((String)args[0]).intern();
	if(place == "mapview") {
	    child.resize(sz);
	    map = add((MapView)child, Coord.z);
	    map.lower();
	    if(mapfile != null) {
		ui.destroy(mapfile);
		mapfile = null;
	    }
	    ResCache mapstore = ResCache.global;
	    if(MapFile.mapbase.get() != null)
		mapstore = HashDirCache.get(MapFile.mapbase.get());
	    if(mapstore != null) {
		MapFile file;
		try {
		    file = MapFile.load(mapstore, mapfilename());
		} catch(java.io.IOException e) {
		    /* XXX: Not quite sure what to do here. It's
		     * certainly not obvious that overwriting the
		     * existing mapfile with a new one is better. */
		    throw(new RuntimeException("failed to load mapfile", e));
		}
		CornerMap cm = new CornerMap(UI.scale(new Coord(196, 196)), file);
		mapcard.set(new HlMapPanel(this, cm));
		mmap = cm;
		mapcard.show();
		hllayout();
		mapfile = new MapWnd(file, map, Utils.getprefc("wndsz-map", UI.scale(new Coord(700, 500))), "Map");
		HlSweeper.attach(file);
		mapfile.reqclose(() -> {
		    Utils.setprefb("wndvis-map", false);
		    mapfile.hide();
		});
		mapfile.show(Utils.getprefb("wndvis-map", false));
		add(mapfile, Utils.getprefc("wndc-map", new Coord(50, 50)));
	    }
	} else if(place == "menu") {
	    /* The grid itself is not shown; the palette browses it, and its
	     * hotkeys keep working while it is hidden. */
	    menu = menucard.set((MenuGrid)child);
	    HlMenu.register(menu, hlcmds);
	    hllayout();
	} else if(place == "fight") {
	    fv = fightcard.set((Fightview)child);
	    fightcard.show();
	    hllayout();
	} else if(place == "fsess") {
	    add(child, Coord.z);
	} else if(place == "inv") {
	    invwnd = new Hidewnd(Coord.z, "Inventory") {
		    public void cresize(Widget ch) {
			pack();
		    }
		};
	    invwnd.add(maininv = (Inventory)child, Coord.z);
	    maininv.addbar();
	    invwnd.pack();
	    invwnd.hide();
	    add(invwnd, Coord.z);
	    manage(invwnd, "inv");
	} else if(place == "equ") {
	    equwnd = new Hidewnd(Coord.z, "Equipment");
	    equwnd.add(child, Coord.z);
	    if(child instanceof Equipory)
		bar.hands.equ = equipory = (Equipory)child;
	    equwnd.pack();
	    equwnd.hide();
	    add(equwnd, Coord.z);
	    manage(equwnd, "equ");
	} else if(place == "hand") {
	    GItem g = add((GItem)child);
	    Coord lc = (Coord)args[1];
	    hand.add(new DraggedItem(g, lc));
	    updhand();
	} else if(place == "chr") {
	    chrwdg = add((CharWnd)child, Utils.getprefc("wndc-chr", new Coord(300, 50)));
	    chrwdg.reqclose(chrwdg::hide).hide();
	    manage(chrwdg, "chr");
	} else if(place == "craft") {
	    CraftWindow cw = CraftWindow.get();
	    if((child instanceof Makewindow) && (cw != null) && cw.visible()) {
		cw.setmake((Makewindow)child);
		return;
	    }
	    String cap = "";
	    Widget mkwdg = child;
	    if(mkwdg instanceof Makewindow)
		cap = ((Makewindow)mkwdg).rcpnm;
	    if(cap.equals(""))
		cap = "Crafting";
	    makewnd = new Window(Coord.z, cap, true) {
		    public void wdgmsg(Widget sender, String msg, Object... args) {
			if((sender == this) && msg.equals("close")) {
			    mkwdg.wdgmsg("close");
			    return;
			}
			super.wdgmsg(sender, msg, args);
		    }
		    public void cdestroy(Widget w) {
			if(w == mkwdg) {
			    ui.destroy(this);
			    makewnd = null;
			}
		    }
		    /* The panel grows when its details are shown. */
		    public void cresize(Widget ch) {
			if(ch == mkwdg)
			    pack();
			super.cresize(ch);
		    }
		    public void destroy() {
			Utils.setprefc("makewndc", makewndc = this.c);
			super.destroy();
		    }
		};
	    makewnd.add(mkwdg, Coord.z);
	    makewnd.pack();
	    fitwdg(add(makewnd, makewndc));
	} else if(place == "buddy") {
	    zerg.ntab(buddies = (BuddyWnd)child, zerg.kin);
	} else if(place == "pol") {
	    zerg.addpol((Polity)child);
	} else if(place == "chat") {
	    chat.addchild(child);
	} else if(place == "party") {
	    party = add(child, Coord.z);
	    hllayout();
	} else if(place == "meter") {
	    /* Shown by the vitals card. */
	    add(child, Coord.of(-10000, -10000));
	    child.hide();
	    meters.add(child);
	} else if(place == "buff") {
	    buffs.addchild(child);
	} else if(place == "qq") {
	    qqview = qqcard.set(new HlQuestBox(child));
	    qqcard.show();
	    hllayout();
	} else if(place == "misc") {
	    Coord c;
	    int a = 1;
	    if(args[a] instanceof Coord) {
		c = (Coord)args[a++];
	    } else if(args[a] instanceof Coord2d) {
		c = ((Coord2d)args[a++]).mul(new Coord2d(this.sz.sub(child.sz))).round();
		c = optplacement(child, c);
	    } else if(args[a] instanceof String) {
		c = relpos((String)args[a++], child, (args.length > a) ? ((Object[])args[a++]) : new Object[] {}, 0);
	    } else {
		throw(new UI.UIException("Illegal gameui child", place, args));
	    }
	    while(a < args.length) {
		Object opt = args[a++];
		if(opt instanceof Object[]) {
		    Object[] opta = (Object[])opt;
		    switch((String)opta[0]) {
		    case "id":
			String wndid = (String)opta[1];
			if(child instanceof Window) {
			    c = Utils.getprefc(String.format("wndc-misc/%s", (String)opta[1]), c);
			    if(!wndids.containsKey(wndid)) {
				c = fitwdg(child, c);
				wndids.put(wndid, (Window)child);
			    } else {
				c = optplacement(child, c);
			    }
			}
			break;
		    case "obj":
			if(child instanceof Window) {
			    ((Window)child).settrans(new GobTrans(map, Utils.uiv(opta[1])));
			}
			break;
		    }
		}
	    }
	    add(child, c);
	} else if(place == "abt") {
	    add(child, Coord.z);
	} else {
	    throw(new UI.UIException("Illegal gameui child", place, args));
	}
    }

    public static class GobTrans implements Window.Transition<GobTrans.Anim, GobTrans.Anim> {
	public static final double time = 0.1;
	public final MapView map;
	public final long gobid;

	public GobTrans(MapView map, long gobid) {
	    this.map = map;
	    this.gobid = gobid;
	}

	private Coord oc() {
	    Gob gob = map.ui.sess.glob.oc.getgob(gobid);
	    if(gob == null)
		return(null);
	    Location.Chain loc = Utils.el(gob.getloc());
	    if(loc == null)
		return(null);
	    return(map.screenxf(loc.fin(Matrix4f.id).mul4(Coord3f.o).invy()).round2());
	}

	public class Anim extends Window.NormAnim {
	    public final Window wnd;
	    private Coord oc;

	    public Anim(Window wnd, boolean hide, Anim from) {
		super(time, from, hide);
		this.wnd = wnd;
		this.oc = wnd.c.add(wnd.sz.div(2));
	    }

	    public void draw(GOut g, Tex tex) {
		GOut pg = g.reclipl(wnd.c.inv(), wnd.parent.sz);
		Coord cur = oc();
		if(cur != null)
		    this.oc = cur;
		Coord sz = tex.sz();
		double na = Utils.smoothstep(this.na);
		pg.chcolor(255, 255, 255, (int)(na * 255));
		double fac = 1.0 - na;
		Coord c = this.oc.sub(sz.div(2)).mul(1.0 - na).add(wnd.c.mul(na));
		pg.image(tex, c.add((int)(sz.x * fac * 0.5), (int)(sz.y * fac * 0.5)),
			 Coord.of((int)(sz.x * (1.0 - fac)), (int)(sz.y * (1.0 - fac))));
	    }
	}

	public Anim show(Window wnd, Anim hide) {return(new Anim(wnd, false, hide));}
	public Anim hide(Window wnd, Anim show) {return(new Anim(wnd, true,  show));}
    }

    public void cdestroy(Widget w) {
	if(w instanceof Window) {
	    String wndid = wndids.reverse().get((Window)w);
	    if(wndid != null) {
		wndids.remove(wndid);
		Utils.setprefc(String.format("wndc-misc/%s", wndid), w.c);
	    }
	}
	if(w instanceof GItem) {
	    for(Iterator<DraggedItem> i = hand.iterator(); i.hasNext();) {
		DraggedItem di = i.next();
		if(di.item == w) {
		    i.remove();
		    updhand();
		}
	    }
	} else if(w == chrwdg) {
	    chrwdg = null;
	} else if(w == party) {
	    party = null;
	}
	meters.remove(w);
    }

    public static class Progress extends Widget {
	private static final Resource.Anim progt = Resource.local().loadwait("gfx/hud/prog").layer(Resource.animc);
	public double prog;
	private TexI curi;

	public Progress(double prog) {
	    super(progt.f[0][0].ssz);
	    set(prog);
	}

	public void set(double prog) {
	    int fr = Utils.clip((int)Math.floor(prog * progt.f.length), 0, progt.f.length - 2);
	    int bf = Utils.clip((int)(((prog * progt.f.length) - fr) * 255), 0, 255);
	    WritableRaster buf = PUtils.imgraster(progt.f[fr][0].ssz);
	    PUtils.blit(buf, progt.f[fr][0].scaled().getRaster(), Coord.z);
	    PUtils.blendblit(buf, progt.f[fr + 1][0].scaled().getRaster(), Coord.z, bf);
	    if(this.curi != null)
		this.curi.dispose();
	    this.curi = new TexI(PUtils.rasterimg(buf));

	    double d = Math.abs(prog - this.prog);
	    int dec = Math.max(0, (int)Math.round(-Math.log10(d)) - 2);
	    this.tooltip = String.format("%." + dec + "f%%", prog * 100);
	    this.prog = prog;
	}

	/* Hearthlight: the percentage over the hourglass. */
	private Tex pct = null;
	private int pctn = -1;

	public void draw(GOut g) {
	    g.image(curi, Coord.z);
	    int n = Utils.clip((int)Math.floor(prog * 100), 0, 100);
	    if(n != pctn) {
		pctn = n;
		if(pct != null)
		    pct.dispose();
		java.awt.image.BufferedImage img = HlTheme.title.render(n + "%", Color.WHITE).img;
		pct = new TexI(Utils.outline2(img, new Color(0, 0, 0, 220)));
	    }
	    g.aimage(pct, sz.div(2), 0.5, 0.5);
	}

	public boolean checkhit(Coord c) {
	    return(Utils.checkhit(curi.back, c, 10));
	}
    }

    public void draw(GOut g) {
	super.draw(g);
	/* Messages and the command line appear above the action bar. */
	int mx = bar.c.x, by = bar.visible() ? bar.c.y - HlTheme.gap : sz.y - HlTheme.marg;
	if(cmdline != null) {
	    drawcmd(g, new Coord(mx + UI.scale(4), by -= UI.scale(20)));
	} else if(lastmsg != null) {
	    if((Utils.rtime() - msgtime) > 3.0) {
		lastmsg = null;
	    } else {
		Coord tsz = lastmsg.sz(), pm = UI.scale(8, 4);
		Coord ul = Coord.of(mx, by - tsz.y - (pm.y * 2));
		HlDraw.panel(g, ul, tsz.add(pm.mul(2)), HlTheme.bg, HlTheme.bg2, HlTheme.edge, 5, false);
		g.image(lastmsg.tex(), ul.add(pm));
	    }
	}
	if(!chat.visible()) {
	    chat.drawsmall(g, new Coord(HlTheme.marg + UI.scale(4), sz.y - HlTheme.marg), UI.scale(100));
	}
    }
    
    private String iconconfname() {
	StringBuilder buf = new StringBuilder();
	buf.append("data/mm-icons-2");
	if(genus != null)
	    buf.append("/" + genus);
	if(ui.sess != null)
	    buf.append("/" + ui.sess.user.prsname());
	return(buf.toString());
    }

    private GobIcon.Settings loadiconconf() {
	String nm = iconconfname();
	try {
	    return(GobIcon.Settings.load(ui, nm));
	} catch(Exception e) {
	    new Warning(e, "could not load icon-conf").issue();
	}
	return(new GobIcon.Settings(ui, nm));
    }

    public class CornerMap extends MiniMap implements Console.Directory {
	public CornerMap(Coord sz, MapFile file) {
	    super(sz, file);
	    follow(new MapLocator(map));
	}

	public boolean dragp(int button) {
	    return(false);
	}

	public boolean clickmarker(DisplayMarker mark, Location loc, int button, boolean press) {
	    if(mark.m instanceof MapFile.SMarker) {
		Gob gob = MarkerID.find(ui.sess.glob.oc, (MapFile.SMarker)mark.m);
		if(gob != null)
		    mvclick(map, null, loc, gob, button);
	    }
	    return(false);
	}

	public boolean clickicon(DisplayIcon icon, Location loc, int button, boolean press) {
	    if(press) {
		mvclick(map, null, loc, icon.gob, button);
		return(true);
	    }
	    return(false);
	}

	public boolean clickloc(Location loc, int button, boolean press) {
	    if(press) {
		mvclick(map, null, loc, null, button);
		return(true);
	    }
	    return(false);
	}

	public void draw(GOut g) {
	    g.image(bg, Coord.z, UI.scale(bg.sz()));
	    super.draw(g);
	}

	protected boolean allowzoomout() {
	    /* XXX? The corner-map has the property that its size
	     * makes it so that the one center grid will very commonly
	     * touch at least one border, making indefinite zoom-out
	     * possible. That will likely cause more problems than
	     * it's worth given the resulting workload in generating
	     * zoomgrids for very high zoom levels, especially when
	     * done by mistake, so lock to an arbitrary five levels of
	     * zoom, at least for now. */
	    if(zoomlevel >= 5)
		return(false);
	    return(super.allowzoomout());
	}
	private Map<String, Console.Command> cmdmap = new TreeMap<String, Console.Command>();
	{
	    cmdmap.put("rmseg", (cons, args) -> {
		MiniMap.Location loc = curloc;
		if(loc != null) {
		    try(Locked lk = new Locked(file.lock.writeLock())) {
			file.segments.remove(loc.seg.id);
		    }
		}
	    });
	}
	public Map<String, Console.Command> findcmds() {
	    return(cmdmap);
	}
    }

    private Coord lastsavegrid = null;
    private int lastsaveseq = -1;
    private void mapfiletick() {
	MapView map = this.map;
	MiniMap mmap = this.mmap;
	if((map == null) || (mmap == null))
	    return;
	Gob pl = ui.sess.glob.oc.getgob(map.plgob);
	Coord gc;
	if(pl == null)
	    gc = map.cc.floor(MCache.tilesz).div(MCache.cmaps);
	else
	    gc = pl.rc.floor(MCache.tilesz).div(MCache.cmaps);
	try {
	    MCache.Grid grid = ui.sess.glob.map.getgrid(gc);
	    if((grid != null) && (!Utils.eq(gc, lastsavegrid) || (lastsaveseq != grid.seq))) {
		mmap.file.update(ui.sess.glob.map, gc);
		lastsavegrid = gc;
		lastsaveseq = grid.seq;
	    }
	} catch(Loading l) {
	}
    }

    /* Logging out: stop the running task, which belongs to this session
     * and would otherwise stay "running" after logging in again. */
    public void destroy() {
	HlTasks.cancel();
	if(map != null)
	    HlSweeper.marking(map, false);
	HlSweeper.attach(null);
	HlStats.flush();
	super.destroy();
    }

    private double lastwndsave = 0;
    public void tick(double dt) {
	super.tick(dt);
	double now = Utils.rtime();
	if(now - lastwndsave > 10) {
	    savewndpos();
	    lastwndsave = now;
	}
	double idle = now - ui.lastevent;
	if(!afk && (idle > 300)) {
	    afk = true;
	    wdgmsg("afk");
	} else if(afk && (idle <= 300)) {
	    afk = false;
	}
	mapfiletick();
	Radar.tick(this);
	CombatHelpers.tick(this);
	AutoDrink.tick(this);
	HlCover.tick(this);
	LightFire.tick(this);
	HlMount.tick(this);
	HlStrangers.tick(this);
	HlStats.tick(this);
	HlPalette.tick(this);
	AutoPick.tick(this);
	JunkDrop.tick(this);
	DrinkRefill.tick(this);
	BookCraft.tick(this);
	Timers.tick(this);
	ObjInfo.timertick(this);
	hllayout();
    }
    
    public void uimsg(String msg, Object... args) {
	if(msg == "err") {
	    String err = (String)args[0];
	    ui.error(err);
	} else if(msg == "msg") {
	    String text = (String)args[0];
	    ui.msg(text);
	} else if(msg == "prog") {
	    if(args.length > 0) {
		double p = Utils.dv(args[0]) / 100.0;
		if(prog == null)
		    prog = adda(new Progress(p), 0.5, 0.35);
		else
		    prog.set(p);
	    } else {
		if(prog != null) {
		    if(prog.prog >= 0.8)
			RecipeBook.progressdone(this);
		    prog.reqdestroy();
		    prog = null;
		}
	    }
	} else if(msg == "setbelt") {
	    int slot = Utils.iv(args[0]);
	    if(args.length < 2) {
		belt[slot] = null;
	    } else {
		Indir<Resource> res = ui.sess.getresv(args[1]);
		Message sdt = Message.nil;
		if(args.length > 2)
		    sdt = new MessageBuf((byte[])args[2]);
		ResData rdt = new ResData(res, sdt);
		ui.sess.glob.loader.defer(() -> {
			belt[slot] = mkbeltslot(slot, rdt);
		    }, null);
	    }
	} else if(msg == "setbelt2") {
	    int slot = Utils.iv(args[0]);
	    if(args.length < 2) {
		belt[slot] = null;
	    } else {
		switch((String)args[1]) {
		case "p": {
		    Object id = args[2];
		    belt[slot] = new PagBeltSlot(slot, menu.paginafor(id, null));
		    break;
		}
		case "r": {
		    Indir<Resource> res = ui.sess.getresv(args[2]);
		    ui.sess.glob.loader.defer(() -> {
			    belt[slot] = new PagBeltSlot(slot, PagBeltSlot.resolve(menu, res));
			}, null);
		    break;
		}
		case "d": {
		    Indir<Resource> res = ui.sess.getresv(args[2]);
		    Message sdt = Message.nil;
		    if(args.length > 2)
			sdt = new MessageBuf((byte[])args[3]);
		    belt[slot] = new ResBeltSlot(slot, new ResData(res, sdt));
		    break;
		}
		case "s": {
		    /* a text slot: Hearthlight's own buttons (HlMenu) */
		    belt[slot] = new StrBeltSlot(slot, (String)args[2]);
		    break;
		}
		}
	    }
	} else if(msg == "polowner") {
	    int id = Utils.iv(args[0]);
	    String o = (String)args[1];
	    boolean n = Utils.bv(args[2]);
	    if(o != null)
		o = o.intern();
	    String cur = polowners.get(id);
	    if(map != null) {
		if((o != null) && (cur == null)) {
		    if(n)
			map.setpoltext(id, "Entering " + o);
		} else if((o == null) && (cur != null)) {
		    map.setpoltext(id, "Leaving " + cur);
		}
	    }
	    polowners.put(id, o);
	} else if(msg == "showhelp") {
	    Indir<Resource> res = ui.sess.getresv(args[0]);
	    if(help == null) {
		(help = adda(new HelpWnd(res), 0.5, 0.25)).reqclose(() -> {
		    if(help != null)
		        help.reqdestroy();
		    help = null;
		});
	    } else {
		help.set(res);
	    }
	} else if(msg == "map-mark") {
	    long gobid = UINT.of(args[0]);
	    UID oid = UNIQID.of(args[1]);
	    Indir<Resource> res = ui.sess.getresv(args[2]);
	    String nm = STR.of(args[3]);
	    byte[] data = BYTES.opt(args, 4).or(new byte[0]);
	    if(mapfile != null)
		mapfile.markobj(gobid, oid, res, data, nm);
	} else if(msg == "map-icons") {
	    GobIcon.Settings conf = this.iconconf;
	    int tag = Utils.iv(args[0]);
	    if(args.length < 2) {
		if(conf.tag != tag)
		    wdgmsg("map-icons", conf.tag);
	    } else {
		conf.receive(args);
	    }
	} else {
	    super.uimsg(msg, args);
	}
    }

    private static final int fitmarg = UI.scale(100);
    private Coord fitwdg(Widget wdg, Coord c) {
	Coord ret = new Coord(c);
	ret.x = Math.max(ret.x, Math.min(0, fitmarg - wdg.sz.x));
	ret.y = Math.max(ret.y, Math.min(0, fitmarg - wdg.sz.y));
	ret.x = Math.min(ret.x, sz.x - Math.min(fitmarg, wdg.sz.x));
	ret.y = Math.min(ret.y, sz.y - Math.min(fitmarg, wdg.sz.y));
	return(ret);
    }

    private void fitwdg(Widget wdg) {
	wdg.c = fitwdg(wdg, wdg.c);
    }

    private boolean wndstate(Window wnd) {
	if(wnd == null)
	    return(false);
	return(wnd.visible());
    }

    private void togglewnd(Window wnd) {
	if(wnd != null) {
	    if(wnd.show(!wnd.visible())) {
		wnd.raise();
		fitwdg(wnd);
		setfocus(wnd);
	    }
	}
    }

    public static class MenuButton extends IButton {
	MenuButton(String base, KeyBinding gkey, String tooltip) {
	    super("gfx/hud/" + base, "", "-d", "-h");
	    setgkey(gkey);
	    settip(tooltip);
	}
    }

    public static class MenuCheckBox extends ICheckBox {
	MenuCheckBox(String base, KeyBinding gkey, String tooltip) {
	    super("gfx/hud/" + base, "", "-d", "-h", "-dh");
	    setgkey(gkey);
	    settip(tooltip);
	}
    }

    public static final KeyBinding kb_inv = KeyBinding.get("inv", KeyMatch.forcode(KeyEvent.VK_TAB, 0));
    public static final KeyBinding kb_equ = KeyBinding.get("equ", KeyMatch.forchar('E', KeyMatch.C));
    public static final KeyBinding kb_chr = KeyBinding.get("chr", KeyMatch.forchar('T', KeyMatch.C));
    public static final KeyBinding kb_bud = KeyBinding.get("bud", KeyMatch.forchar('B', KeyMatch.C));
    public static final KeyBinding kb_opt = KeyBinding.get("opt", KeyMatch.forchar('O', KeyMatch.C));
    public static final KeyBinding kb_map = KeyBinding.get("map", KeyMatch.forchar('A', KeyMatch.C));
    public static final KeyBinding kb_claim = KeyBinding.get("ol-claim", KeyMatch.nil);
    public static final KeyBinding kb_vil = KeyBinding.get("ol-vil", KeyMatch.nil);
    public static final KeyBinding kb_rlm = KeyBinding.get("ol-rlm", KeyMatch.nil);
    public static final KeyBinding kb_ico = KeyBinding.get("map-icons", KeyMatch.nil);
    public static final KeyBinding kb_palette = KeyBinding.get("hl-palette", KeyMatch.forcode(KeyEvent.VK_SPACE, 0));
    public static final KeyBinding kb_shoot = KeyBinding.get("screenshot", KeyMatch.forchar('S', KeyMatch.M));
    public static final KeyBinding kb_chat = KeyBinding.get("chat-toggle", KeyMatch.forchar('C', KeyMatch.C));
    public static final KeyBinding kb_hide = KeyBinding.get("ui-toggle", KeyMatch.nil);
    public static final KeyBinding kb_logout = KeyBinding.get("logout", KeyMatch.nil);
    public static final KeyBinding kb_switchchr = KeyBinding.get("logout-cs", KeyMatch.nil);
    public boolean globtype(GlobKeyEvent ev) {
	if(ev.c == ':') {
	    entercmd();
	    return(true);
	} else if(kb_shoot.key().match(ev) && (Screenshooter.screenurl.get() != null)) {
	    Screenshooter.take(this, Screenshooter.screenurl.get());
	    return(true);
	} else if(kb_hide.key().match(ev)) {
	    toggleui();
	    return(true);
	} else if(kb_logout.key().match(ev)) {
	    act("lo");
	    return(true);
	} else if(kb_switchchr.key().match(ev)) {
	    act("lo", "cs");
	    return(true);
	} else if((ev.code == KeyEvent.VK_ESCAPE) && HlTasks.cancel()) {
	    return(true);
	} else if(HlKeys.globtype(this, ev)) {
	    return(true);
	} else if(kb_palette.key().match(ev)) {
	    palette(!palette.visible());
	    return(true);
	} else if(kb_inv.key().match(ev)) {
	    dockwnd(invwnd);
	    return(true);
	} else if(kb_equ.key().match(ev)) {
	    dockwnd(equwnd);
	    return(true);
	} else if(kb_chr.key().match(ev)) {
	    dockwnd(chrwdg);
	    return(true);
	} else if(kb_bud.key().match(ev)) {
	    dockwnd(zerg);
	    return(true);
	} else if(kb_opt.key().match(ev)) {
	    dockwnd(opts);
	    return(true);
	} else if(kb_map.key().match(ev)) {
	    togglemap();
	    return(true);
	} else if(kb_ico.key().match(ev)) {
	    toggleicons();
	    return(true);
	} else if(kb_claim.key().match(ev)) {
	    olclaim = toggleol("cplot", !olclaim);
	    return(true);
	} else if(kb_vil.key().match(ev)) {
	    olvil = toggleol("vlg", !olvil);
	    return(true);
	} else if(kb_rlm.key().match(ev)) {
	    olrlm = toggleol("prov", !olrlm);
	    return(true);
	} else if(kb_chat.key().match(ev)) {
	    if(chat.visible() && !chat.hasfocus) {
		setfocus(chat);
	    } else {
		if(chat.targetshow) {
		    chat.sshow(false);
		} else {
		    chat.sshow(true);
		    setfocus(chat);
		}
	    }
	    Utils.setprefb("chatvis", chat.targetshow);
	    return(true);
	} else if((ev.c == 27) && (map != null) && !map.hasfocus) {
	    setfocus(map);
	    return(true);
	}
	return(super.globtype(ev));
    }

    private int uimode = 1;
    private Widget[] shell() {
	return(new Widget[] {rail, status, vitals, buffs, mapcard, qqcard, fightcard, bar, chat});
    }
    private final Map<Widget, Boolean> shellvis = new HashMap<>();

    /* Mode 0 and 1 show the interface, mode 2 hides it. */
    public void toggleui(int mode) {
	uimode = mode;
	if(mode == 2) {
	    shellvis.clear();
	    for(Widget w : shell()) {
		shellvis.put(w, w.visible());
		w.hide();
	    }
	} else {
	    for(Widget w : shell()) {
		Boolean v = shellvis.get(w);
		if((v == null) || v)
		    w.show();
	    }
	    shellvis.clear();
	}
    }

    public void resetui() {
	toggleui(1);
    }

    public void toggleui() {
	toggleui((uimode == 2) ? 1 : 2);
    }

    public void resize(Coord sz) {
	super.resize(sz);
	if(map != null)
	    map.resize(sz);
	if(prog != null)
	    prog.move(sz.sub(prog.sz).mul(0.5, 0.35));
	hllayout();
    }
    
    public void presize() {
	resize(parent.sz);
    }
    
    public static interface LogMessage extends UI.Notice {
	public ChatUI.Channel.Message logmessage();
    }

    public boolean msg(UI.Notice msg) {
	if(msg.handler(this))
	    return(true);
	ObjInfo.notice(this, msg);
	ChatUI.Channel.Message logged;
	if(msg instanceof LogMessage)
	    logged = ((LogMessage)msg).logmessage();
	else
	    logged = new ChatUI.Channel.SimpleMessage(msg.message(), msg.color());
	msgtime = Utils.rtime();
	lastmsg = RootWidget.msgfoundry.render(msg.message(), msg.color());
	syslog.append(logged);
	ui.sfxrl(msg.sfx());
	return(true);
    }

    public void error(String msg) {
	ui.error(msg);
    }
    
    public void act(String... args) {
	wdgmsg("act", (Object[])args);
    }

    public void act(int mods, Coord mc, Gob gob, String... args) {
	int n = args.length;
	Object[] al = new Object[n];
	System.arraycopy(args, 0, al, 0, n);
	if(mc != null) {
	    al = Utils.extend(al, al.length + 2);
	    al[n++] = mods;
	    al[n++] = mc;
	    if(gob != null) {
		al = Utils.extend(al, al.length + 2);
		al[n++] = (int)gob.id;
		al[n++] = gob.rc;
	    }
	}
	wdgmsg("act", al);
    }

    public class FKeyBelt extends Belt implements DTarget, DropTarget {
	public final int beltkeys[] = {KeyEvent.VK_F1, KeyEvent.VK_F2, KeyEvent.VK_F3, KeyEvent.VK_F4,
				       KeyEvent.VK_F5, KeyEvent.VK_F6, KeyEvent.VK_F7, KeyEvent.VK_F8,
				       KeyEvent.VK_F9, KeyEvent.VK_F10, KeyEvent.VK_F11, KeyEvent.VK_F12};
	public int curbelt = 0;

	public FKeyBelt() {
	    super(UI.scale(new Coord(450, 34)));
	}

	private Coord beltc(int i) {
	    return(new Coord((((invsq.sz().x + UI.scale(2)) * i) + (10 * (i / 4))), 0));
	}
    
	public int beltslot(Coord c) {
	    for(int i = 0; i < 12; i++) {
		if(c.isect(beltc(i), invsq.sz()))
		    return(i + (curbelt * 12));
	    }
	    return(-1);
	}
    
	public void draw(GOut g) {
	    for(int i = 0; i < 12; i++) {
		int slot = i + (curbelt * 12);
		Coord c = beltc(i);
		Inventory.drawsq(g, beltc(i));
		try {
		    if(belt[slot] != null)
			belt[slot].draw(g.reclip(c.add(UI.scale(1), UI.scale(1)), invsq.sz().sub(UI.scale(2), UI.scale(2))));
		} catch(Loading e) {}
		g.chcolor(156, 180, 158, 255);
		FastText.aprintf(g, c.add(invsq.sz().sub(UI.scale(2), 0)), 1, 1, "F%d", i + 1);
		g.chcolor();
	    }
	}
	
	public boolean globtype(GlobKeyEvent ev) {
	    boolean M = (ev.mods & KeyMatch.M) != 0;
	    for(int i = 0; i < beltkeys.length; i++) {
		if(ev.code == beltkeys[i]) {
		    if(M) {
			curbelt = i;
			return(true);
		    } else {
			keyact(i + (curbelt * 12));
			return(true);
		    }
		}
	    }
	    return(super.globtype(ev));
	}
    }
    
    private static final Tex nkeybg = Resource.loadtex("gfx/hud/hb-main");
    public class NKeyBelt extends Belt {
	public int curbelt = 0;
	final Coord pagoff = UI.scale(new Coord(5, 25));

	public NKeyBelt() {
	    super(nkeybg.sz());
	    adda(new IButton("gfx/hud/hb-btn-chat", "", "-d", "-h") {
		    Tex glow;
		    {
			this.tooltip = RichText.render("Chat ($col[255,255,0]{Ctrl+C})", 0);
			glow = new TexI(PUtils.rasterimg(PUtils.blurmask(up.getRaster(), UI.scale(2), UI.scale(2), Color.WHITE)));
		    }

		    public void click() {
			if(chat.targetshow) {
			    chat.sshow(false);
			} else {
			    chat.sshow(true);
			    setfocus(chat);
			}
			Utils.setprefb("chatvis", chat.targetshow);
		    }

		    public void draw(GOut g) {
			super.draw(g);
			Color urg = chat.urgcols[chat.urgency];
			if(urg != null) {
			    GOut g2 = g.reclipl2(UI.scale(-4, -4), g.sz().add(UI.scale(4, 4)));
			    g2.chcolor(urg.getRed(), urg.getGreen(), urg.getBlue(), 128);
			    g2.image(glow, Coord.z);
			}
		    }
		}, sz, 1, 1);
	}
	
	private Coord beltc(int i) {
	    return(pagoff.add(UI.scale((36 * i) + (10 * (i / 5))), 0));
	}
    
	public int beltslot(Coord c) {
	    for(int i = 0; i < 10; i++) {
		if(c.isect(beltc(i), invsq.sz()))
		    return(i + (curbelt * 12));
	    }
	    return(-1);
	}
    
	public void draw(GOut g) {
	    g.image(nkeybg, Coord.z);
	    for(int i = 0; i < 10; i++) {
		int slot = i + (curbelt * 12);
		Coord c = beltc(i);
		Inventory.drawsq(g, beltc(i));
		try {
		    if(belt[slot] != null) {
			belt[slot].draw(g.reclip(c.add(UI.scale(1), UI.scale(1)), invsq.sz().sub(UI.scale(2), UI.scale(2))));
		    }
		} catch(Loading e) {}
		g.chcolor(156, 180, 158, 255);
		FastText.aprintf(g, c.add(invsq.sz().sub(UI.scale(2), 0)), 1, 1, "%d", (i + 1) % 10);
		g.chcolor();
	    }
	    super.draw(g);
	}
	
	public boolean globtype(GlobKeyEvent ev) {
	    if((ev.code < KeyEvent.VK_0) || (ev.code > KeyEvent.VK_9))
		return(super.globtype(ev));
	    int i = Utils.floormod(ev.code - KeyEvent.VK_0 - 1, 10);
	    boolean M = (ev.mods & KeyMatch.M) != 0;
	    if(M) {
		curbelt = i;
	    } else {
		keyact(i + (curbelt * 12));
	    }
	    return(true);
	}
    }
    
    
    private Map<String, Console.Command> cmdmap = new TreeMap<String, Console.Command>();
    {
	cmdmap.put("afk", (cons, args) -> {
	    afk = true;
	    wdgmsg("afk");
	});
	cmdmap.put("act", (cons, args) -> {
		Object[] ad = new Object[args.length - 1];
		System.arraycopy(args, 1, ad, 0, ad.length);
		wdgmsg("act", ad);
	});
	cmdmap.put("chrmap", (cons, args) -> {
	    Utils.setpref("mapfile/" + GameUI.this.chrid, args[1]);
	});
	cmdmap.put("tool", (cons, args) -> {
	    try {
		Object[] wargs = new Object[args.length - 2];
		for(int i = 0; i < wargs.length; i++)
		    wargs[i] = args[i + 2];
		add(gettype(args[1]).create(ui, wargs), 200, 200);
	    } catch(RuntimeException e) {
		e.printStackTrace(Debug.log);
	    }
	});
    }
    public Map<String, Console.Command> findcmds() {
	return(cmdmap);
    }
}
