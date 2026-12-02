package haven;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;

/* Map overlays drawn by every map (the full map and the minimap): a grid
 * along the chunk borders, and highlighted tiles of chosen kinds (rocks
 * and ores). The kinds of tiles seen on the map are remembered, so they
 * can be chosen in the highlight window. */
public class MapHighlight {
    public static volatile boolean grid = Utils.getprefb("hl-mapgrid", false);
    public static volatile boolean tiles = Utils.getprefb("hl-maptiles", false);
    /* Bumped when the chosen tiles change, so the overlays are made again. */
    public static volatile int rev = 0;
    private static final Set<String> chosen = new TreeSet<>(Utils.getprefsl("hl-maptiles-sel", new String[0]));
    private static final Set<String> seen = new TreeSet<>(Utils.getprefsl("hl-maptiles-seen", new String[0]));
    private static boolean seendirty = false;
    private static double seensaved = 0;

    public static void grid(boolean v) {grid = v; Utils.setprefb("hl-mapgrid", v);}

    /* The area around the player the server shows objects in: 9 by 9
     * "server grids" of 100 by 100 units, aligned to them (as KamiClient
     * draws it). */
    public static volatile boolean view = Utils.getprefb("hl-mapview", false);
    public static void view(boolean v) {view = v; Utils.setprefb("hl-mapview", v);}
    public static final Coord2d sgridsz = Coord2d.of(100, 100);
    public static void tiles(boolean v) {tiles = v; Utils.setprefb("hl-maptiles", v);}

    /* The highlight button: turns the highlights on or off, or, while no
     * kinds are chosen, opens the window to choose them. */
    public static void toggletiles(GameUI gui) {
	if(!tiles && !anychosen()) {
	    MapTilesWindow.toggle(gui);
	    return;
	}
	tiles(!tiles);
    }

    public static boolean chosen(String res) {
	synchronized(chosen) {
	    return(chosen.contains(res));
	}
    }

    public static void choose(String res, boolean on) {
	synchronized(chosen) {
	    if(on ? chosen.add(res) : chosen.remove(res)) {
		Utils.setprefsl("hl-maptiles-sel", chosen);
		rev++;
	    }
	}
    }

    public static boolean anychosen() {
	synchronized(chosen) {
	    return(!chosen.isEmpty());
	}
    }

    /* Rocks and ores: the tiles under gfx/tiles/rocks/. */
    public static boolean rock(String res) {
	return(res.startsWith("gfx/tiles/rocks/") || res.contains("/ore"));
    }

    public static boolean isseen(String res) {
	synchronized(seen) {
	    return(seen.contains(res));
	}
    }

    public static List<String> seen() {
	synchronized(seen) {
	    return(new ArrayList<>(seen));
	}
    }

    public static int seenrev = 0;

    private static void saw(MapFile.DataGrid g) {
	synchronized(seen) {
	    for(MapFile.TileInfo t : g.tilesets) {
		if(seen.add(t.res.name)) {
		    seendirty = true;
		    seenrev++;
		}
	    }
	    double now = Utils.rtime();
	    if(seendirty && (now - seensaved > 10)) {
		Utils.setprefsl("hl-maptiles-seen", seen);
		seendirty = false;
		seensaved = now;
	    }
	}
    }

    /* A name for a tile kind, from its resource name. */
    public static String name(String res) {
	String n = res.substring(res.lastIndexOf('/') + 1).replace('_', ' ');
	return(n.isEmpty() ? res : (Character.toUpperCase(n.charAt(0)) + n.substring(1)));
    }

    private static final Color[] palette = {
	new Color(255, 70, 200), new Color(60, 220, 255), new Color(255, 220, 40), new Color(120, 255, 90),
	new Color(255, 120, 40), new Color(170, 120, 255), new Color(255, 255, 255), new Color(255, 60, 60),
    };

    /* A colour for each kind, the same every time. */
    public static Color color(String res) {
	return(palette[Math.floorMod(res.hashCode(), palette.length)]);
    }

    /* The overlay of one grid of map data: the chosen tiles in their
     * colours, with a faint rim around them so single tiles show. Null
     * when none are on the grid. */
    public static BufferedImage render(MapFile.DataGrid g) {
	saw(g);
	Coord sz = MCache.cmaps;
	int[] col = new int[g.tilesets.length];
	boolean any = false;
	for(int i = 0; i < g.tilesets.length; i++) {
	    if(chosen(g.tilesets[i].res.name)) {
		col[i] = color(g.tilesets[i].res.name).getRGB() | 0xff000000;
		any = true;
	    }
	}
	if(!any)
	    return(null);
	BufferedImage img = TexI.mkbuf(sz);
	int[] px = new int[sz.x * sz.y];
	for(int y = 0; y < sz.y; y++) {
	    for(int x = 0; x < sz.x; x++) {
		int c = col[g.tiles[x + (y * sz.x)]];
		if(c == 0)
		    continue;
		px[x + (y * sz.x)] = c;
		for(int dy = -1; dy <= 1; dy++) {
		    for(int dx = -1; dx <= 1; dx++) {
			int nx = x + dx, ny = y + dy;
			if((nx < 0) || (ny < 0) || (nx >= sz.x) || (ny >= sz.y))
			    continue;
			int i = nx + (ny * sz.x);
			if(px[i] == 0)
			    px[i] = (c & 0x00ffffff) | 0x70000000;
		    }
		}
	    }
	}
	/* A rim pixel may have been set before its own tile was. */
	for(int i = 0; i < px.length; i++) {
	    int c = col[g.tiles[i]];
	    if(c != 0)
		px[i] = c;
	}
	img.setRGB(0, 0, sz.x, sz.y, px, 0, sz.x);
	return(img);
    }

    /* Note the tile kinds of a grid without making an overlay. */
    public static void note(MapFile.DataGrid g) {
	saw(g);
    }
}
