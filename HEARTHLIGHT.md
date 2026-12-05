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

Tests of the logic that runs without the game (the palette's calculator and
matching, item amounts, status times, timers, the launcher's JSON reader,
version order and release picking) are in `test/`:

    JAVA_HOME=$(/usr/libexec/java_home -v 21) ant test

## Versions and releases

Three channels, all on GitHub Releases. The client shows its version on the
login screen and at the bottom of Options, with a badge for the channel.

| Channel | Version | Made from | On GitHub |
|---|---|---|---|
| Test build | `0.2.0-test.7` (TEST badge) | `test` | one rolling pre-release "Test build", replaced each time |
| Release candidate | `0.2.0-rc.1` (RC badge) | `test` | a pre-release of its own |
| Stable | `0.2.0` | `master` | a release marked Latest |
| Local build | `0.2.0-dev+commit` (DEV badge) | anything | not published |

`VERSION` holds the next release. Numbers are major.minor.patch: patch for
fixes only, minor for new features, major for a big break.

    ./release.sh test      # from test
    ./release.sh rc        # from test; notes from the CHANGELOG section of VERSION
    ./release.sh stable    # from master; then bump VERSION

Branches: feature branches → `test` → `master`. The jar is
`dist/hearthlight-<version>.jar`.

### Launcher

`launcher/src` is a small Swing program, `dist/hearthlight-launcher.jar`
(`ant launcher`; `release.sh rc|stable` attaches it). It reads the public
releases of the repository, picks the newest stable release, or the newest
release candidate when the player chooses that channel, downloads its jar
(checked against GitHub's SHA-256) into `hearthlight/` beside the game's
files (`~/.haven` or `%APPDATA%\Haven and Hearth`) and starts it with the
same Java; without a connection it starts the version it has. Test builds
are not offered. Releases up to 0.1.3 named the jar `hearthlight.jar`; their
version is taken from the tag. `-Dhearthlight.launcher.dir=...` points it at
another folder (for trying it out).

## Code map

- `Hl*.java` — the new interface: `HlTheme` (colors, fonts), `HlDraw` and
  `HlIcons` (drawing), `HlDeco` (window frame), `HlRail`, `HlStatus`,
  `HlVitals`, `HlCard`, `HlActionBar`, `HlHands`, `HlPalette`.
- `GameUI.java` — places server widgets into the shell.
