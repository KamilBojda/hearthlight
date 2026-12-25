# Hearthlight changelog

What Hearthlight changes compared to the official Haven & Hearth client
(upstream commit `2b471608`, the engine this client is built on;
`2fce1843` before 0.3.0).

## 0.3.0 (unreleased)

### Added
- **Mine support coverage** kept on between logins: the game's own
  display of the tiles mine supports hold up (Tools → Quick, Settings →
  World, palette).
- **Beehive and trough reach**: rings showing how far beehives and troughs
  reach, drawn like the dangerous animals' rings (Settings → World) (#49).
- **Empty and full containers**: chests, cupboards, crates, caskets,
  cabinets and coffers can be tinted when empty or full, in colours you
  choose (Settings → World → Finished objects and containers).
- **Broken items** get a red border (Settings → Items).
- **Drop protection**: with it on, a click on the ground with an item held
  walks there, and Ctrl+click drops the item (Settings → Items).
- **Flat terrain**: the ground drawn level, cliffs as low walls (Tools →
  Quick, Settings → World, palette).
- **Combat deck hotkeys**: switch to saved deck 1 to 5 with a key
  (Options → Keybindings, palette).
- **Mount the nearest horse**: whistles the nearest free tame horse over
  when it is far, then mounts it (Tools → Actions, Options → Keybindings,
  palette).
- **Names on the maps**: names under map markers, and the names of party
  members, kept when they are out of sight (Settings → World).
- **Command palette search**:
  - Narrow it to one kind with Tab or a prefix: `c:` crafting, `b:`
    building, `a:` actions, `i:` items, `s:` settings, `m:` map markers.
  - Settings can be found and changed from it: Enter switches a setting,
    Left and Right change a value, and the palette stays open.
  - Matching takes initials (`ss` finds Stone Spade), letters in order and
    a small typo, and what you chose for a query comes first next time.
  - A preview beside the list: a recipe's tooltip, an item's, a setting's
    state, a marker's distance and direction.
  - `10 linen` crafts a recipe ten times; map markers open on the map.
  - `=` calculates, and `3h real` or `2h game` turns real time into game
    time and back.
- **Dewy lady's mantle**: the status strip shows the real time left while
  it can be picked, and optionally when it comes next (Settings →
  Interface); its tooltip tells the real time left in the season.
- **Unknown players**: when a player who is neither in your kin list nor
  in your party comes into view, the System chat says how far away and
  which way, and a bell rings (Settings → Combat → Strangers; the bell
  can be switched off) (#51).
- **Palette fep: and att:**: type `fep:str` to find food that gives
  Strength, or `att:survival` for gear that raises Survival. Comparisons
  work too (`fep:agi>=2`, `att:con<0`), and the best match comes first.
  The search covers what you carry, open containers and your equipment,
  the recipes in your craft menu that make such food or gear (Enter
  opens the recipe), and food and gear you have seen before, with where
  it was and how long ago. Every dish you handle is remembered with its
  ingredients, so `fep:` also lists each mix of ingredients you have
  made or found, with its FEPs at quality 10. While the query is shown,
  inventory items that don't match are dimmed (#52).
- **Mining cursor** shows the name of the rock under it, the way
  inspecting a wall does, so you know what you are about to mine (#54).
- **Hearthlight actions in the game menu**: Hearthlight's actions,
  tools, windows, mining tools and combat decks have buttons in a new
  "Hearthlight" folder of the action menu, sorted into sub-folders, so
  they can be dragged to a hotbar like the game's own actions. The
  hotbar slot is kept by the server, so it stays with the character.
  Switches that are on are framed. Palette commands can also be dragged
  to a hotbar straight from the palette.
- **Minesweeper for mines**: when dust falls from a mine's ceiling (a
  cave-in warning), its tile gets a number for how strong it was (1–8),
  drawn on the ground and kept between sessions. Tiles can also be
  flagged by hand: palette → "Minesweeper: mark tiles", then click for
  danger (×), Shift for unsure (?), Alt for safe (·), Ctrl to clear,
  right-click to stop. Marks can be exported and imported (.hems files,
  the format other clients use too). Settings → World → "Minesweeper
  numbers in mines".
- **Inspect** names objects the game left blank: crops ("Carrot crop"),
  logs and stumps ("Oak log"), trees, bushes and players (#55).
- **Use the nearest doorway**: one key (or hotbar button) goes into or
  out of the nearest building, up or down its stairs, into or out of a
  cellar, or down a mine hole and up a mine ladder, whichever is within 6
  tiles and nearest (Settings → Keys, Tools → Actions, palette, menu).
- **Lock study**: a checkbox beside the Study Report heading (and in the
  palette) keeps curiosities from being taken out of the study by
  accident — no click, drag, Shift+click, Ctrl+click or swap takes one out
  while it is ticked. Putting curiosities in still works (#58).
- **Ctrl+right-click** an object or an item: when its menu has only one
  option, that option is chosen at once, without the menu showing; with
  more options the menu opens as usual. Only Ctrl on its own does this:
  Shift+Ctrl+right-click still empties and makes item stacks as the game
  has it. A switch in Settings turns it off (#62, #67).
- Up to date with the game's own client (December 2026). New from it:
  **Shift+right-click an empty inventory square** to have the game
  tidy that inventory, choosing the order from a list (#68).

### Fixed

- Minimising the game window no longer shrinks the screen it lays
  windows and bars out on, so nothing moves while it is minimised (#68).
- **Floating hotbars** keep their place when the game window is moved,
  resized or minimised: each is kept from the side of the screen it is
  nearest (or from the middle), and a window made small for a moment no
  longer pushes them into a corner for good. Bars placed with an older
  version keep where they were (#64).
- **Old-style pieces** in some windows now match the rest: item slots the
  game draws itself (a shed's top row and others), the fill meter of
  compost bins and the like, a stockpile's count, barter stand cards
  (#60) and pop-up lists such as the recipes an ingredient is made by in
  the crafting window (#61).
- **Table**: the search bar under the table no longer covers the hunger
  modifier and food event bonus; they move down below it.
- **Choosing from the palette** could crash the client once it had learnt
  enough of your searches: what it learns had outgrown the longest
  setting Java can store. Long saved lists (the palette's, the junk list,
  recipe favourites, timers…) are now stored in parts, and a setting that
  cannot be stored no longer crashes the client (#59).
- **Unknown player warning** warned about everyone, kin and village mates
  included: it read the game's kin mark by an old name. Kin and village
  mates are now known; kin in the red group are warned about by name, as
  enemies. The same fix brings back kin names in Inspect and on the map's
  party markers, and Inspect calls unnamed village mates "Village mate".
- **Refill drinks** could leave a flask empty at a water barrel: it now
  fills straight from the barrel instead of pouring the flask out first,
  and containers that are already full are left alone.
- **Hitboxes** lie on the ground instead of floating a little above it, and
  objects you carry (or that ride on a cart or boat) show none, instead of
  one at your feet turning with you; the ghost for putting a carried
  object down shows its hitbox (#48).
- **Progress percentage** on items is readable on light icons: it sits on
  a dark backing (#53).
- **View distance on the minimap** stays inside the map when zoomed in
  (#50).
- **Sorting and refilling drinks** no longer start while a special cursor
  is active (such as a feast's), and sorting stops if one appears, since
  its clicks would use it on the items (eating a whole table of food)
  instead of moving them (#56).
- **Sorting** in two containers at once no longer fights over the hand;
  closing a container while it is sorted, or logging out during any task,
  no longer leaves the task stuck as running.
- **Palette calculator**: `-2^2` is -4, as in maths.
- **Palette**: `3 h real` converts time like `3h real`, and what you choose
  for `10 linen` is remembered for `linen`.
- **Launcher**: going back from a newer release candidate to the stable
  channel says "Switch to" instead of "Update".

### Removed
- The **Stack** button under inventories: stacking loose items of a kind
  turned out not to be useful. The search, list and sort buttons stay.

## 0.2.0 — 2026-12-05

### Added
- **Launcher** (`hearthlight-launcher.jar`, attached to releases): keeps
  Hearthlight up to date and starts it; choose stable releases or release
  candidates too. Without a connection it starts the version it has (#36).
- **Versions you can see**: the login screen and Options show the
  Hearthlight version, with a badge for test builds (TEST), release
  candidates (RC) and local builds (DEV). Jars are named
  `hearthlight-<version>.jar`.
- **Speed** selector back, as a row in the vitals card: click a step or
  scroll; the game's keys still work (#13).
- **Stockpiles**: a field to take a given number of items, focused when
  the window opens; Enter or Take (#12).
- **Progress**: the percentage over the hourglass (#11).
- **Smelting times on items**: ore in an ore smelter or stack furnace and
  bars in a finery forge show the time left along the bottom of the icon
  (55 min, 41¼ for well-mined ore, 9 for bars) (Settings → Items).
- **View distance** on the full map and the minimap (eye button, Settings →
  World, palette) (#14).
- **Sorting** a full inventory sorts the single-slot items and leaves the
  larger ones where they are (#16).
- **Softcap when crafting**: the crafting panel shows your value of each
  ability the recipe's quality depends on (green when raised, red when
  lowered) and the softcap, their geometric mean (#31).
- **Map highlights**: the tiles to highlight are listed in categories (ores,
  rocks, natural ground, paving), so ores can be chosen before you have
  found them; search spans every category.
- **Wear bar** down the left edge of item icons: the durability left,
  green through yellow and orange to red (Settings → Items) (#32).
- **Contents quality**: water jugs, waterskins, flasks, kuksas, buckets and
  other containers show the quality of what they hold instead of their own
  (Settings → Items) (#34).
- **Speed at login**: choose crawl, walk, run or sprint in Settings →
  Interface; it is set once when you log in (#23).
- **Drink** hotkey: the game's own Drink action (Options → Keybindings,
  Tools → Actions, palette) (#28).
- **Gate** hotkey: opens or closes the nearest gate within 3 tiles, leaving
  visitor gates alone (#27).
- **Lock the floating hotbars**: right-click a bar's handle (or the switch
  in Settings → Interface); locked bars show a padlock and cannot be dragged
  or turned (#30).
- **Cheese racks**: the stage of each tray over its own shelf, in place of
  the summary over the rack (#25).
- **Shearable animals**: shears over tame animals that have their fleece
  (Settings → Object info) (#26).
- **Boats on the minimap**: rowboats, dugouts, coracles, snekkjas and knarrs
  with the game's building icons (Settings → World) (#29).
- **Flower menu as a list**: the options in numbered rows at the cursor;
  click one or press its number (Settings → Interface) (#24).
- **Smaller objects**: cupboards and walls (palisades, brick walls) lower,
  trees and bushes smaller, from 10% to 100% (Settings → World → Objects)
  (#22).
- **Cupboard parchments on top**: the parchment of a cupboard set on its
  top instead of the door, so nobody standing in front hides it (Settings →
  World; for cupboards loaded after switching it on) (#21).
- **Chat**: "[Me]" before your own lines, and a switch for the time
  before every line (Settings → Interface → Chat) (#42).
- **Cupboard parchments stay on**: clicking a cupboard's parchment works on
  the cupboard; Shift+right-click still takes the parchment off (Settings →
  World, on by default) (#43).
- **Finished objects tinted**: drying frames, tanning tubs, ore smelters,
  stack furnaces and beehives take a colour when there is something to
  collect, and optionally another while they work; both colours can be
  chosen (Settings → World → Finished objects) (#45).
- **Amounts on item icons**: the amount an item's info gives (kg of ash,
  cave dust, salt or flour, litres in a bucket) in its corner (Settings →
  Items) (#46).

### Changed
- **Settings and Tools apart** (#47): the lasting settings moved to a new
  page, Options → Hearthlight settings, on tabs (World, Object info,
  Items, Interface, Combat, Automation). The Tools window keeps what you
  use while playing: a Quick tab of switches (trees, hitboxes, object
  info, map overlays, camera, auto drink, hotbars, quality) and an Actions
  tab. The Quick switches are on their settings tabs too.
- The speed row answers at once: the step you pick shows before the
  server confirms it, and the speeds you cannot use now are struck
  through, do nothing and say so (#37).
- The floating hotbars swapped pages: the F-key bar is on belt page 12 and
  the other on page 11, as in other clients, so a belt set up there
  carries over (what was on the two bars changes places once) (#38).
- Stacks move the vanilla way: Shift+click and Ctrl+Shift+click send the
  game's own transfer (the custom stack handling is gone) (#15).
- Containers with fewer than 12 slots (drying frames, fireplaces, kilns…)
  have no search, list, stack and sort buttons; a switch in Settings → Items
  brings them back (#17).

### Fixed
- Quest helper: a real dash instead of `\u2014`, and the lines are no
  longer cut off (#18).
- Action bar: the page number is no longer cut off (#19).
- Critter rings only on creatures, and no danger ring on a mammoth skull,
  whale parts or dead and knocked-out animals (#20).
- Pickling brains (and other curiosities with a progress meter outside the
  study) no longer show the study time. Items with a progress meter outside
  the study show the percentage in place of the circle (Settings → Items)
  (#33).
- Cheese rack labels show (the tray on each shelf was not found); the gate
  hotkey now also tells visitor gates apart (#39).
- Auto drink also drinks during other actions, and waits while a drink is
  still raising the stamina (#40).
- The smelter timer no longer disappears when its window is opened and
  closed before its items arrive (#41).
- Kith & Kin: the village and realm tabs in the new style (#44).

## 0.1.3 — 2026-12-02

### Added
- **Quest distances**: the people named in open quest steps are listed in
  the objectives card with distance and direction (from their map markers).
- **Quest arrow** replaced with Hearthlight's own: distance and direction in
  the tooltip, the map marker of the same name for far targets, and an
  estimate from two lines of sight when there is none; click it to walk
  toward the target.
- **Chunk grid** on the full map and the minimap: lines along the chunk
  borders, toggled with the grid button on either map, in Tools → World or
  the palette (#1).
- **Rock and ore highlights** on both maps: chosen kinds of tiles in their
  own colours. The ore button turns them on or off; right-click it for the
  Map highlights window, which lists the kinds seen on the map (#2).
- **Floating hotbars** (Tools → Interface → Hotbars): one with the keys
  F1–F12 on belt page 11, one without keys on page 12, so they never share
  slots with the main bar. Drag by the handle; stand a bar up or lay it
  across with its rotate button (#7).
- **Interface** tab in the Tools window: the action menu grid in the
  bottom-right corner (optional), a card showing the category the action
  hotkeys are in, and pouch and belt slots on the action bar.
- **Combat openings** as blocks of colour with their strength (Combat tab).
- **Horse vitals**: the vitals card shows a bar for every extra meter the
  server adds (pony power, wellfedness on horseback). Not yet checked in
  game (#8).
- **Options → Experimental features**: a panel for unfinished features,
  each off until turned on there.

### Changed
- **Vitals**: the numbers are beside the bars in plain text, with a state
  such as "Healing" after them in a dimmer colour (#5).
- The **recipe book** is experimental and off by default: the Recipe book
  tab, "To book" in the crafting panel, the ingredient groups and crafting
  the whole book appear only when it is turned on. "Craft this many",
  favourites and history are unaffected.

### Fixed
- **Tools window**: labels no longer run under the switches with wider
  system fonts (Windows); columns are as wide as their longest row and fill
  the window (#3, #6).
- **Container popups** (e.g. the belt on the action bar) open above the item
  when they would leave the bottom of the screen (#4).
- The crafting panel opened on its own (outside the Crafting window) cut
  off the recipe details when Info was on; the window now grows with them.

## 0.1.2 — 2026-12-02

### Added
- **Camera** tab in the Tools window: choose the camera type (Isometric,
  Follow, Free, Simple), and invert the turning and the tilting when
  dragging with the middle mouse button. "Next camera type" in the palette
  and as a hotkey.

## 0.1.1 — 2026-12-02

### Fixed
- Windows: the single jar no longer crashes when it is double-clicked with
  an old Java 8 (`NoSuchMethodError`). On a Java older than 17 it restarts
  itself with a newer installed Java, or explains what to install.
- Windows: the game view no longer stays black with display scaling; the
  jar sets the options the official launcher gives the client (no Java2D
  scaling, no Direct3D/DirectDraw use by Java2D).

### Added
- `ant dist` builds one runnable jar with everything inside.

## 0.1 — 2026-12-02

### Build
- Builds against JOGL 2.5.0 (runs on Apple Silicon); `run.sh` launcher.

### Interface
- **New look**: charred wood panels, amber and brass accents, line icons
  drawn in code. Window frames, buttons, check boxes, text fields, scroll
  bars, sliders, item slots, petal menus, tooltips and inner frames are all
  restyled.
- **Drawer rail** on the left: inventory, equipment, character, kin,
  crafting, map, Tools and options. Windows open docked beside the rail;
  drag one away to float it, drop it back next to the rail to dock it.
  Docked or floating, open or closed, position and docked order are kept
  across sessions.
- **Command palette** (Space): one search over actions, recipes, windows,
  commands and the items in open inventories. Pinned and recent entries
  first; browse action categories with an empty query; drag actions onto
  the belt.
- **Action bar**: hand slots and ten belt slots (1–0, Alt+number switches
  the page), with the palette prompt under them.
- **Vitals card**: health, stamina and energy as slim bars with the game's
  own numbers (health as current / soft / hard), the part beyond the soft
  HP darkened, and states such as "Healing".
- **Status strip**: time of day, season and moon; the next timer to finish.
- **Right column**: square minimap with buttons for claims, villages,
  provinces, icon settings and the full map; the fight view only during
  fights.
- **Objectives** above the chat, foldable; **chat** as a card.
- **Task card** above the action bar while an automation runs (Esc stops it).
- **Login and character selection** restyled.
- Text with emoji renders correctly.

### Inventories
- Search field per inventory (dims what does not match), **Sort** (by name
  and quality; larger items first, planned and sent in bursts), **Stack**,
  and an **item list** beside the grid (counts, best quality, click to take,
  Shift+click to move, hover to outline).
- Shift+click on a stack moves items between the inventory and the last
  opened container.
- Item quality on icons in tier colours.

### Tools (Tools window, palette, hotkeys)
- World: hide trees, hitboxes (three modes), information over objects
  (growth, contents, needs, quality, smelting time, damage), danger rings,
  auras for speed pads, rabbits and critters, extra radar icons, hide
  ground clutter.
- Combat: auto peace, re-aggro on flee, damage numbers with clearing options.
- Automation: auto drink, light fire, auto-pick nearby, refill all drinks,
  junk list and drop junk, stacking — one at a time through a task manager.
- Crafting: crafting window (craft menu, favourites, history, recipe book),
  extended crafting panel (ready/missing status, to book, craft this many,
  details), recipe book with needed ingredients, craft the book, ingredient
  groups.
- Items: timers in game time, curiosity time left and learning points per
  hour and weight, full tooltips at once, stack help left out of tooltips.
- Hotkeys for the tools in Options → keybindings → Hearthlight tools.

### Removed from the game screen
- Corner panels and button clusters, the action menu grid (kept hidden so
  its hotkeys work), the separate action search window, the sundial.
