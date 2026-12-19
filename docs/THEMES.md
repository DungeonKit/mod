# Making a DungeonKit theme

A theme pack changes how DungeonKit looks, the way a resource pack changes Minecraft: drop it in a folder, pick it in `/dk`. It is **data only**: a JSON file and,
if you like, a few pictures. A pack can't run code, and DungeonKit never downloads anything for it.

## Where it goes

```
.minecraft/config/dungeonkit/themes/
  Ember/                 a folder ...
    theme.json           the only file you need
    pack.png             optional: its icon in the picker (a square PNG, at most 256 px; 32 or 64 px look best)
    textures/sigils/     optional: your own sigils, 16x16 PNG, named like the built-in ones (with "icons": "pack")
  Frost.zip              ... or the same files in a .zip
```

The folder's (or zip's) name is the pack's **id**: lower case, spaces become `-`, only letters `a-z`, digits, `-` and `_`, at most 32. "My Theme" is `my-theme`.
A pack can't take the name of a built-in theme (`cryptlight`, `vigil`, `competitive`). If a folder and a zip have the same id, the folder wins.
In a zip the files may be at the top or in one folder inside it (as zipping the `Ember` folder makes them). Only `theme.json`, `pack.png` and the sigils are read; nothing else in a pack is opened.

Packs are read when the game starts. `/dk theme reload` reads the folder again without a restart, and lists the packs it found and what is wrong with them (the game's log has every line).
Pick one with `/dk set theme <id>` (`/dk set theme ember`) or in the settings screen, where each pack shows its `pack.png` beside its name. If the pack is gone later, Cryptlight is drawn and your choice is kept, so the pack comes back when it is.
`/dk theme export <name>` writes the theme you are using now as a new folder, `themes/<name>/theme.json`, with every key written out and `extends` set to the built-in it comes from, then reads the packs again: change what you like and type `/dk theme reload`. It won't write over a folder that is there or take a name a theme already has.

## The smallest pack

```json
{ "extends": "vigil", "colours": { "accent": "#FF8A3D" } }
```

Vigil with an orange edge. Everything you don't set comes from the theme you extend. The full example below keeps Vigil's edge but sets `"style": "lines"`, so its panels are lines of text like Competitive's.

## A full example

This is `docs/example-theme/theme.json`, with every key set:

```json
{
  "format": 1,
  "name": "Ember",
  "description": "Vigil's lines with an orange edge and a warmer white.",
  "extends": "vigil",
  "panel": {
    "style": "lines",
    "corner": "square",
    "edge": true,
    "background": "always",
    "padX": 3,
    "padY": 2,
    "lineGap": 0,
    "bigNumber": 1
  },
  "motion": "alerts",
  "icons": "none",
  "colours": {
    "accent": "#FF8A3D",
    "title": "#FF8A3D",
    "chatPrefix": "#FF8A3D",
    "textPrimary": "#FFF4EA",
    "surface": "#D9140C08"
  },
  "defaults": {
    "starred_mobs.panel": false
  }
}
```

## Every key

| Key | Values | What it does |
|---|---|---|
| `format` | `1` | The version of this format. A newer number still loads; what this version doesn't know is left to the parent. |
| `name` | text, up to 24 letters | What the picker shows. Without it, the id. |
| `description` | text, up to 120 letters | One sentence, shown when you point at the pack in the picker. |
| `extends` | a theme's id | The theme it starts from: `cryptlight` (when left out), `orbit`, `vigil`, `competitive` or another pack's id. Chains are fine; a circle isn't. |
| `panel.style` | `slab`, `lines` | `slab`: Cryptlight's deepslate with header, sigil, big number, bars and dots. `lines`: Competitive's lines of text. |
| `panel.corner` | `cut`, `square` | A slab's corners cut by 1 px (the game's tooltip shape), or square. |
| `panel.rule` | `solid`, `dotted` | The line under a panel's or window's title: one line, or a pixel on and a pixel off (Orbit's). A dotted one is drawn a little lighter, so it parts the title as clearly. |
| `panel.edge` | `true`, `false` | Vigil's 1 px line down the left of a panel and toast, in `accent` (`gold` once earned), with the title in `title`. On a `slab` it also draws the slab flat, as Vigil does: no border, a hairline under the header. |
| `panel.background` | `always`, `switchable`, `never` | Whether a `lines` panel stands on `surface`: always, as the player's "Panel background" setting says, or never (text with a shadow). |
| `panel.padX` | 0 to 8 | Pixels between the panel's side and its text. |
| `panel.padY` | 0 to 6 | Pixels above the first line and below the last. |
| `panel.lineGap` | 0 to 4 | Pixels between two lines. |
| `panel.bigNumber` | 1 or 2 | The size of a panel's main value (Run's time, Score's number): 2 is Cryptlight's. |
| `alert` | (any) | Read and ignored: every alert is its title and subtitle alone. Old packs that set it still load. |
| `motion` | `full`, `alerts`, `none` | What moves on the HUD: everything; only an alert's short entry; nothing. "Reduce motion" in General still stops all of it. |
| `icons` | `sigils`, `orbit`, `pack`, `none` | The sigils on toasts and in lists: the built-in ones, Orbit's (a planet, rocket, satellite and comet, in starlight text), your own from `textures/sigils/` (any you leave out stay built-in), or none. |
| `colours` | see below | Any colour you want to change. `colors` works too. |
| `defaults` | `"feature": value` or `"feature.option": value` | Settings this theme would like, as `/dk set` names them. They are **offered** when someone switches to the theme (and `/dk theme defaults` takes them), never forced. Each is checked against the real settings: a setting that doesn't exist, or a value it can't hold (a number out of its range, a choice it doesn't have), is a problem and left out. A toggle takes `true`/`false`, a choice its name (`"always"`), a colour `"#RRGGBB"`. |

Bigger padding or line gaps make every panel bigger: at GUI scale 4 five panels already fill the screen, so a pack with big numbers may put panels on the chat there.

## Colours

`#RRGGBB`, or `#AARRGGBB` with transparency first (`#CC000000` is black at 80%).

| Key | Used for |
|---|---|
| `surface` | What panels, toasts and label plates stand on. |
| `raised` | Windows of the menus, the HUD editor's bars, tooltips. |
| `inset` | What is cut into the menus: text boxes, buttons, slider grooves, a switch that is off, the settings cards. |
| `border` | A slab's one 1 px edge. The line under a header is worked out: halfway from `border` to `raised`. |
| `borderHover` | A menu control's edge under the mouse (text box, slider, switch). |
| `edgeLit` | Read so that older packs still load, but drawn nowhere since DungeonKit's slabs lost their lit line. |
| `shade` | Outlines of sigils, the shadow of big numbers, a slider knob's edge. |
| `accent` | On, chosen, focus, progress: the 2 px edge of what is on, Vigil's edge, selection, bars. |
| `accentDeep` | A switch that is on, a slider's groove up to its knob. |
| `accentText` | What HUD text in the accent becomes: the accent itself in Cryptlight, white in the plain themes. |
| `gold`, `goldDeep` | Earned: S+, a personal best, a finished room. |
| `textPrimary`, `textSecondary`, `textMuted` | Values, labels, and what is unknown or over. |
| `title` | A `lines` panel's title ("Run:"); gold once earned. |
| `success`, `warning`, `danger`, `info` | Ahead or done, careful, behind or failed, neutral news. |
| `successColourblind`, `dangerColourblind` | The same in colourblind mode (blue and orange by default). |
| `healer`, `mage`, `berserk`, `archer`, `tank` | Class colours. |
| `track` | The empty part of bars and scrollbars. |
| `scrim` | The dark layer behind the settings screen and the HUD editor. |
| `chatPrefix` | The "[DK]" before the mod's chat lines. |

The settings screen (`/dk`), the HUD editor and their tooltips are drawn in `raised`, `inset`, `border`, `borderHover`, `shade`, `scrim`, `accent` and
`accentDeep` (the hover wash is the accent at 11 %), and so is the "Kit" of the DungeonKit name and the plate under a slot's label in a container. Their text
stays as it is. The DungeonKit mark, the categories' and the search box's pictures are the built-in ones (two tones, in secondary text), unless the pack has `"icons": "pack"` and its own
picture for them (`mark`, `general`, `search`, ... in `textures/sigils/`).

In the mod's chat lines, words in the accent (headings, "On", a new value) take your `accent`, and words that mean something take your `success`, `warning`
and `danger`; "[DK]" takes `chatPrefix`. The rest of the text keeps its colours, which read well on the game's chat background.

On the HUD, panels, alerts, toasts, world labels, boxes and slot marks take `accent`, `accentDeep`, `gold`, `goldDeep`, `success`, `warning`, `danger`, `info`,
`successColourblind`, `dangerColourblind`, the five class colours and `track` from the theme: a red delta in Splits is your `danger`, a mage's dot your `mage`, a
a gold panel's edge your `gold`. Puzzle pairs in the world (1, 2, 3...) borrow `warning`, `healer`, `info`, `berserk` and `tank` too, so a change there shows on them.
In colourblind mode what is drawn in `info` uses `successColourblind` instead (by default they are the same blue). The built-in sigils keep their colours
(set `"icons": "pack"` and draw your own).

Players know what green, red and gold mean: change them only for something that means the same. Keep text readable on `surface`: at least 4.5 : 1.

## When something is wrong

Nothing in a pack can crash the game.
- A file that isn't JSON at all (or not a `{ ... }` object) leaves the pack out; the picker lists it with the reason and the line, and it can't be picked.
  `//` comments are fine; a comma after the last entry is not.
- A key that is unknown, or a value that is wrong (`"padX": 12`, `"accent": "orange"`), is named in the picker and the log, and that one value comes from the parent.
  The rest of the pack works.
- An `extends` that names a theme that isn't installed, or a circle (`a` extends `b` extends `a`), is named, and the pack starts from Cryptlight instead.
- A `pack.png` that isn't a PNG, isn't square, is more than 256 px a side or 256 KB is named; the pack just has no icon. A sigil that isn't exactly 16x16 is named, and
  the built-in one is drawn in its place. Sigils are drawn in their own colours (an "off" one at half strength), so draw them in the colours you want to see.
- If the pack you picked is gone or broken at the next start, DungeonKit draws Cryptlight and keeps your choice, so it comes back once the pack is fixed.
