# Hearthlight

An experimental Haven & Hearth client with a new interface, built on the
engine of the official client (network session, resources, renderer and the
`haven.*` widget API that the server's code uses; LGPL-3, see COPYING).

## Interface

- **Drawer rail** (left): inventory, equipment, character, kin, crafting,
  map, options. Windows open docked next to the rail; drag one away and it
  floats. Opening it from the rail docks it again.
- **Command palette** (Space, or the field under the action bar): one search
  over actions, recipes, windows and commands. Empty query browses the action
  categories. Up/Down, Enter, Esc; Backspace on an empty query goes back.
  Drag an action onto the belt.
- **Action bar** (bottom): hand slots and ten belt slots (1-0, Alt+number
  switches page).
- **Vitals card** (top left) with buffs under it; **status strip** (top
  center) with time, season and moon; **right column** with the minimap,
  objectives and the fight view; **chat** bottom left.
- Hotkeys: Tab inventory, Ctrl+E equipment, Ctrl+T character, Ctrl+B kin,
  Ctrl+O options, Ctrl+A map, Ctrl+C chat.

## Build and run

    JAVA_HOME=$(/usr/libexec/java_home -v 21) ant && ./run.sh

`lib/ext` (JOGL, LWJGL, Steamworks) is not in the repository; copy it from a
working hafen-client checkout.

## Code map

- `Hl*.java` — the new interface: `HlTheme` (colors, fonts), `HlDraw` and
  `HlIcons` (drawing), `HlDeco` (window frame), `HlRail`, `HlStatus`,
  `HlVitals`, `HlCard`, `HlActionBar`, `HlHands`, `HlPalette`.
- `GameUI.java` — places server widgets into the shell.
