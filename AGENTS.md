# AGENTS.md

Notes for coding assistants working on this repository. People should read [CONTRIBUTING.md](CONTRIBUTING.md); it says the same
things in more detail.

## Commands

- JDK 25 is required.
- Build and unit tests: `./gradlew build`. Must pass before every commit.
- Real client test: `tools/gametest.sh` (about 100 s, no window or network). Parts: `run`, `screens`, `fresh`. Screenshots land in
  `build/run/clientGameTest/screenshots`; look at them after changing anything that is drawn.
- Minecraft sources: `./gradlew genSources`, then search the sources jar under `~/.gradle/caches/fabric-loom`.

## Target

Minecraft 26.3 (unobfuscated, Mojang names), Fabric Loader 0.20.1, Fabric API 0.166.2+26.3, Java 25, Kotlin 2.5.0 with
fabric-language-kotlin 1.14.4+kotlin.2.5.0. `kotlin_version` and `fabric_kotlin_version` in `gradle.properties` move together.

## Layout

- `src/main/java`, `src/main/kotlin`: same packages in both languages. Kotlin compiles first and can see Java.
- `dev.dungeonkit.core`: no Minecraft imports. Parsers, run state, solvers, score maths. Everything here has tests in `src/test`.
- `dev.dungeonkit.mc`: Minecraft and Fabric glue (events, rendering, mixins, screens). No logic.
- `dev.dungeonkit.ui`: theme tokens and shared components (`Panel`, `Toasts`, `Sigil`, ...). Features never draw raw rectangles
  or text with their own colours.
- `dev.dungeonkit.feature.<name>`: one feature per package.
- `src/gametest`: the real-client test used by `tools/gametest.sh`.
- `src/test/resources/samples/`: real Hypixel chat, sidebar and tab list lines. Made-up lines are marked `# synthetic`.

## Adding things

- A feature: a package under `feature`, a `FeatureSpec` (id, name, description, category, default, options) registered with
  `Config`, and wiring in `DungeonKit.java`. See `feature/kit/KitCheckFeature.java` for a small example.
- An option: an `OptionSpec` in the feature's `FeatureSpec`.
- Either way, add a row to `docs/DEFAULTS.md`; `DefaultsTableTest` fails without it.
- A built-in theme: `core/theme/BuiltinThemes.java`. Theme packs (JSON, no code) are described in `docs/THEMES.md`.

## Conventions

- New code is Kotlin. Java callers: `@JvmField` on companion constants, `@JvmStatic` on companion factories.
- Null safety instead of null checks; no `!!` without a comment saying why it can't be null. No allocation in per-frame paths.
- Tabs for indentation.
- One feature or fix per commit.

## Never

The mod is display only. Never send input, packets, rotations, movement or chat for the player.
