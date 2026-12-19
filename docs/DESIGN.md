# DungeonKit design

How DungeonKit looks and behaves on screen. Code comments point here by section name, for example
`docs/DESIGN.md "Terminal board"`. Fresh-install defaults are in [DEFAULTS.md](DEFAULTS.md); the theme pack format is in
[THEMES.md](THEMES.md).

Every HUD element, highlight, screen and chat line is drawn with the tokens in `dev.dungeonkit.ui.Theme` and the components in
`dev.dungeonkit.ui`. A feature never hard-codes a colour or a spacing value, and never knows which theme is active: it says what
there is (a title, a value and its unit, rows, what a colour means) and the components draw that in the current theme.

## Principles
1. **Glanceable.** A player in a fight looks for about 200 ms. The most important number is the largest and brightest thing in an
   element; labels are dimmer.
2. **Quiet until it matters.** Outside a dungeon almost nothing draws. Alerts are rare. Colour always means something.
3. **Consistent.** Same panel, same row layout, same motion and same sounds everywhere. Learning one element teaches all of them.
4. **No jitter.** Numbers are right-aligned and the font's digits are all one width. An element never changes width from frame to
   frame: it keeps the room of the widest value it has shown this run, or will show (`Panel.reserveHero`, `Panel.Row.reserve`).
5. **Respect the game.** By default nothing covers the crosshair, the hotbar, the boss bar or the chat input. Everything can be
   moved, scaled and turned off.

## Identity
The default theme, Cryptlight: deepslate stone, bone-white text, and soul fire only where something is on.

- **Slab.** Panels, windows, buttons and tooltips share one shape: a fill and one opaque 1 px border, corners cut by 1 px like the
  game's tooltip (`UiDraw.slab`). No lit top line, no dark foot, no gradient. A header is a label over a 1 px rule.
- **The accent is a budget.** Soul (`#4CC2B8`) means on, chosen, focus or progress, nothing else. It appears on a switch that is
  on, the border of a button that stays on, focus brackets and the HUD editor's hover frame, the caret, progress bars and slider
  fills, the confirming button, Vigil's titles, the `[DK]` prefix and the wordmark's "Kit", and as the hover wash at 11 %. Never as
  a bar down the side of anything.
- **Gold is earned.** Gold (`#FFD54A`) is the only warm, saturated colour in the chrome and only means a personal best, S+ or a
  finished room. A panel turns gold as a whole, border and title, so the moment can be seen from the corner of the eye.
- **The number is the point.** A panel about one value shows it at 2x with a 1 px `shade` shadow and its unit small beside it: run
  time, score, the room's secrets. One per panel. Sizes are whole steps only, because 1.5x blurs the pixel font at GUI scale 3.
- **Sigils.** Each category, panel, class, alert kind and puzzle has a 16x16 pixel icon in two tones (body and dark outline). They
  appear in the settings sidebar and the HUD editor's list, where they help scanning; not on HUD panel headers, alerts or toasts.
- **Wordmark.** "Dungeon" in `text.primary` and "Kit" in `accent`, after the mark (a keystone with a flame in its keyhole).
- **No box in a box.** At most two levels: a window, and what is cut into it (text box, switch, cycle box, preview plate).
  Settings cards are parted by a 1 px rule; an open card stands on the `raised` surface without a border.
- **What is not stone, on purpose.** Boxes, outlines and beams in the world are light: a 2 px line in a token colour, because a
  plate would hide the mob or chest they mark. The chat prefix is plain `[DK]` text. The cells of a slot preview are a picture of
  the game's own slots.

### Colour
| Token | Value | Use |
|---|---|---|
| `bg.panel` | `#15171A` @ 86 % | HUD panel fill |
| `bg.raised` | `#1C1E22` @ 95 % | screens, toasts, tooltips, ClickGUI panels |
| `border` | `#3A3D44` | the one opaque 1 px edge of every slab |
| `rule` | `#2B2E33` | the line under a header, halfway between `border` and `raised` |
| `shade` | `#08090B` @ 80 % | sigil outlines, the big number's shadow |
| hover | `accent` @ 11 % | the one wash: under the mouse, the chosen line of a list |
| `text.primary` / `secondary` / `muted` | `#ECE6D8` / `#ADA799` / `#8E887B` | values and titles / labels / hints, units, disabled |
| `accent` / `accent.deep` | `#4CC2B8` / `#1F7A73` | see the accent budget above |
| `gold` / `gold.deep` | `#FFD54A` / `#A8681A` | earned |
| `success` | `#3FB950` | ahead of the personal best, done, correct |
| `warning` | `#E3B341` | close to a threshold, or short of a target |
| `danger` | `#F85149` | behind the personal best, death, wrong |
| `info` | `#58A6FF` | neutral highlights |

Class colours: Healer `#FF7AB6`, Mage `#4FC3F7`, Berserk `#FF7A45`, Archer `#FFC857`, Tank `#7BD88F`. Score tiers: S+ `gold`, S
`text.primary`, A `info`, B `success`, C and D `text.secondary`.

**Colourblind mode** swaps success and danger for blue `#58A6FF` and orange `#FF9F43` and adds a ▲ or ▼ glyph followed by one space
(`Theme.verdictPrefix`), so meaning never rests on colour alone. `ThemeTest` checks contrast over snow and in the dark
(`text.primary` at least 7, labels, accent, gold and states 4.5, `text.muted` and `danger` 3) and that the accent stays at least 60
(RGB distance) from every state and class colour.

### Type and spacing
- The game's font, 10 px lines. Two sizes: 2x for big numbers and alert titles, 1x for everything else. Nothing gameplay-critical
  below 1x. A kept width follows `ui.FontVersion`, since a resource pack can change the font at any time.
- Text on a panel has no shadow, except the big number's `shade`. Text drawn straight over the world has the game's shadow.
- Times: `m:ss.t` under an hour, deltas signed and coloured (`-1.2` success, `+3.4` danger). Never a decimal the source doesn't
  have: scoreboard times are whole seconds. Counts as `12/14`.
- Sentence case for labels ("Blood opened"). Units in `text.muted`.
- 4 px grid; panel padding 6 px across and 4 px down; 2 px between rows, 6 px between sections. Positions snap to whole pixels.
- **Sharp sizes** (`core.hud.HudScale`): text is sharp only where GUI scale times HUD scale times the element's scale is a whole
  number, so every size control stops only there.
- **Default column** (`core.hud.HudStack`): panels that were never moved flow down the top-left column with a 6 px gap and start a
  new column before they reach the chat. A panel that can't flow on goes to the first free spot beside or below the others.
  `feature.DefaultLayoutTest` checks every scene at GUI scales 2 to 4 on 16:9 and 21:9 and in a small window: no panel on another,
  on the hotbar, crosshair or boss bar, or off screen.
- **The game's sidebar** (`core.hud.SidebarRule`, option "Hide sidebar"): where a panel lies on it in a dungeon, the sidebar is not
  drawn, except in the Wither King's phase, where it lists the dragons' health.

## Themes
The player picks how the HUD looks. A theme controls surface, padding, header, the size of the main value, row layout, gold,
colours and motion; meaning (state, class and tier colours, colourblind glyphs, sounds, timing, positions) is the same in every
theme. In the code, `ui.Look` is the active theme (`Look.current()`), and a `Panel` keeps the look it was laid out in.

**Choosing:** "Theme" is the first setting in General (`ui.config.ThemePicker`): one sample per theme, each a small panel and an
alert on a plate that stands for the world, under the theme's name. A click picks one and it applies at once, also with
`/dk set theme <id>`. Run state, best times and moved panels stay.

### Cryptlight
The default, described under "Identity": slabs, 14 px headers over a rule, the main value at 2x, label left and value right.

### Orbit, the space theme
Cryptlight's layout to the pixel and its motion, in another material:

| Element | Orbit |
|---|---|
| Surface | ink navy `#0F1422` @ 86 %, raised `#161C2E` @ 95 %, border `#2C3552`, square corners |
| Header rule | dotted (one pixel on, one off) in `#4D5670`, on panels, windows, cards, ClickGUI panels and the terminal board. Nothing else is dotted |
| Text | `#E6EBF5` / `#A7B0C4` / `#848DA3`, on panels and in menus |
| Accent | starlight `#A9BCFF` (deep `#3E4C80`), never violet |
| Sigils | its own set in Orbit's colours, with a planet, rocket, satellite and comet in place of some shared drawings |
| Stars | two star layers of prime sizes (`ui.Starfield`), so their repeat is never visible; clusters and empty patches, single pixels, a few 2x2 stars and four small sparkles, and two faint constellations. Only behind screens, never behind HUD panels. On the title screen they drift slowly right |
| Left out | nebula gradients, glow, lens flares, decorative brackets, a second accent |

### Vigil
Cryptlight's layout to the pixel (`PanelThemesTest.vigilIsCryptlightsLayoutToThePixel`) drawn flat: `#000000` @ 80 %, square, no
border. The title is in the accent (gold when earned) over a full-width hairline. Text in plain whites (`#FFFFFF`, `#C8CCD2`,
`#9AA0A8`). Bars are flat. Only alerts move (a short entry); panels and toasts change at once.

### Competitive
The information and nothing else:
- A flat `#000000` @ 80 % rectangle, 3 px padding across and 2 px down, no gap between lines. Option "Panel background" off: no
  rectangle, text with the game's shadow.
- No header. The first line reads `Title: value status unit`, for example "Run: 4:07 F7 Clear" or "Score: 279 S 21 to S+".
- Rows read `Label: value note` from left to right. No class dot: the name has the class colour.
- The split table after a run keeps columns, because it is read by comparing rows.
- Alerts: the title at 2x with the game's shadow and its subtitle, no rectangle. Subtitles that only explain the title are left
  out (`core.alerts.Subtitle`), so nothing needed may stand only in one of those.
- No motion anywhere, as if Reduce motion were on.

### Measured
With the default panels at GUI scale 4 on 1080p (tested in `HudEditorTest` and `PanelThemesTest`), no panel lies on the chat in
any theme, and Splits stands below Run. Competitive's 80 % black gives `text.primary` a contrast of 12.6 over snow, labels 7.8 and
muted text 4.8. Without the background nothing is guaranteed, so the background is on by default and the option's description
says what turning it off costs.

## Theme packs
A theme is data: a `core.theme.ThemeSpec` with every token set. The built-in themes are specs (`core.theme.BuiltinThemes`), and a
player's own theme is a pack that starts from one of them. A pack never runs code and nothing is loaded from the network. The
format and every key are in [THEMES.md](THEMES.md); an example pack is in [example-theme/](example-theme/).

Colour **roles** say what a colour is for (`surface`, `accent`, `accentText`, `title`, `textPrimary`, `success`, `healer`,
`chatPrefix` and so on), not how it looks; each role means the same in every theme. Colours made from others (the hover wash, the
header rule, a pill's tint) are worked out from the roles. A pack can't move panels: places are tested per window size, and a
pack's bounds on padding and line gap keep its panels within what those tests allow.

### The pack on disk
`config/dungeonkit/themes/<Name>/theme.json`, with an optional `pack.png` (its icon in the picker, square, at most 256 px) and
`textures/sigils/*.png` (16x16), or the same as `<Name>.zip`. The id is the folder or zip name in lower case with spaces as `-`
(`ThemeFile.idFor`). `extends` names a built-in or another pack (none means `cryptlight`); each value comes from the nearest theme in
the chain that sets it (`ThemeResolver`). A missing parent or a loop is a problem, and the chain ends at Cryptlight.

A broken file never crashes the game. A file that isn't one JSON object leaves the pack out; the picker lists it greyed with the
reason. An unknown key or a bad value is a problem for that key only, and the value comes from the parent; the picker shows the
count and the list as a tooltip. If the chosen pack is gone at start, Cryptlight is drawn and the config keeps the pack's id.
`/dk theme reload` reads the folder again; `/dk theme export <name>` writes the theme drawn now as a full `theme.json`.

### Menus
`ui.MenuColours.of(spec)` is the one place the menus take colours from: windows and tooltips from `raised`, buttons and text boxes
from `inset`, edges from `border` (`borderHover` under the mouse), the scrim from `scrim`, and selection, focus, caret and switches
from `accent`. Menu text uses the theme's own text colours where the menus stand on a surface of the theme's own (Orbit, or a pack
that recolours `raised`), otherwise Cryptlight's.

## Components
### Panel
A slab with an optional header (title left, small status right, a rule under it), an optional big number, and rows. Titles are one
word in sentence case ("Run", "Splits", "Score"), plural for a list ("Crystals", "Terminals"). The header status is
`text.primary` for a number the panel is about, `text.secondary` for context (a floor code), the tier or state colour for a value
on a scale, and a muted `—` while unknown.
- **Row:** label in `text.secondary` on the left, value in `text.primary` right-aligned, an optional note before the value. Player
  rows have a class-colour dot; a dead player's name dims to `text.muted` and the value says "Dead" in `danger`.
- **Count towards a target** (`Panel.Row.countTo`): "31/41", plain until met, then success.
- **Progress bar** (`Panel.bar`): 3 px, flat; `accent` while under way, success when full, over a `#FFFFFF` @ 10 % track. Always
  next to the number that says the same.
- **Gold** (`Panel.gold`): border and title together while the thing earned is true.
- Rows that come later in the run (Splits, Score) get their room from the start (`Panel.keepRows`), so nothing moves sideways when
  they appear.

### Table
The split table after a run: a panel whose rows have one extra value (`Panel.Row.column`) in a right-aligned column between label
and note, named in the header line ("Segment"). At most label, segment, delta and time. One cell may be marked, in `danger` with
`▼ ` in both palettes. It replaces its panel for 15 seconds without moving the other panels; where it doesn't fit, a narrow
version is drawn (`HudElement.narrow`), and failing that the usual panel stays.

### Alert
Centred above the crosshair: the title at 2x in the colour of what it means, and 2 px under it a short subtitle in
`text.secondary`. Nothing else. One at a time; a new one replaces the current one if it matters more, is of the same kind, or the
current one has been up for a second. Panels it lies on fade to 15 % while it is up (`ui.hud.PanelFade`).

### Toast
A slab at the right edge for news that isn't urgent: a personal best, a saved capture, a teammate back alive, the lobby briefing.
Its title colour says the kind (`accent` for the mod's own messages and the party, `gold` for a personal best, `warning` when
something failed or is still open), the body is `text.secondary`. It takes the topmost free spot from y 56 down, on no panel,
hotbar or chat (`core.hud.ToastSpots`). Once up it never moves or changes width, unless a panel comes onto it; then it moves to a
free spot or leaves. Up to three at once, then they queue.

### Chat line
`[DK]` in the theme's `chatPrefix`, then the message, built with `ui.command.ChatLine`. One line; identical lines within 2 seconds
collapse. On and off are the pills "On" (accent) and "Off" (muted). A line may end in muted hints after ` · `; clicking one types
its command and never runs it. A change confirms the new state and offers "undo"; an error names what was typed in `danger` and
hints the next step. Every line of `/dk help` fits one chat line.

### World highlights
A box is a 2 px outline in the token colour with a 12 % fill. Kinds marked at the same time differ by shape as well as colour:
filled, outline only, or outline with a band round the middle (`WorldHighlight.band`); the Mobs panel's dots match those shapes.
Marked mobs have three styles ("Highlight style"):
- **Box:** the 2 px outline. Competitive's default.
- **Lock-on:** the box at 1 px with four corner brackets round it on screen (`ui.LockOn`), square to the screen at any distance.
  They breathe out by 1 px every 2.4 seconds unless motion is off. Only round mobs in line of sight, never through walls.
- **Outline:** the box at 1 px only.

Puzzle answers (Three Weirdos, Tic Tac Toe, blazes, creeper beams) are places to act, not targets, and keep their own look.

**World labels** stand on a small `bg.panel` plate with cut corners and hide behind blocks like the boxes; labels over blazes are
drawn on top, because blaze smoke would hide them. Over a player a label stands above the game's name tag.

### Target card
The marked mob or teammate under the crosshair (20 blocks) or just hit, otherwise the boss whose bar is up
(`core.target.BossHealth`). It floats below and right of the crosshair, outside the column, and stays 2 seconds after you look
away. A plate without border or header: for a teammate their face, name, class and level; for a mob or boss the name and a bar
with the health left in it. No health bar for teammates, because the game doesn't send their real health.

### Slot highlight
Marks in a container: a 1 px outline round the slot's 18 px cell with cut corners, a 1 px `bg.panel` line inside it and a 20 %
fill. The dark line is what makes it stand out on glass panes. Outline only, fainter, means "coming up". It uses `info`, because
terminal panes are themselves red and lime. A slot that needs more than one click carries a small label: `2` is two left clicks,
`-1` one right click.

### Controls
- **Switch:** 22x10, cut in; `accent.deep` with an `accent` edge when on; the knob glides across (200 ms), so its place says the
  state too.
- **Slider:** a 5 px groove, filled from `accent.deep` to `accent` up to the knob. "HUD scale" stops only at sharp sizes.
- **Button:** an 18 px slab; hovered, its border goes to `borderHover` with the hover wash. One that stays on has an `accent`
  border. One that does nothing now (Reset at the defaults) is drawn off.
- **Selection brackets:** four corners outside the element in `accent`. Open corners mean selected or focused, a closed frame
  means hovered.
- **Tooltip:** a `raised` slab beside the mouse, or below what has the keyboard focus, never over it.

### Preview
Every panel has realistic sample data for the HUD editor and the settings screen. All of it is one run (`core.sample.SampleRun`:
F7, 3:05 while clearing, 4:07 in Maxor's phase, won at 6:47), so two panels side by side never contradict each other. A panel that
depends on the moment has a preview per scene (`HudElement.preview(scene)`). A feature that marks slots previews them on a piece of
that container (`SlotSample`), one with a toast previews the toast (`ToastSample`), one with an alert previews the alert
(`AlertSample`).

Every element also has the other states: **hidden** when it doesn't apply, **unknown** (a muted `—`, never `0`), and **live**.

## Motion
- **Quiet motion.** What appears fades in and slides at most 2 px towards its place (`Theme.MOTION_SLIDE`), ease-out, never past
  it: alerts 2 px down in 120 ms, toasts 2 px from the right in 120 ms, screens 2 px up in 160 ms. Nothing overshoots, flashes,
  lifts, bounces or cascades.
- Interpolate by frame time, never by tick. Ease-out cubic, 120 to 250 ms. **Numbers count up or down** to their new value.
- A panel's height eases when rows come or go (200 ms); a row that comes fades in once the panel reaches below it.
- Closing a screen never delays the game: it closes at once and what is left fades out (`mc.LeavingScreen`).
- **Reduce motion** turns every animation into an instant change.

## Screens
### HUD editor
`/dk gui`: every element of the scene in its preview over a 50 % scrim. Drag to move, scroll to scale (only to sharp sizes), snap
to edges, the centre and other elements with guides; Shift turns snapping off. Positions are stored relative to the nearest edge,
so a layout survives window and GUI scale changes. Buttons: Reset element, Reset all, Scene, Grid, Done.

**Scenes:** "Scene" goes through All, Clearing, Boss and After a run (`ui.hud.HudScene`). Each shows what is on screen together at
that moment, in the places and forms the game gives it; panels that take turns (the puzzle rooms, crystals and terminals) show one
at a time.

**Small form:** a right click on a panel, or S with it selected, shrinks it to its header line with its one value ("Run 4:07",
"Score 278 S") and back (`ui.hud.SmallForms`). Saved with the position; "Reset element" makes it full again.

**Nothing to show:** with no panel drawn, one line says why ("Every panel is off. Turn one on in /dk.").

### Settings screen
`/dk classic`: a sidebar of categories and a list of feature cards, each with name, one-line description, switch, options and a
live preview. The search filters as you type. Changes apply and save at once.

### Keyboard
Everything the mouse reaches, the keys reach too, in the settings screen, the HUD editor and the ClickGUI. Tab and Shift+Tab go
through every control in reading order and round again. Enter does what a click does. Left and Right change the focused control
(a switch, a slider step, with Ctrl a tenth of its range, a choice, a card shut or open). In the HUD editor the arrows nudge the
selected element by 1 px (Shift: a grid step), + and - scale it, Ctrl+Z and Ctrl+Y undo and redo. Focus is shown with the
selection brackets. The mouse takes over as soon as it moves; typing goes to the search box.

## Wording
- Sentence case, short, the same term everywhere ("Blood opened", not "blood rush done!!").
- An option's description is one short sentence.
- An alert's title is the thing and what became of it in up to 20 letters, or the one thing to do ("Open Hope's chest"). The
  subtitle adds who, why or until when, never repeats the title, and has no full stop.
- "Personal best" is the fastest won run on a floor, always in full. "Best times" are everything saved for a floor. A "segment" is
  the time from one split to the next; "possible" is the best segments added up.
- What failed is "... not saved" or "... not read", with what to do next.

## Sound
The game's own sounds, three severities: info (a soft chime: good or expected news), warning (a two-note rise: act now) and
critical (a sharp hit, only for Low health). Each alert has its own volume and switch. The same sound never plays more than once a
second. The terminal board's click is a quiet tick for each click it sent.

## ClickGUI
A second front end for the same settings: one draggable panel per category, its features as modules that switch with a left click
and open their options with a right click, and a search at the bottom. Both front ends read and write the same `Config`, and the
row editing is shared (`ui.config.OptionEdits`), so a click does the same in both.

- **Layout** (`ui.clickgui.ClickGuiLayout`): header 20, module row 16, option row 14, search box 150x18 at the bottom centre with
  "Classic" left of it and "HUD editor" right of it. Every panel is as wide as its longest name needs, so no name is ever cut; the
  columns wrap instead. At the start no two panels overlap at any window size; a panel taller than its room scrolls inside.
- **Search** uses the classic screen's matching. A search with no match hides the panels and says so on a plate.
- **Drag:** a press on a header grabs the panel and brings it to the front; it stays whole on screen. A right click on a header
  folds it.
- **Keyboard:** as in "Keyboard" above. Tab goes through each panel's header, its modules, an open module's options and their
  reset marks, then Reset, Classic and HUD editor.
- **Remember places:** moved panels are saved as fractions of the room they can move in (`ui.clickgui.PanelPlace`), not pixels, so
  a panel stays in the same part of the screen at every GUI scale. Places and folds are kept in
  `config/dungeonkit-clickgui.json`, not in the config. "Reset" and `/dk clickgui reset` put the start layout back.
- **Ways in:** `/dk` opens the ClickGUI while it is on, `/dk classic` and `/dk clickgui` open their screen, and the "Open settings"
  key (Right Shift by default) does what `/dk` does.
- **Per theme:** Cryptlight's panels are `raised` slabs with the category name over a rule; an on module's name is
  `text.primary`, an off one's `text.muted`; the world behind is dimmed and blurred. Vigil is flat with the title in the accent.
  Competitive is flat, without blur or motion. Modules and folds ease open where the theme has motion.

## Terminal board
When an F7 or M7 terminal opens, the player sees a board instead of the chest: only the slots that matter, as tiles, with the
solution on them (`core.terminal.board`, `ui.terminal`). `mc.TerminalBoardScreen` extends the game's chest screen, so the same
container stays open and the server's slot updates keep coming. A container with an item the terminal never holds, or still empty
after a second, stays the game's chest.

**Board** (`Board.of`): the slots without the black filler, on a grid cut to the columns and rows they use. Each tile has a face
(order number, first letter, colour, clicks left, or plain) and a status: `NEXT` (click now), `AHEAD` (the next two numbers),
`TODO`, `DONE`, `WRONG` (not an answer), `IDLE`. The header says what to do ("Click in order", "Starts with 'A'") and the
progress ("3/14"). "Click the button on time!" is a board too, with its moving pane read from the server's slots only.

**Layout** (`BoardLayout.of`): a centred frame, header on top, tiles under it. The "Board size" option scales tiles and gaps; a
board that doesn't fit the screen shrinks its tiles rather than clip.

### Click rules
`BoardClicks.press` is the only place that sends a click.
- One click of the player on a tile sends at most one container click on that tile's slot, at once: the same click the chest
  screen would send. No queued or early clicks, no clicks on a timer, never several slots from one click.
- A click on a gap, the header or outside sends nothing.
- A clicked tile is pending until the server changes that slot, a new container opens, or 500 ms pass. A click on a pending tile
  sends nothing, so the board never runs ahead of the server. The board always shows the server's container, never a guess.
- "Block wrong clicks" (off by default) keeps back a click that can't be right. Nothing is ever clicked for the player.
  `TerminalBoardClickPathTest` checks that nothing else sends container clicks.

### Feedback
A tile that becomes done eases into its done look over 120 ms. A wrong click, sent or blocked, turns the tile's edge `danger` for
250 ms: a colour change, so it shows with animation off too. "Animation" follows the theme by default; Reduce motion stops it.
"Click sound" plays a quiet tick for each click that was sent.

### Settings card
The Terminal helper card previews a small "Click in order" board in the current look, with the card's "Solution marks" and "Board
size" (`ui.config.BoardSample`).

### Per theme
Drawn by `ui.terminal.BoardPaint`. Cryptlight: a header over a rule, slab tiles, the tile to click in the accent. Orbit: square
tiles and the dotted rule. Vigil: the title in the accent over a hairline, flat tiles with an accent edge on `NEXT`. Competitive:
plain title and progress, flat tiles, no motion. Colour tiles keep the game's dye colour of their item in every theme.

`/dk practice [order|panes|same|starts|select]` opens the same board over a local random terminal (`core.terminal.practice`):
nothing is sent, and the best time per kind is saved.

## Themed screens
The game's own screens in the active theme: the title screen, the pause menu, containers (Hypixel's menus are chests), tooltips and
the menus before a world is loaded. Option section "Screens" has a master switch and one per screen and element.

**Rules for every screen:**
- **Draw only.** Mixins replace only the drawing they restyle. No click, key, focus or narration code changes; widgets and slots
  stay where the game puts them, at their size.
- **Exact classes only.** A screen is themed when its class is one of ours, not a subclass, so another mod's screen keeps its own
  look. Buttons are themed only on screens we theme.
- **Step back.** If our drawing throws, that screen goes back to the game's look for the session and the log says so once
  (`ScreenSkin.fail`). If a mod that restyles a screen is loaded (`mc.screens.ScreenCompat`), we leave that screen alone.
- **No frame cost:** nothing allocates per frame; nothing builds a texture while drawing.
- **Pixel-true:** whole GUI pixels, the game's font at 1x, colours from `Look` and `MenuColours`, so packs follow.

**Pieces:**

| Piece | Cryptlight | Orbit | Vigil | Competitive |
|---|---|---|---|---|
| Window or container frame | `raised` slab, cut corners | the same, square | flat black @ 90 %, square | as Vigil |
| Title | `text.primary` over a rule as wide as the slot grid | the rule dotted | in the accent over a hairline | no rule |
| Slot | a 16x16 cell in the cell colour under the item; 2 px of frame between cells | square | white @ 7 % | as Vigil |
| Button | slab; hover: `borderHover` and the wash | square | white @ 7 % plate, accent frame on hover | dark plate, white frame on hover |
| Title backdrop | the game's deepslate bricks darkened, a few soul embers drifting up | the star sky with a planet in the bottom right and a small moon | flat `#0B0C0E` | the game's panorama |

**Title screen.** The game's logo and splash stay. Under them the wordmark ("Wordmark" option). Every button is themed in place.

### Pause menu
A window round the game's buttons, its title left-aligned over a rule (`core.screens.PauseLayout`), and a DungeonKit row
("DungeonKit" and "HUD editor") 12 px under the lowest button. Buttons other mods add count; the row is left out where it doesn't
fit.

### Containers
The frame at the container's size and place, a cell under each of the menu's slots (from `menu.slots`, so any layout is right),
then what that screen needs besides slots. The title and "Inventory" are recoloured only where the game draws them in its default
grey. Overlays on slots (terminal marks, leap marks) are drawn after, unchanged. A container class without a piece list stays
the game's. In the player inventory the player stands on a cell-coloured plate.

### Hypixel filler
Blank-named black or grey glass panes (`core.screens.Filler`) are not drawn and get no hover wash or tooltip, so a menu's real
buttons stand on their own. The slot still clicks as before. Option "Hide filler panes".

### Tooltip
A slab on `raised` exactly where and as big as the game's, only on themed screens. An item with its own tooltip style keeps it, and
Hypixel's own text colours stay.

### Machines
Crafting table, furnaces and brewing stand: the frame and cells without a title rule (the machine starts right under its title),
the result slot in a 24x24 cell. Arrows, flames, bubbles and the brewing coil are the game's shapes flattened to one colour
(`core.screens.Glyphs`) in `text.muted`; what is lit or in progress is the same shape in the accent, cut to the part the game
fills.

The **anvil** has its name box as an inset cell at the game's place; its error is a cross in `danger` over the arrow. The
**enchanting table**'s three rows are cell-coloured plates, sunk while they can't be taken.

### Villager
The trade part is drawn as a machine (two cost cells, the arrow, the result cell); the trade list is a sunk well with a scroll
track beside it. Trade buttons are the game's buttons with the themed face. The villager's XP bar fills in the accent; the XP the
selected trade would add is a lighter tone of it.

### Smithing table
As the anvil without a name box: the frame, the template, base and addition cells, the result cell, the arrow in `text.muted`, and
the error as a cross in `danger`. The game's empty-slot icons and armour stand preview stay.

### Grindstone
The frame and three cells, with the stone behind the two input cells as three sunk plates where the game's outline has its legs
and body. The error as on the anvil.

### Stonecutter
The input cell, the result cell, and the recipe list as a sunk well with a scroll track. Each recipe is a cell-coloured plate; the
hovered one gets the wash and a 1 px frame, the chosen one the accent's wash and a 1 px accent frame.

**Menus before a world** (world select, server list, options and their sub-screens, packs, language and the like): only while no
world is loaded, because in a world the screen should show the world behind it. The game's panorama becomes the theme's title
backdrop (Orbit's sky stands still and has no planet there); lists stand in a well, the selected row has the accent's wash and
frame; text fields are inset cells; titles are drawn in the window title's colour over the theme's rule. Competitive keeps the
game's panorama and lists.

### One family
Each theme's title screen is its anchor, and the other screens quote it with an engraved motif cut into the screen's own surface:
two depths of its own colour, like a mark stamped into stone or metal. No outline, glow, gradient or shadow; light is told by depth
alone. Motifs are pixel art at 1x stored as run tables (`core.screens.Engravings`, drawn by `ui.screens.Engrave`, one fill per run).

| Screen | Orbit | Cryptlight | Vigil |
|---|---|---|---|
| Pause menu | the title's moon, half lit | a crescent moon over a crypt's double door | the watcher's eye, open |
| World select | the planet's arc low on one edge | a row of tomb slabs | a horizon with the eye rising |
| Server list | a few linked stars | three runes linked by a carved line | three watch-fires on a line |
| Options | a thin orbit with a moon on it | a ring of carved stones | a sundial's arc |
| Containers | a small crescent in the header corner | a soul flame in the header corner | the eye, closed to a line |
| Settings and ClickGUI | the planet and moon, small | the crescent and the door | the open eye |

Competitive stays plain. In a window the motif sits in the header, at most 16 px tall, never under text. On a backdrop it goes in a
corner clear of every widget (`core.screens.BackdropMarks`), or is left out.

### The field
Around that featured motif, the backdrops carry a field of smaller engravings as texture: a carved crypt wall in Cryptlight, a star
chart in Orbit, the watch's marks in Vigil (`core.screens.EngraveField`). Marks are scattered by a seeded throw with a spacing
check, never a grid: a few large marks far apart, many small ones between, a slow wave of density so some stretches are busier,
and marks may run off the edges. The field is made once per canvas size in steps of 256 px, so a small resize keeps every mark in
place, and drawing it allocates nothing. Its strength is about that of the title screen's constellation lines; under lists it is
fainter so the rows stay readable.
