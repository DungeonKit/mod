#!/usr/bin/env python3
"""Draw the repeating pictures the game blits instead of single-pixel fills (docs/DESIGN.md "Orbit"):

- textures/gui/dots.png: a 512x1 strip, a white pixel on, a clear pixel off (a dotted rule, tinted by its colour; UiDraw.dots).
- textures/gui/stars_far.png, stars_near.png: Orbit's sky in two layers (ui.Starfield). Their sizes are primes, so the two
  repeat together only after thousands of pixels and the eye finds no grid. Stars are placed by a seeded random walk over the
  whole layer, thinned by a smooth wrap-around density (clusters and empty patches, like a real sky), never touching, not even
  across the layer's seam. Far: faint single pixels. Near: brighter single pixels, a few 2x2 stars and a very few sparkles
  (a bright pixel with a dimmer plus of 2 px arms). One colour, its strength in the alpha.
  The near layer also links a few of its bright stars by faint 1 px lines (constellations): two small figures, one
  of four stars each, one below the title's buttons at GUI scale 4, one right of them at scale 2, each line a Bresenham run in the line strength (LINE, an alpha no star
  uses), stopping 3 px short of its stars and keeping 2 px off every other one, so lines never touch a star.

StripTexturesTest checks the sizes (Starfield.LAYERS) and the kinds of stars. Run from outside the repository: python3 -P path/to/tools/strips.py
"""
import math
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "dungeonkit",
                   "textures", "gui")
DOTS_W = 512
COLOUR = (0xC9, 0xD3, 0xEA)
FAR = (509, 317)
NEAR = (769, 541)
LINE = 0.20  # a constellation line: a far star's strength (Starfield.LINE_ALPHA = 51)


def alpha(strength):
    return int(strength * 255 + 0.5)


def density(w, h, seed):
    """A smooth density over the layer that wraps at its edges: a few long waves with whole periods, 0..1."""
    rnd = random.Random(seed)
    waves = [(rnd.randint(1, 3) * rnd.choice((-1, 1)), rnd.randint(1, 2), rnd.uniform(0, 2 * math.pi), rnd.uniform(0.5, 1))
             for _ in range(5)]
    total = sum(a for *_, a in waves)

    def at(x, y):
        v = sum(a * math.cos(2 * math.pi * (kx * x / w + ky * y / h) + p) for kx, ky, p, a in waves) / total
        return max(0.0, min(1.0, 0.5 + 0.9 * v))

    return at


def shape(kind, strength):
    """(dx, dy, strength) of a star's pixels."""
    if kind == "dot":
        return [(0, 0, strength)]
    if kind == "big":
        return [(dx, dy, strength) for dx in (0, 1) for dy in (0, 1)]
    arms = [(d * sx, d * sy, s) for sx, sy in ((1, 0), (-1, 0), (0, 1), (0, -1)) for d, s in ((1, 0.40), (2, 0.16))]
    return [(0, 0, strength)] + arms


def layer(w, h, seed, count, kinds, sparkles=0, stars=None):
    rnd = random.Random(seed)
    dens = density(w, h, seed + 1)
    taken = set()  # pixels the stars cover; a new star's 2 px ring must miss them all, wrapped
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    # The sparkles first, by hand-like rules: far apart, never two on a row or column, and inside x 200..w-200 and y 40..h-40,
    # so that on a screen up to ~960 px wide (GUI scale 2 at 1080p) a sparkle's repeat one layer further on stays off it.
    spots = []
    while len(spots) < sparkles:
        x, y = rnd.randrange(200, w - 200), rnd.randrange(40, h - 40)
        if all(abs(x - sx) > 140 or abs(y - sy) > 140 for sx, sy in spots) and all(abs(x - sx) > 24 and abs(y - sy) > 24
                                                                                     for sx, sy in spots):
            spots.append((x, y))
    for x, y in spots:
        for dx, dy, s in shape("sparkle", 0.85):
            taken.add(((x + dx) % w, (y + dy) % h))
            img.putpixel(((x + dx) % w, (y + dy) % h), COLOUR + (alpha(s),))
    placed = 0
    tries = 0
    while placed < count and tries < count * 400:
        tries += 1
        x, y = rnd.randrange(w), rnd.randrange(h)
        d = dens(x, y)
        if rnd.random() > 0.04 + d * d * 1.3:
            continue
        roll = rnd.random()
        kind, strengths = kinds[-1][1], kinds[-1][2]
        for p, k, s in kinds:
            if roll < p:
                kind, strengths = k, s
                break
            roll -= p
        px = [((x + dx) % w, (y + dy) % h, s) for dx, dy, s in shape(kind, rnd.choice(strengths))]
        ring = {((qx + ox) % w, (qy + oy) % h) for qx, qy, _ in px for ox in (-2, -1, 0, 1, 2) for oy in (-2, -1, 0, 1, 2)}
        if ring & taken:
            continue
        for qx, qy, _ in px:
            taken.add((qx, qy))
        for qx, qy, s in px:
            img.putpixel((qx, qy), COLOUR + (alpha(s),))
        if stars is not None:
            stars.append((x, y, kind, max(s for *_, s in px)))
        placed += 1
    return img


def bresenham(x0, y0, x1, y1):
    dx, dy = abs(x1 - x0), -abs(y1 - y0)
    sx, sy = (1 if x1 > x0 else -1), (1 if y1 > y0 else -1)
    err = dx + dy
    out = []
    while True:
        out.append((x0, y0))
        if x0 == x1 and y0 == y1:
            return out
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy


def segment(a, b, taken):
    """The pixels of a line from star a to star b, 3 px short of each (Chebyshev), or None where it would pass within 2 px of a
    star or leave the layer (lines don't wrap)."""
    out = []
    for x, y in bresenham(a[0], a[1], b[0], b[1]):
        if max(abs(x - a[0]), abs(y - a[1])) < 3 + (a[2] == "big") or max(abs(x - b[0]), abs(y - b[1])) < 3 + (b[2] == "big"):
            continue
        if any((x + ox, y + oy) in taken for ox in (-2, -1, 0, 1, 2) for oy in (-2, -1, 0, 1, 2)):
            return None
        out.append((x, y))
    return out


def constellation(img, stars, taken, lines, size, x0, x1, y0, y1, rnd):
    """Links `size` single or 2x2 stars (no sparkles) inside x0..x1 x y0..y1 by a chain of lines, each 20..90 px long, no turn sharper
    than 80 degrees between its two lines; tries seeds until one fits. The line pixels go into `lines` (and stay off `taken`)."""
    bright = [s for s in stars if s[2] in ("dot", "big") and s[3] >= 0.42 and y0 <= s[1] <= y1 and x0 <= s[0] <= x1]
    rnd.shuffle(bright)
    for start in bright:
        chain, pixels = [start], []
        while len(chain) < size:
            last = chain[-1]
            options = sorted((s for s in bright if s not in chain and 20 <= math.dist(s[:2], last[:2]) <= 90
                              and y0 <= s[1] <= y1), key=lambda s: math.dist(s[:2], last[:2]))
            nxt = None
            for o in options:
                if len(chain) >= 2:
                    p = chain[-2]
                    v1 = (p[0] - last[0], p[1] - last[1])
                    v2 = (o[0] - last[0], o[1] - last[1])
                    cos = (v1[0] * v2[0] + v1[1] * v2[1]) / (math.hypot(*v1) * math.hypot(*v2))
                    if cos > math.cos(math.radians(80)):
                        continue
                seg = segment(last, o, taken | lines | set(pixels))
                if seg:
                    nxt = o
                    pixels += seg
                    break
            if nxt is None:
                break
            chain.append(nxt)
        if len(chain) == size:
            for x, y in pixels:
                lines.add((x, y))
                img.putpixel((x, y), COLOUR + (alpha(LINE),))
            return chain
    raise SystemExit("no constellation of %d fits in %d..%d x %d..%d" % (size, x0, x1, y0, y1))


def main():
    dots = Image.new("RGBA", (DOTS_W, 1), (0, 0, 0, 0))
    for x in range(0, DOTS_W, 2):
        dots.putpixel((x, 0), (255, 255, 255, 255))
    dots.save(os.path.join(OUT, "dots.png"))
    old = os.path.join(OUT, "stars.png")
    if os.path.exists(old):
        os.remove(old)
    # (share, kind, strengths): the last is the rest.
    layer(*FAR, 1601, 190, [(1.0, "dot", (0.16, 0.22, 0.28, 0.34))]).save(os.path.join(OUT, "stars_far.png"))
    stars = []
    near = layer(*NEAR, 2903, 210, [(0.06, "big", (0.42, 0.52)), (1.0, "dot", (0.42, 0.52, 0.62, 0.74))], sparkles=4, stars=stars)
    taken = {(x, y) for y in range(NEAR[1]) for x in range(NEAR[0]) if near.getpixel((x, y))[3]}
    lines = set()
    rnd = random.Random(4447)
    # Where a still sky shows them: one below the buttons at GUI scale 4 (480x270), left of them at 2 (960x540), one right of them at
    # scale 2 only; both at x >= 191, so their repeat one layer on (769) stays off a 960 px screen. They drift right from there.
    for size, x0, x1, y0, y1 in ((4, 200, 300, 225, 268), (4, 600, 765, 130, 400)):
        print("constellation", [s[:2] for s in constellation(near, stars, taken, lines, size, x0, x1, y0, y1, rnd)])
    near.save(os.path.join(OUT, "stars_near.png"))


if __name__ == "__main__":
    main()
