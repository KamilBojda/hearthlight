package haven;

import java.awt.Color;
import java.util.*;

/* Crafts recipes of the recipe book through the crafting panel, opening
 * each recipe from its menu entry and pressing the panel's Craft buttons. */
public class BookCraft {
    public static final String NAME = "Crafting";
    private static Job job = null;

    private static class Item {
	final RecipeBook.Recipe r;
	final int mode;		/* 0: once, 1: craft all, 2: target times */
	final int target;
	int made = 0;

	Item(RecipeBook.Recipe r, int mode, int target) {
	    this.r = r;
	    this.mode = mode;
	    this.target = target;
	}
    }

    private static class Job {
	final GameUI gui;
	final Deque<Item> queue = new ArrayDeque<>();
	Item cur = null;
	int stage = 0;		/* 0 open, 1 settle, 2 wait for the bar, 3 wait for the end */
	double t = 0, last = 0;
	boolean sawprog = false;
	int done = 0, skipped = 0;

	Job(GameUI gui) {
	    this.gui = gui;
	}

	void finish(String msg) {
	    job = null;
	    HlTasks.end(NAME);
	    gui.ui.msg(msg, Color.WHITE, null);
	}

	void skip(String why) {
	    gui.error("Recipe book: " + cur.r.name + ": " + why);
	    skipped++;
	    cur = null;
	}

	void tick() {
	    double now = Utils.rtime();
	    if(cur == null) {
		cur = queue.poll();
		if(cur == null) {
		    finish((skipped == 0) ? "Recipe book: finished." : ("Recipe book: finished, " + skipped + " skipped."));
		    return;
		}
		stage = 0;
		t = now;
		last = 0;
		HlTasks.status(cur.r.name);
		return;
	    }
	    RecipeBook.Recipe r = cur.r;
	    Makewindow mk = gui.makewindow();
	    boolean open = (mk != null) && r.name.equals(mk.rcpnm);
	    switch(stage) {
	    case 0:
		if(open) {
		    stage = 1;
		    t = now;
		} else if(last == 0) {
		    MenuGrid.Pagina p = HlUtil.pagina(gui, r.pag);
		    if(p == null) {
			skip("open it once from the menu and use \"To book\" again.");
			return;
		    }
		    p.button().use(new MenuGrid.Interaction(1, 0));
		    last = now;
		} else if(now - last > 4) {
		    skip("the crafting panel did not open.");
		}
		break;
	    case 1:
		if(!open) {
		    stage = 0;
		    last = 0;
		} else if(now - t > 0.7) {
		    if((cur.mode == 2) && (cur.made >= cur.target)) {
			cur = null;
			return;
		    }
		    for(Makewindow.Input in : mk.inputs) {
			if(in.missing()) {
			    skip("missing ingredients.");
			    return;
			}
		    }
		    RecipeBook.starting(r.name);
		    mk.wdgmsg("make", (cur.mode == 1) ? 1 : 0);
		    stage = 2;
		    t = now;
		    sawprog = false;
		}
		break;
	    case 2:
		if(gui.prog != null) {
		    sawprog = true;
		    stage = 3;
		    t = now;
		} else if(now - t > 2.5) {
		    skip("crafting did not start (missing ingredients or tools?).");
		}
		break;
	    case 3:
		if(gui.prog != null) {
		    t = now;
		} else if(now - t > ((cur.mode == 1) ? 2.5 : 0.4)) {
		    done++;
		    if(cur.mode == 0 || cur.mode == 1) {
			cur = null;
		    } else if(++cur.made >= cur.target) {
			cur = null;
		    } else {
			stage = 1;
			t = now - 0.5;	/* the panel is already open */
		    }
		}
		break;
	    }
	}
    }

    private static boolean start(GameUI gui, List<Item> items, String what) {
	if(job != null) {
	    job.finish("Recipe book: stopped.");
	    return(false);
	}
	if(items.isEmpty()) {
	    gui.error("Recipe book: nothing to craft.");
	    return(false);
	}
	if(!HlTasks.begin(gui, NAME, () -> {if(job != null) job.finish("Recipe book: stopped.");}))
	    return(false);
	job = new Job(gui);
	job.queue.addAll(items);
	gui.ui.msg("Recipe book: " + what + " (Esc stops)", Color.WHITE, null);
	return(true);
    }

    /* mode: 0 craft once, 1 craft all, 2 craft the planned amount */
    public static void craft(GameUI gui, RecipeBook.Recipe r, int mode) {
	start(gui, Collections.singletonList(new Item(r, mode, 1)), "crafting " + r.name);
    }

    /* Craft the recipe that is open in the crafting panel a number of times. */
    public static void craftn(GameUI gui, Makewindow mk, int n) {
	RecipeBook.Recipe r = new RecipeBook.Recipe(mk.rcpnm, n, 0, mk.pagres, new ArrayList<>());
	start(gui, Collections.singletonList(new Item(r, 2, n)), "crafting " + n + " x " + mk.rcpnm);
    }

    /* Craft everything in the book that has not been crafted yet. */
    public static void craftbook(GameUI gui) {
	List<Item> items = new ArrayList<>();
	for(RecipeBook.Recipe r : RecipeBook.all()) {
	    if(r.remaining() > 0)
		items.add(new Item(r, 2, r.remaining()));
	}
	start(gui, items, "crafting the whole book");
    }

    public static boolean active() {
	return(job != null);
    }

    public static void tick(GameUI gui) {
	if(job != null)
	    job.tick();
    }

}
