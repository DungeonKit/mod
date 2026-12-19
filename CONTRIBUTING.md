# Contributing

Bug reports, fixes and new features are welcome.

## Reporting a bug

Open an [issue](https://github.com/DungeonKit/mod/issues/new/choose) and fill in the bug form. The most useful things to include:
what you expected, what happened instead, the floor, your DungeonKit version, and the game log (`.minecraft/logs/latest.log`).
For problems with what the mod reads from Hypixel, turn on Debug logging in `/dk`, play until it happens again, and attach the log.

## Building

You need JDK 25. Everything else is downloaded by Gradle.

```
./gradlew build
```

builds the mod into `build/libs/` and runs the tests. It must pass before a pull request.

`tools/gametest.sh` starts the real game without a window, plays staged floor 7 runs with sample Hypixel lines, and saves
screenshots to `build/run/clientGameTest/screenshots`. It takes about two minutes and is not part of `build`. Run it, and look at the
pictures, when you change anything that is drawn. `tools/gametest.sh run`, `screens` and `fresh` run one part each.

To read Minecraft's sources, run `./gradlew genSources` once.

## Layout

- `dev.dungeonkit.core`: plain Java and Kotlin, no Minecraft imports. Parsing, run state, solvers, score maths. Covered by tests.
- `dev.dungeonkit.mc`: the glue to Minecraft and Fabric API (events, rendering, mixins, screens). Keep logic out of it.
- `dev.dungeonkit.ui`: theme colours and shared components. Features use these instead of drawing with their own colours.
- `dev.dungeonkit.feature.<name>`: one feature per package, each with its own setting to turn it off.

Tests live in `src/test`. Real chat, sidebar and tab list lines from Hypixel go in `src/test/resources/samples/`; a line you
made up yourself is marked `# synthetic`.

## Code style

- New code is Kotlin; existing Java stays Java unless you are changing most of a file.
- Tabs for indentation, as in the rest of the code (see `.editorconfig`).
- Comments say why, where the code can't say it. No comment for what a line plainly does.
- One feature or fix per pull request, with a message that says what changes for the player.

## The one hard rule

DungeonKit is display only. It never sends clicks, packets, movement, rotation or chat for the player. Pull requests that do
will not be merged, whatever the feature.
