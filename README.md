<img src="branding/logo-256.png" alt="" width="96" align="right">

# DungeonKit

A Fabric mod for Hypixel SkyBlock Dungeons. It shows what you need during a run: timers, score, teammates, puzzle answers,
terminal help, alerts. It only draws on your screen; it never clicks, moves or types for you.

![The run panels during a floor 7 run](docs/images/run-hud.png)

## [Download the latest version](https://github.com/DungeonKit/mod/releases)

DungeonKit 0.1.0 is the first public beta. It is new and has not been widely tested on Hypixel yet, so expect rough edges and
please [report what you find](https://github.com/DungeonKit/mod/issues/new/choose).

## Install

DungeonKit runs on **Minecraft 26.3** with Fabric.

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 or newer for Minecraft 26.3.
2. Put these jars in your `mods` folder:
   - [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3
   - [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) 1.14.4 or newer
   - `dungeonkit-0.1.0.jar` from the [releases page](https://github.com/DungeonKit/mod/releases)
3. Start the game with the Fabric profile and join Hypixel.

The `mods` folder is `.minecraft/mods` on the default launcher. Other launchers have their own folder per
instance ("Open folder" or "Mods" in the instance settings).

## Settings

Type `/dk` in chat to open the settings. `/dk gui` lets you move and resize the panels, and `/dk help` lists every command.
Most features start on; the full list of defaults, with the reason for each, is in [docs/DEFAULTS.md](docs/DEFAULTS.md).

![The settings](docs/images/settings.png)

## Features

During a run
- Run overview: time, floor, phase, clear %, secrets, crypts, deaths and rooms left.
- Split times against your personal best, with a table at the end of the run.
- Score estimate, with a short alert when S or S+ is in reach and a list of points lost after the run.
- Teammates: class, deaths and who is dead.
- Alerts for the key, blood opening, the last blood mobs, the Watcher and the Mimic.
- Blood mob timer for the blood camper.
- Secrets found in the current room.
- Boxes on starred mobs, minibosses and Fels.
- The health of the mob you are fighting beside the crosshair, and the class and level of the teammate you look at.
- A warning at low health.

Puzzles
- Three Weirdos, Tic Tac Toe, Higher or Lower (blaze) and Creeper Beams solvers.
- A message when a puzzle fails, while the points can still be won back.

Boss fights
- Terminal helper for floor 7: a clean terminal screen with the answer on the tiles.
- Open terminals marked in the world, and Goldor's terminal sections.
- Maxor crystals, arrow alignment, the real Livid.
- Mask and Phoenix timers.
- Class letters over teammates and in the leap menu.

Lobby and party
- A short briefing per floor: your best time and where the last run lost most.
- Party lineup in the lobby and the party finder.
- Kit check in the lobby: a warning when you are short on Spirit Leaps or Superboom TNT.
- `/dk want <item>` marks that item in chests.
- `/dk last`, `/dk runs <floor>` and `/dk bests` for your run history.

Look
- Four themes: Cryptlight, Vigil, Orbit and Competitive (less on screen, no motion).
- Minecraft's own screens (inventory, chests, menus) drawn in the theme. This can be turned off.
- Colourblind mode, reduced motion and a HUD scale setting.
- Theme packs: make your own with a JSON file, see [docs/THEMES.md](docs/THEMES.md).

![The four themes](docs/images/themes.png)

![A terminal with the answers marked](docs/images/terminal.png)

## Display only

DungeonKit reads what the game already shows you (chat, the sidebar, the tab list, the world) and draws on top of it. It sends no
clicks, packets, movement, rotation or chat for you, and it downloads nothing.

## Credits

Parts of DungeonKit are ported from [NoammAddons](https://github.com/Noamm9/NoammAddons) (CC0); the code says where, in a comment beside each part.

## License

[CC0 1.0](LICENSE): public domain. Use it however you like.
