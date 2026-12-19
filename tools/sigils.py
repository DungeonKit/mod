"""The sigils (docs/DESIGN.md "Identity"): 16x16 pixel icons as text, so they can be reviewed and edited in a diff.

    python3 tools/sigils.py

writes them as PNGs to assets/dungeonkit/textures/gui/sigil/, with the colours of Theme.java: <name>.png in violet and
<name>_gold.png and <name>_muted.png (off), those of alerts also in the state colours, the five classes only in their own colour;
and Orbit's set in sigil/orbit/ (its own text colours and shade; a planet, rocket, satellite and comet for the Run, Splits, Party
and alerts). Run it after changing a drawing or one of those colours.

Each row is the left half, 8 characters, and is mirrored; a 16-character row is used as it is.
  .  empty    k  outline    d  shade    a  body    b  light
The body colours come from the caller, so one drawing serves every accent (violet, gold, a class colour).
"""
import re
from pathlib import Path

ROOT = Path(__file__).parent.parent
THEME = ROOT / "src/main/java/dev/dungeonkit/ui/Theme.java"
OUT = ROOT / "src/main/resources/assets/dungeonkit/textures/gui/sigil"
# What stands for an alert, and so can have any state's colour: the ones marked true in ui.Sigil.
ALERTS = ("seal", "eye", "crystal", "weirdos", "key", "door", "mimic", "laser", "alerts", "mask", "speed", "kit", "heart", "hourglass", "sword")
STATES = {"primary": "TEXT_PRIMARY", "success": "SUCCESS", "info": "INFO", "warning": "WARNING", "danger": "DANGER"}
CLASSES = ("healer", "mage", "berserk", "archer", "tank")
# Orbit has a set of its own in sigil/orbit/: every sigil in its navy's shade and starlight text, and four drawings of its own.
ORBIT_IN_PLACE_OF = {"run_info": "planet", "splits": "rocket", "party": "satellite", "alerts": "comet"}
ORBIT_OWN = set(ORBIT_IN_PLACE_OF.values())

SIGILS = {
    # The mark: a keyhole-shaped keystone with a soulflame in it.
    "mark": [
        "..kkkkkk", ".kbbbbbb", ".kbaaaaa", ".kbaaaak", "..kaaakk", "..kaakkb", "..kaakbb", "..kaakbb",
        "..kaakab", "...kakka", "...kaakk", "...kaaak", "...kaakk", "....kddd", "....kkdd", "......kk",
    ],
    "general": [
        "......kk", "..kk.kbb", ".kbbkkba", ".kbaabaa", "..kaaaaa", "..kbaaad", ".kkaaadk", "kbaaadk.",
        "kaaaadk.", ".kkaaaak", "..kaaaaa", "..kaaaaa", ".kaaadaa", ".kddkkad", "..kk.kdd", "......kk",
    ],
    "run_info": [
        "..kkkkkk", ".kbbbbbb", "..kkkkkk", "...kb...", "...kbaaa", "...kbaaa", "....kbaa", ".....kba",
        ".....kb.", "....kb.a", "...kb..a", "...kb.aa", "...kaaaa", "..kkkkkk", ".kdddddd", "..kkkkkk",
    ],
    "puzzles": [
        "................", ".....kkkk.......", "....kbaaak......", "....kaaaak......", ".kkkkkaakkkkk...", ".kbbbbaaabbbbk..",
        ".kaaaaaaaaaaakk.", ".kaaaaaaaaaaaabk", ".kaaaaaaaaaaaaak", ".kaaaaaaaaaaaadk", ".kaaaaaaaaaaakk.", ".kaaaaaaaaaaak..",
        ".kaaaakkkaaaak..", ".kddddk.kddddk..", "..kkkk...kkkk...", "................",
    ],
    "boss": [
        ".k......", "kbk.kkkk", "kbakbbbb", "kabbaaaa", ".kaaaaaa", ".kaaaaaa", ".kakkkaa", ".kakkkka",
        ".kaakkaa", ".kaaaaak", "..kdaaaa", "...kkaaa", "....kaka", "....kaka", "....kdkd", ".....k.k",
    ],
    "alerts": [
        "......kk", ".....kbb", "....kkaa", "...kbbaa", "..kbaaaa", "..kbaaaa", "..kbaaaa", "..kbaaaa",
        "..kaaaaa", ".kbaaaaa", "kbaaaaaa", "kddddddd", ".kkkkkkk", ".....kaa", "......kd", ".......k",
    ],
    "hud": [
        "kkkkkk..", "kbbbbk..", "kbakkk..", "kbak....", "kbak....", "kkkk...k", "......kb", ".....kba",
        ".....kaa", "......ka", "kkkk...k", "kaak....", "kaak....", "kaakkk..", "kddddk..", "kkkkkk..",
    ],
    "search": [  # smaller than the rest: it stands in a text box
        "................", "................", "....kkkkk.......", "...kbbbbak......", "..kbbkkkaak.....", "..kbk...kak.....",
        "..kbk...kak.....", "..kbk...kak.....", "..kaakkkaak.....", "...kaaaaakk.....", "....kkkkkaak....", ".........kaak...",
        "..........kddk..", "...........kk...", "................", "................",
    ],
    # Earned: a personal best, S+, a finished room.
    "seal": [
        ".......k", "......kb", "......kb", ".....kba", "kkkkkkba", "kbbbbbaa", ".kbaaaaa", "..kbaaaa",
        "...kaaaa", "...kaaaa", "..kbaaaa", "..kaaaad", "..kaadkk", ".kaakk..", ".kkk....", "........",
    ],
    # HUD panels.
    "splits": [  # a banner: the marks along the way
        "..kk............", ".kbbkkkkkkkkkk..", ".kbakbbbbbbbbbk.", ".kbakaaaaaaaak..", ".kbakaaaaaaak...", ".kbakaaaaaak....",
        ".kbakaaaaaaak...", ".kbakaaaaaaaak..", ".kbakdddddddddk.", ".kbakkkkkkkkkk..", ".kbak...........", ".kbak...........",
        ".kbak...........", ".kbak...........", ".kddk...........", "..kk............",
    ],
    "party": [  # two behind, one in front
        "......kk", ".kkk.kbb", "kbbbkbaa", "kbaakbaa", "kaaakaaa", "kaaakaaa", ".kkkkdaa", "kbbkkkdd",
        "kbakbkkk", "kaakbbbb", "kaakbaaa", "kaakaaaa", "kdakaaaa", ".kkkaaaa", "...kdddd", "....kkkk",
    ],
    "lineup": [  # a banner with five pips
        ".......k", "......kb", ".kkkkkba", "kbbbbbaa", ".kkkkkkk", "..kbbbbb", "..kbaaaa", "..kbkkaa",
        "..kbkkaa", "..kbaaak", "..kbaaak", "..kbkkaa", "..kbkkaa", "..kaaaad", "..kddddk", "..kkkkk.",
    ],
    "kit": [  # a backpack
        "......kk", ".....kbb", ".....kbk", "...kkkkk", "..kbbbbb", ".kbbaaaa", ".kbaaaaa", ".kbaaaaa",
        ".kaaaaaa", ".kkkkkkk", "kkaaaakb", "kakaaakk", "kakkkkkk", "kakabbbb", "kdkddddd", ".kkkkkkk",
    ],
    "secrets": [  # a chest
        "........", "........", "..kkkkkk", ".kbbbbbb", "kbaaaaaa", "kbaaaaaa", "kaaaaaak", "kkkkkkkb",
        "kbbbbbkb", "kaaaaakk", "kaaaaaak", "kaaaaaaa", "kaaaaaaa", "kddddddd", ".kkkkkkk", "........",
    ],
    "eye": [  # what is in sight; the Watcher
        "........", "........", "......kk", "....kkbb", "..kkbbaa", ".kbbaakk", "kbbaakbk", "kbaakkkk",
        "kbaakkkk", "kdaaakkk", ".kddaakk", "..kkddaa", "....kkdd", "......kk", "........", "........",
    ],
    "crystal": [
        ".......k", "......kb", ".....kbb", "....kbba", "...kbbaa", "..kbbaaa", ".kbbaaaa", ".kbaaaaa",
        ".kkkkkkk", ".kaaadaa", "..kaadaa", "...kadaa", "....kdaa", ".....kda", "......kd", ".......k",
    ],
    # Puzzles.
    "weirdos": [  # somebody is lying
        "................", "..kkkkkkkkkkkk..", ".kbbbbbbbbbbbbk.", "kbaaaaakkaaaaabk", "kbaaaaakkaaaaaak", "kbaaaaakkaaaaaak",
        "kbaaaaakkaaaaaak", "kbaaaaaaaaaaaaak", "kbaaaaakkaaaaaak", ".kddddddddddddk.", "..kkkaadkkkkkk..", "....kadk........",
        "....kdk.........", "....kk..........", "................", "................",
    ],
    "blaze": [
        ".......kk.......", "......kbk.......", "......kbbk......", ".....kbaak..k...", "..k.kbaaak.kbk..", ".kbkkbaaaakkbk..",
        ".kbakbaaaaabak..", ".kbaabaaaaaaak..", "kbaaaaabbaaaaak.", "kbaaaabbbbaaaak.", "kaaaabbkkbbaaak.", "kaaaabkkkkbaaak.",
        "kdaaabkkkkbaadk.", ".kdaaakkkkaadk..", "..kkdddddddkk...", "....kkkkkkk.....",
    ],
    "tictactoe": [
        "kkkkkkkkkkkkkkkk", "kbkkkbkkkkbbbkkk", "kkbkbkkkkbkkkbkk", "kkkbkkkkkbkkkbkk", "kkbkbkkkkbkkkbkk", "kbkkkbkkkkbbbkkk",
        "kkkkkkkkkkkkkkkk", "kddddddddddddddk", "kkkkkkkkkkkkkkkk", "kkaaakkkkakkkakk", "kakkkakkkkakakkk", "kakkkakkkkkakkkk",
        "kakkkakkkkakakkk", "kkaaakkkkakkkakk", "kkkkkkkkkkkkkkkk", "................",
    ],
    "creeper": [
        ".kkkkkkk", "kbbbbbbb", "kbaaaaaa", "kbaaaaaa", "kakkkaaa", "kakkkaaa", "kakkkaaa", "kaaaaakk",
        "kaaaakkk", "kaaakkkk", "kaaakkkk", "kaaakkaa", "kaaakaaa", "kddddddd", ".kkkkkkk", "........",
    ],
    "checklist": [  # two ticks and a cross
        "..kkkkkkkkkkkk..", ".kbbbbbbbbbbbbk.", ".kbaaaaaaaaaadk.", ".kbaaakaaaaaadk.", ".kbkakakkkkkadk.", ".kbakaaaaaaaadk.",
        ".kbaaaaaaaaaadk.", ".kbaaakaaaaaadk.", ".kbkakakkkkkadk.", ".kbakaaaaaaaadk.", ".kbaaaaaaaaaadk.", ".kbkakaaaaaaadk.",
        ".kbakaakkkkkadk.", ".kbkakaaaaaaadk.", ".kddddddddddddk.", "..kkkkkkkkkkkk..",
    ],
    "mask": [  # a mask with a grin: it died for you
        "........", ".kkk....", ".kbbkkkk", ".kbabbbb", ".kbaaaaa", ".kbaaaaa", ".kaakkaa", ".kakkkka",
        ".kaakkaa", ".kaaaaaa", ".kakaaaa", ".kaakkkk", "..kaabbb", "..kdaaaa", "...kkddd", ".....kkk",
    ],
    "quiz": [
        "................", "....kkkkkkkk....", "...kbbbbbbbbk...", "..kbbaaaaaaabk..", "..kbaakkkkaaak..", "..kaaak..kaaak..",
        "...kkk..kbaaak..", ".......kbaaak...", "......kbaadk....", "......kaadk.....", "......kddk......", ".......kk.......",
        "......kbbk......", "......kadk......", ".......kk.......", "................",
    ],
    # Classes.
    "healer": [
        "........", "..kkkk..", ".kbbbbkk", "kbbaaabb", "kbaaaaaa", "kbaaaabb", "kbaaaabb", "kaaabbbb",
        "kaaabbbb", ".kaaaabb", "..kaaabb", "...kaaaa", "....kaaa", ".....kda", "......kd", ".......k",
    ],
    "mage": [  # a staff with its orb
        "..........kkkk..", ".........kbbbbk.", "........kbbaaabk", "........kbaaaaak", "........kaaaaadk", "........kaaaaadk",
        ".......kkkaaddk.", "......kbkkkkkk..", ".....kbak.......", "....kbak........", "...kbak.........", "..kbak..........",
        ".kbak...........", "kbak............", "kdk.............", ".k..............",
    ],
    "berserk": [  # a double axe
        "...kk...", "..kbk.kk", ".kbbkkbb", ".kbabkba", "kbaaabba", "kbaaaaba", "kbaaaaba", "kaaaabba",
        ".kaadkba", ".kadkkba", "..kk..ba", "......ba", "......ba", "......ba", "......dd", "......kk",
    ],
    "archer": [  # bow and arrow
        "...kkkkk........", "...kbbbakk......", "...kbkkbaak.....", "...kbk.kkbak....", "...kbk...kbak...", "...kbk...kbak...",
        "kkkkbkkkkkkbakk.", "kbbbbbbbbbbbbbbk", "kkkkbkkkkkkbakk.", "...kbk...kbak...", "...kbk...kbak...", "...kbk.kkaak....",
        "...kbkkaadk.....", "...kbaadkk......", "...kkkkk........", "................",
    ],
    "tank": [  # a shield
        "........", ".kkkkkkk", "kbbbbbbb", "kbaaaaab", "kbaaaaab", "kbaaaaab", "kbbbbbbb", "kbaaaaab",
        "kbaaaaab", "kaaaaaab", ".kaaaaab", ".kdaaaab", "..kdaaab", "...kdaab", "....kkdd", "......kk",
    ],
    # Alert kinds that none of the above stand for.
    "key": [
        "................", "...kkkk.........", "..kbbbbk........", ".kbbaaabk.......", "kbbakkaabkkkkkk.", "kbakkkkabbbbbbbk",
        "kbak..kaaaaaaaak", "kaak..kaaaaaaadk", "kaakkkkadkaakadk", "kaaakkaadkaakadk", ".kaaaaadkkddkddk", "..kddddk..kk.kk.",
        "...kkkk.........", "................", "................", "................",
    ],
    "door": [  # the blood door, half open
        "..kkkkkk", ".kbbbbbb", "kbbkkkkk", "kbkbbbbk", "kbkbaaak", "kbkbaaak", "kbkbaaak", "kbkaaaak",
        "kbkaabak", "kbkaabak", "kakaaaak", "kakaaaak", "kakaaaak", "kakddddk", "kdkkkkkk", "kkk.....",
    ],
    "mimic": [  # a chest with teeth
        "..kkkkkk", ".kbbbbbb", "kbaaaaaa", "kbakkaaa", "kaakkaaa", "kaaaaaaa", "kkkkkkkk", "kbkkbkkb",
        "kkkkkkkk", "kkkbkkbk", "kbbbbbbb", "kaaaaaaa", "kaaaaaaa", "kddddddd", ".kkkkkkk", "........",
    ],
    "terminal": [  # a screen with a command line
        ".kkkkkkkkkkkkkk.", "kbbbbbbbbbbbbbbk", "kbkkkkkkkkkkkkak", "kbkkkkkkkkkkkkak", "kakkakkkkkkkkkak", "kakkkakkkkkkkkak",
        "kakkkkakkkkkkkak", "kakkkakkkkkkkkak", "kakkakkbbbbkkkak", "kakkkkkkkkkkkkak", "kaaaaaaaaaaaaadk", ".kkkkkddddkkkkk.",
        ".....kaaaak.....", "...kkkaaaakkk...", "..kddddddddddk..", "...kkkkkkkkkk...",
    ],
    "laser": [  # a bolt: ready to fire
        ".......kkkkkk...", "......kbbbbk....", ".....kbbaak.....", ".....kbaak......", "....kbaak.......", "....kbaakkkk....",
        "...kbaabbbbk....", "...kbaaaaak.....", "...kkkkaak......", "......kaak......", ".....kaak.......", ".....kak........",
        "....kadk........", "....kdk.........", "....kk..........", "................",
    ],
    "speed": [  # a stopwatch
        ".....kkkkkk.....", ".....kbbbbk.kk..", ".....kkaakkkbak.", "...kkbbbbbbkkak.", "..kbbbkkkkbbbk..", ".kbbkkkkkkkkbak.",
        ".kbkkkkbbkkkkak.", "kbbkkkkbbkkkkaak", "kbakkkkbbkkkkaak", "kbakkkkbbbbkkaak", "kbakkkkkkkkkkadk", ".kakkkkkkkkkkak.",
        ".kaakkkkkkkkadk.", "..kaaakkkkaadk..", "...kkaaaaddkk...", ".....kkkkkk.....",
    ],
    # Orbit's own: drawn in its set in place of run_info, splits, party and alerts (ORBIT_IN_PLACE_OF).
    "planet": [
        "................", "................", ".....kkkkkk.....", "....kkaaaakk....", "...kkaaaaaakk...", "...kaaaaaaaakkkk",
        "...kaaaaaakkkaak", "...kaakkkkaaakkk", "..kkkkaaaakkkk..", "kkkaaakkkkaak...", "kaakkkaaaaaak...", "kkkkkaaaaaakk...",
        "....kkaaaakk....", ".....kkkkkk.....", "................", "................",
    ],
    "rocket": [
        ".......kk.......", "......kaak......", ".....kaaaak.....", ".....kaaaak.....", "....kaakkaak....", "....kakaakak....",
        "....kaakkaak....", "....kaaaaaak....", "....kaaaaaak....", "...kkaaaaaakk...", "..kakaaaaaakak..", "..kaakaaaakaak..",
        "..kaakkkkkkaak..", "..kkk.kaak.kkk..", "......kaak......", ".......kk.......",
    ],
    "satellite": [
        "................", "................", ".......kk.......", "......kaak......", "......kaak......", ".kkk..kkkk..kkk.",
        "kaaakkaaaakkaaak", "kakakkaaaakkakak", "kaaaaaaaaaaaaaak", "kaaaaaaaaaaaaaak", "kakakkaaaakkakak", "kaaakkaaaakkaaak",
        ".kkk..kkkk..kkk.", "................", "................", "................",
    ],
    "comet": [
        "................", ".kk.............", ".kak..kk........", "..kak.kak.......", "...kak.kak......", ".kk.kak.kak.....",
        ".kak.kakkkkkk...", "..kak.kaaaaaak..", "...kakaaaaaaaak.", "....kkaaaaaaaak.", ".....kaaaaaaaak.", ".....kaaaaaaaak.",
        "......kaaaaaak..", ".......kkkkkk...", "................", "................",
    ],
    "hourglass": [  # the last grains running out: the last of something
        "..kkkkkk", "..kbbbbb", "..kkkkkk", "...k....", "...k....", "....k...", ".....kaa", "......ka",
        "......ka", ".....k.a", "....k...", "...k..aa", "...kaaaa", "..kkkkkk", "..kddddd", "..kkkkkk",
    ],
    "heart": [  # a heart drained to its last third: low health
        "................", "..kkkk....kkkk..", ".kbbbbk..kbbbbk.", "kbkkkkbkkbkkkkbk", "kbkkkkkbbkkkkkbk", "kbkkkkkkkkkkkkak",
        "kbkkkkkkkkkkkkak", "kakkkkkkkkkkkkak", ".kakkkkkkkkkkak.", "..kbbbbbbbbbbk..", "...kaaaaaaadk...", "....kaaaaadk....",
        ".....kaaadk.....", "......kadk......", ".......kk.......", "................",
    ],
    "sword": [  # a sword held up: hit now
        "................", "................", "...........kkkk.", "..........kbbbk.", ".........kbbak..", "........kbbak...",
        ".......kbbak....", "......kbbak.....", "..k..kbbak......", "..kakbbak.......", "...kaaak........", "..kakak.........",
        ".kdk.kak........", "kdk..kk.........", "kk..............", "................",
    ],
    "dragon": [  # a dragon's head with a horn: the M7 dragons
        "................", "..kk............", ".kbak...........", "..kbak..........", "...kabkkkkk.....", "..kabbbbbbbkk...",
        ".kaakkaaaaaaakk.", ".kaakkaaaaaaaaak", ".kaaaaaaaaaaaaak", ".kaaaaaakkkkkkk.", ".kaaaaakddddk...", "..kaaaakkkkk....",
        "..kaaaak........", "..kaaaak........", "..kdddk.........", "...kkk..........",
    ],
}


def rows(name):
    """The 16 full rows of a sigil; fails on a drawing of the wrong size or with an unknown character."""
    out = [r + r[::-1] if len(r) == 8 else r for r in SIGILS[name]]
    if len(out) != 16 or any(len(r) != 16 or set(r) - set(".kdab") for r in out):
        raise ValueError(f"sigil {name}: need 16 rows of 8 or 16 of '.kdab'")
    return out


def tokens():
    """Colours straight from Theme.java as (r, g, b, a), so no picture can drift from the tokens."""
    src, out = THEME.read_text(), {}
    for name, a, rgb in re.findall(r"int (\w+) = argb\(([\d.]+)f, 0x(\w{6})\)", src):
        out[name] = tuple(bytes.fromhex(rgb)) + (round(float(a) * 255),)
    for name, rgb in re.findall(r"int (\w+) = 0xFF(\w{6});", src):
        out[name] = tuple(bytes.fromhex(rgb)) + (255,)
    for name, other in re.findall(r"int (\w+) = ([A-Z_]+);", src):
        out[name] = out[other]
    for name, a, other in re.findall(r"int (\w+) = argb\(([\d.]+)f, ([A-Z_]+)\)", src):
        out[name] = out[other][:3] + (round(float(a) * 255),)
    # Theme.rule(BORDER, BG_RAISED): halfway between the two, opaque.
    out["RULE"] = mix(out["BORDER"], out["BG_RAISED"], 0.5)[:3] + (255,)
    # Theme.hover(ACCENT): the one wash.
    alpha = float(re.search(r"HOVER_ALPHA = ([\d.]+)f", src).group(1))
    out["HOVER"] = out["ACCENT"][:3] + (round(alpha * 255),)
    return out


def mix(a, b, t):
    """Rounds halves up, like Theme.mix: the test compares the colours exactly."""
    return tuple(int(x + (y - x) * t + 0.5) for x, y in zip(a, b))


def palette(body, shade):
    """Two tones: every drawn character is the body, but the outline "k", which is the dark shade."""
    body = body[:3] + (255,)
    return {"k": shade[:3] + (255,), "d": body, "a": body, "b": body}


def write(out, name, drawing, body_tokens, shade, t):
    """Every tone of one sigil: the base names something, gold is earned, muted is off; alerts also in the states."""
    from PIL import Image

    if name in CLASSES:
        variants = {name: t["CLASS_" + name.upper()]}
    else:
        variants = {name: t[body_tokens.get("TEXT_SECONDARY", "TEXT_SECONDARY")], name + "_gold": t["GOLD"], name + "_muted": t[body_tokens.get("TEXT_MUTED", "TEXT_MUTED")]}
        if name in ALERTS:
            variants.update({f"{name}_{state}": t[body_tokens.get(token, token)] for state, token in STATES.items()})
    for file, body in variants.items():
        pal = palette(body, shade)
        img = Image.new("RGBA", (16, 16))
        img.putdata([pal.get(ch, (0, 0, 0, 0)) for row in rows(drawing) for ch in row])
        img.save(out / (file + ".png"))


def export():
    t = tokens()
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "orbit").mkdir(exist_ok=True)
    cryptlight = {}
    orbit = {"TEXT_PRIMARY": "ORBIT_PRIMARY", "TEXT_SECONDARY": "ORBIT_SECONDARY", "TEXT_MUTED": "ORBIT_MUTED"}
    for name in SIGILS:
        if name in ORBIT_OWN:
            continue
        write(OUT, name, name, cryptlight, t["SHADE"], t)
        write(OUT / "orbit", name, ORBIT_IN_PLACE_OF.get(name, name), orbit, t["ORBIT_SHADE"], t)


if __name__ == "__main__":
    export()
