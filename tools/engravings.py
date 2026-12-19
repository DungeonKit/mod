#!/usr/bin/env python3
"""The engraved motifs (docs/DESIGN.md "Themed screens", "One family"): small pixel pictures cut into a screen's
surface in two depths of its own colour, one per screen and theme, each quoting that theme's title screen.

Each motif is drawn here at 1x, by hand ('#' the deep cut, '+' the shallow one, '.' the untouched surface) or worked out from a
shape (the moon), and printed as Kotlin run tables for src/main/kotlin/dev/dungeonkit/core/screens/Engravings.kt. With --preview
it also writes build/engravings/motifs.png: every motif at 8x on its theme's window colour, in the tones the game will use.

Usage: python3 tools/engravings.py > /tmp/engravings.kt [--preview]
(needs Pillow; run from outside the repository so Python does not pick up local modules)
"""
import math
import os
import sys


def moon(d=15, lx=-0.80, ly=-0.40, lz=0.15, craters=((4, 4), (3, 8), (6, 7))):
	"""Orbit's moon as on the title: a disc lit from the upper left, about half of it in day. Day is the shallow cut, night
	the deep one, so the light reads in depth alone; a few craters cut deep into the day side."""
	n = math.sqrt(lx * lx + ly * ly + lz * lz)
	lx, ly, lz = lx / n, ly / n, lz / n
	r = d / 2
	rows = []
	for y in range(d):
		row = ""
		for x in range(d):
			dx, dy = (x + 0.5 - r) / r, (y + 0.5 - r) / r
			if dx * dx + dy * dy > 1.0:
				row += "."
				continue
			dz = math.sqrt(max(0.0, 1 - dx * dx - dy * dy))
			row += "+" if dx * lx + dy * ly + dz * lz > 0 else "#"
		rows.append(row)
	for (cx, cy) in craters:
		if rows[cy][cx] == "+":
			rows[cy] = rows[cy][:cx] + "#" + rows[cy][cx + 1:]
	return rows


def crescent(d=9, cut=(6.3, 3.4), cut_r=3.9):
	"""A crescent cut deep: a disc less a smaller one up and to its right, so it opens towards the upper right."""
	r = d / 2
	return ["".join("#" if (x + .5 - r) ** 2 + (y + .5 - r) ** 2 <= r * r
		and (x + .5 - cut[0]) ** 2 + (y + .5 - cut[1]) ** 2 > cut_r * cut_r else "." for x in range(d)) for y in range(d)]


def overlay(w, h, parts):
	"""A [w]x[h] motif of [parts] (rows, x, y), later ones over earlier ones where they mark a pixel."""
	grid = [["."] * w for _ in range(h)]
	for rows, ox, oy in parts:
		for y, row in enumerate(rows):
			for x, c in enumerate(row):
				if c != ".":
					grid[oy + y][ox + x] = c
	return ["".join(r) for r in grid]


# name -> rows. Every motif is at most 16 px tall: it sits in a window's header, over the title's rule.
MOTIFS = {
	# Orbit, pause menu: the title's moon, half lit.
	"ORBIT_MOON": moon(),
	# Cryptlight, pause menu: a crescent moon over a crypt's double door (its arch cut deep round a shallow face, the seam deep).
	"CRYPT_MOON": overlay(20, 16, [(crescent(), 11, 0), ([
		"....###....",
		"..##+++##..",
		".#+++#+++#.",
		".#+++#+++#.",
		"#++++#++++#",
		"#++++#++++#",
		"#++++#++++#",
		"#++++#++++#",
		"###########",
	], 0, 7)]),
	# Vigil, pause menu: its watcher's eye, open (the outline and the iris deep, the pupil left uncut).
	"VIGIL_EYE": [
		".....#######.....",
		"...##.......##...",
		".##....###....##.",
		"#.....##.##.....#",
		".##....###....##.",
		"...##.......##...",
		".....#######.....",
	],
}


# The backdrop motifs: the screens the title leads to have no window, so their motif is cut into the backdrop
# itself, in a corner where no list, field or button runs. Larger than a header's (at most 24 px tall: a screen's footer is
# 33 px at least), still flat and in two depths.

def blank(w, h):
	return [["."] * w for _ in range(h)]


def put(g, x, y, c):
	if 0 <= y < len(g) and 0 <= x < len(g[0]):
		g[y][x] = c


def line(g, x0, y0, x1, y1, c):
	"""A 1 px Bresenham line."""
	dx, dy = abs(x1 - x0), -abs(y1 - y0)
	sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
	e = dx + dy
	while True:
		put(g, x0, y0, c)
		if x0 == x1 and y0 == y1:
			break
		e2 = 2 * e
		if e2 >= dy:
			e += dy
			x0 += sx
		if e2 <= dx:
			e += dx
			y0 += sy


def ellipse(g, cx, cy, a, b, c, t0=0.0, t1=2 * math.pi, steps=2000):
	for i in range(steps + 1):
		t = t0 + (t1 - t0) * i / steps
		put(g, int(math.floor(cx + a * math.cos(t))), int(math.floor(cy + b * math.sin(t))), c)


def thin(g, c):
	"""Drops the corner pixel of every L in a curve of [c], so the curve is 1 px wide everywhere (pixel-art clean-up)."""
	h, w = len(g), len(g[0])
	for y in range(h):
		for x in range(w):
			if g[y][x] != c:
				continue
			for dx in (-1, 1):
				if not (0 <= x + dx < w and g[y][x + dx] == c):
					continue
				if any(0 <= y + dy < h and g[y + dy][x] == c for dy in (-1, 1)):
					g[y][x] = "."
					break


def rows(g):
	return ["".join(r) for r in g]


def crop(rs):
	ys = [y for y, r in enumerate(rs) if r.strip(".")]
	xs = [x for x in range(len(rs[0])) if any(r[x] != "." for r in rs)]
	return [r[min(xs):max(xs) + 1] for r in rs[min(ys):max(ys) + 1]]


def planet_arc(w=46, h=22, cx=50.0, cy=48.0, r=44.0, tilt=-0.45, bands=(-0.86, -0.74)):
	"""Orbit, worlds: the title's planet rising from the screen's corner. Its limb cut deep 1 px, its face shallow, two of its
	slanted bands cut deep."""
	st, ct = math.sin(tilt), math.cos(tilt)
	inside = lambda x, y: math.hypot(x + .5 - cx, y + .5 - cy) <= r
	g = blank(w, h)
	for y in range(h):
		for x in range(w):
			if inside(x, y):
				g[y][x] = "+" if inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) else "#"
	lat = lambda x, y: -((x + .5 - cx) / r) * st + ((y + .5 - cy) / r) * ct
	for b in bands:
		for x in range(w):
			near = [(abs(lat(x, y) - b), y) for y in range(h) if g[y][x] == "+" and abs(lat(x, y) - b) < 0.02]
			if near:
				g[min(near)[1]][x] = "#"
	return crop(rows(g))


def horizon_eye(w=44):
	"""Vigil, worlds: a horizon with the watcher's iris rising over it (its ring deep, a shallow face, the pupil uncut)."""
	g = blank(w, 10)
	cx, cy, r = 27.0, 9.0, 7.6
	for y in range(9):
		for x in range(w):
			d = math.hypot(x + .5 - cx, y + .5 - cy)
			if d <= r:
				g[y][x] = "#" if d > r - 1.4 else ("." if d < 3.0 else "+")
	for x in range(w):
		g[9][x] = "#"
	return crop(rows(g))


def constellation():
	"""Orbit, servers: five stars linked, as the title's constellations (a deep core, shallow rays, shallow links)."""
	g = blank(40, 16)
	pts = [(1, 12), (11, 8), (20, 11), (30, 2), (37, 6)]
	for a, b in zip(pts, pts[1:]):
		line(g, *a, *b, "+")
	for x, y in pts:
		g[y][x] = "#"
		for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
			put(g, x + dx, y + dy, "+")
	return crop(rows(g))


RUNES = [
	["..#..", ".#.#.", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
	["#.#.#", ".###.", "..#..", "..#..", "..#..", "..#..", "..#.."],
	["#....", "##...", "#.#..", "#..#.", "#.#..", "##...", "#...."],
]


def linked_runes():
	"""Cryptlight, servers: three runes, each cut deep into a shallow stone, linked by a carved line (no Latin letters)."""
	g = blank(38, 13)
	at = [(1, 2), (16, 5), (31, 1)]
	for (x, y), (x2, y2) in zip(at, at[1:]):
		line(g, x + 6, y + 3, x2 - 2, y2 + 3, "+")
	for (x, y), rune in zip(at, RUNES):
		for yy in range(-1, 8):
			for xx in range(-1, 6):
				put(g, x + xx, y + yy, "+")
		for yy, row in enumerate(rune):
			for xx, c in enumerate(row):
				if c == "#":
					put(g, x + xx, y + yy, "#")
	return crop(rows(g))


FIRE = ["..#..", ".#+#.", ".#+#.", "#+++#", "#+#+#", ".###."]


def watch_fires():
	"""Vigil, servers: three watch-fires on their posts along one line."""
	g = blank(42, 12)
	for x, y in ((2, 4), (18, 2), (34, 5)):
		for yy, row in enumerate(FIRE):
			for xx, c in enumerate(row):
				if c != ".":
					put(g, x + xx, y + yy, c)
		for yy in range(y + 6, 11):
			put(g, x + 2, yy, "+")
	for x in range(42):
		g[11][x] = "#"
	return crop(rows(g))


def orbit_ellipse(w=44, h=14):
	"""Orbit, options: a thin orbit (shallow, 1 px) with its moon on it, cut deep."""
	g = blank(w, h)
	cx, cy, a, b = w / 2, h / 2, w / 2 - 0.6, h / 2 - 2.0
	ellipse(g, cx, cy, a, b, "+")
	thin(g, "+")
	mx, my = cx + a * math.cos(0.9), cy + b * math.sin(0.9)
	for y in range(h):
		for x in range(w):
			if math.hypot(x + .5 - mx, y + .5 - my) <= 2.3:
				g[y][x] = "#"
	return crop(rows(g))


def stone_ring():
	"""Cryptlight, options: a ring of carved stones seen from above, each a shallow top with its shadow side cut deep."""
	g = blank(30, 18)
	ellipse(g, 15, 9, 11.5, 6.5, "+")
	thin(g, "+")
	for i in range(8):
		t = 2 * math.pi * i / 8 + math.pi / 8
		x = int(round(15 + 11.5 * math.cos(t))) - 1
		y = int(round(9 + 6.5 * math.sin(t))) - 1
		for yy in (y, y + 1):
			for xx in (x, x + 1, x + 2):
				put(g, xx, yy, "+")
		for xx, yy in ((x + 2, y), (x, y + 1), (x + 1, y + 1), (x + 2, y + 1)):
			put(g, xx, yy, "#")
	return crop(rows(g))


def sundial(r=17):
	"""Vigil, options: a sundial's arc (shallow) with its hours (deep) and the gnomon's shadow on one of them."""
	w = 2 * r + 1
	g = blank(w, r + 2)
	cx, base = r, r
	for i in range(2001):
		t = math.pi * i / 2000
		x, y = int(round(r * math.cos(t))), int(round(r * math.sin(t)))
		put(g, cx + x, base - y, "+")
		put(g, cx - x, base - y, "+")
	thin(g, "+")
	for k in (1, 2, 3, 4, 5):
		t = math.pi * k / 6
		for rr in ((r - 2, r - 3, r - 4) if k == 3 else (r - 2, r - 3)):
			put(g, cx + int(round(rr * math.cos(t))), base - int(round(rr * math.sin(t))), "#")
	t = math.pi * 2 / 6
	line(g, cx, base, cx + int(round((r - 6) * math.cos(t))), base - int(round((r - 6) * math.sin(t))), "#")
	for x in range(w):
		g[base + 1][x] = "#"
	return crop(rows(g))


TOMB_SLABS = [
	"..........#####...........................",
	".........#+++++#..........................",
	"........#+++#+++#.........................",
	"........#++###++#.......#####.............",
	"........#+++#+++#......#+++++#............",
	"........#+++#+++#......#+++++#............",
	"........#+++++++#......#++#++#.....###....",
	"..###...#+++++++#......#+###+#....#+++#...",
	".#+++#..#+++++++#......#++#++#....#+++#...",
	".#+++#..#+++++++#......#+++++#....#+#+#...",
	".#+#+#..#+++++++#......#+++++#....#+++#...",
	".#+++#..#+++++++#......#+++++#....#+++#...",
	"##########################################",
]

# name -> rows: worlds, servers, options in each theme (docs/DESIGN.md "One family").
BACKDROP_MOTIFS = {
	"ORBIT_PLANET_ARC": planet_arc(),
	"CRYPT_SLABS": TOMB_SLABS,
	"VIGIL_HORIZON": horizon_eye(),
	"ORBIT_STARS": constellation(),
	"CRYPT_RUNES": linked_runes(),
	"VIGIL_FIRES": watch_fires(),
	"ORBIT_ELLIPSE": orbit_ellipse(),
	"CRYPT_STONES": stone_ring(),
	"VIGIL_SUNDIAL": sundial(),
}


# The field (a texture of many marks across a backdrop): each theme's small marks (5 to 12 px), many of them, scattered with
# a few of the motifs above as the larger ones (core/screens/EngraveField.kt places them). Simple, bold strokes: at 1x on a
# backdrop a mark has a handful of pixels to read by.

def disc(d, ring=True):
	"""A disc [d] across, shallow, its rim cut deep when [ring]."""
	r = d / 2
	g = blank(d, d)
	for y in range(d):
		for x in range(d):
			q = math.hypot(x + .5 - r, y + .5 - r)
			if q <= r:
				g[y][x] = "#" if ring and q > r - 1.2 else "+"
	return rows(g)


def ringed_planet():
	"""A small planet seen edge-on to its ring: the disc shallow, the ring a deep line across it."""
	return [
		"....+++....",
		"..+++++++..",
		"###########",
		"..+++++++..",
		"....+++....",
	]


def small_orbit():
	"""An orbit ellipse, shallow, with its moon cut deep."""
	g = blank(16, 7)
	ellipse(g, 8, 3.5, 7.4, 2.6, "+")
	thin(g, "+")
	for y in range(7):
		for x in range(16):
			if math.hypot(x + .5 - 12.6, y + .5 - 5.3) <= 1.3:
				g[y][x] = "#"
	return crop(rows(g))


def figure(pts, w, h):
	"""A constellation fragment: stars deep with a shallow plus, linked by shallow lines."""
	g = blank(w, h)
	for a, b in zip(pts, pts[1:]):
		line(g, *a, *b, "+")
	for x, y in pts:
		g[y][x] = "#"
		for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
			if 0 <= x + dx < w and 0 <= y + dy < h and g[y + dy][x + dx] == ".":
				g[y + dy][x + dx] = "+"
	return crop(rows(g))


ORBIT_FIELD = {
	"ORBIT_F_STAR": [
		"..+..",
		"..+..",
		"++#++",
		"..+..",
		"..+..",
	],
	"ORBIT_F_SPARK": [
		".+.",
		"+#+",
		".+.",
	],
	"ORBIT_F_PLANET": disc(7),
	"ORBIT_F_MOONLET": crop(moon(d=9, craters=((3, 3),))),
	"ORBIT_F_CRESCENT": crescent(d=8, cut=(5.6, 3.0), cut_r=3.4),
	"ORBIT_F_RINGED": ringed_planet(),
	"ORBIT_F_ORBIT": small_orbit(),
	"ORBIT_F_FIGURE_A": figure([(0, 7), (5, 3), (10, 4), (12, 0)], 13, 8),
	"ORBIT_F_FIGURE_B": figure([(0, 0), (4, 5), (9, 6), (7, 10)], 10, 11),
	"ORBIT_F_TICKS": [
		"#...+...#...+...#",
		"#+++++++#+++++++#",
	],
	"ORBIT_F_GRID": [
		"+...+...+...+",
		".............",
		".....+...+...",
		"+.......#....",
		".......###...",
		"+...+...#...+",
		".............",
		"+.........+..",
	],
}

CRYPT_FIELD = {
	"CRYPT_F_RUNE_A": RUNES[0],
	"CRYPT_F_RUNE_B": RUNES[1],
	"CRYPT_F_RUNE_C": RUNES[2],
	"CRYPT_F_RUNE_D": [
		"#...#",
		"##.##",
		"#.#.#",
		"#.#.#",
		"##.##",
		"#...#",
	],
	"CRYPT_F_RUNE_E": [
		"..#..",
		".#.#.",
		"#.#.#",
		"..#..",
		"..#..",
		"..#..",
		"..#..",
	],
	"CRYPT_F_SKULL": [
		".#####.",
		"#+++++#",
		"#+#+#+#",
		"#+++++#",
		".#+#+#.",
		"..###..",
	],
	"CRYPT_F_FLAME": [
		"..#..",
		"..#..",
		".#+#.",
		".#+#.",
		"#+++#",
		"#+#+#",
		".###.",
	],
	"CRYPT_F_CRACK": [
		"#...........",
		".#..........",
		".#..........",
		"..##........",
		"....#....#..",
		".....#..#...",
		"......##....",
		"........#...",
		".........##.",
		"...........#",
	],
	"CRYPT_F_CRACK_B": [
		"....#..",
		"...#...",
		"...#...",
		"..#.#..",
		".#...#.",
		".#....#",
		"#......",
	],
	"CRYPT_F_CRESCENT": crescent(d=8, cut=(5.6, 3.0), cut_r=3.4),
	"CRYPT_F_SLAB": [
		"..###..",
		".#+++#.",
		"#+++++#",
		"#++#++#",
		"#+###+#",
		"#++#++#",
		"#+++++#",
		"#+++++#",
		"#######",
	],
	"CRYPT_F_CHISEL": [
		"#...#...#.",
		".#...#...#",
	],
}


def tiny_dial():
	"""A small sundial: its arc shallow, the base and the shadow deep."""
	return [
		"...+++...",
		".++...++.",
		"+...#...+",
		"+..#....+",
		"+.#.....+",
		"#########",
	]


VIGIL_FIELD = {
	"VIGIL_F_EYE": [
		"..#####..",
		".#.....#.",
		"#...#...#",
		".#.....#.",
		"..#####..",
	],
	"VIGIL_F_EYE_SMALL": [
		".###.",
		"#.#.#",
		".###.",
	],
	"VIGIL_F_FIRE": FIRE + ["..+..", "..+..", "..+.."],
	"VIGIL_F_EMBER": [
		".#.",
		"#+#",
		".#.",
	],
	"VIGIL_F_DIAL": tiny_dial(),
	"VIGIL_F_KEYSTONE": [
		"#######",
		"#+++++#",
		".#+#+#.",
		".#+#+#.",
		".#####.",
	],
	"VIGIL_F_TOWER": [
		"#.#.#",
		"#####",
		".#+#.",
		".#+#.",
		".#+#.",
		"#####",
	],
}

FIELD_MOTIFS = {**ORBIT_FIELD, **CRYPT_FIELD, **VIGIL_FIELD}


def runs(rows, mark):
	"""Runs of [mark] in [rows]: x, y, length each, row by row."""
	out = []
	for y, row in enumerate(rows):
		x = 0
		while x < len(row):
			if row[x] == mark:
				s = x
				while x < len(row) and row[x] == mark:
					x += 1
				out += [s, y, x - s]
			else:
				x += 1
	return out


def kotlin():
	lines = []
	for name, rows in {**MOTIFS, **BACKDROP_MOTIFS, **FIELD_MOTIFS}.items():
		w = max(len(r) for r in rows)
		h = len(rows)
		deep = ", ".join(str(v) for v in runs(rows, "#"))
		shallow = ", ".join(str(v) for v in runs(rows, "+"))
		lines.append(f"\t@JvmField val {name} = Engraving({w}, {h}, Glyph(intArrayOf({deep})), Glyph(intArrayOf({shallow})))")
	return "\n".join(lines)


def preview(path, tones, motifs=None):
	from PIL import Image, ImageDraw
	scale, pad = 8, 16
	items = list((motifs or MOTIFS).items())
	w = sum(max(len(r) for r in rows) * scale + 2 * pad for _, rows in items)
	h = max(len(rows) for _, rows in items) * scale + 2 * pad
	img = Image.new("RGB", (w, h), (0, 0, 0))
	d = ImageDraw.Draw(img)
	x0 = 0
	for name, rows in items:
		surface, shallow, deep = tones[name]
		mw = max(len(r) for r in rows) * scale + 2 * pad
		d.rectangle([x0, 0, x0 + mw - 1, h - 1], fill=surface)
		for y, row in enumerate(rows):
			for x, c in enumerate(row):
				if c in "#+":
					px, py = x0 + pad + x * scale, pad + y * scale
					d.rectangle([px, py, px + scale - 1, py + scale - 1], fill=deep if c == "#" else shallow)
		x0 += mw
	os.makedirs(os.path.dirname(path), exist_ok=True)
	img.save(path)


if __name__ == "__main__":
	print(kotlin())
	if "--preview" in sys.argv:
		# surface, shallow, deep: the window colour and the two cuts as ScreenLook mixes them (see engraveShallow/engraveDeep)
		def mix(a, b, t):
			return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))
		orbit, crypt, vigil = (0x1A, 0x20, 0x33), (0x1C, 0x1E, 0x22), (0x0B, 0x0C, 0x0E)
		shade = (0x05, 0x06, 0x09)
		tones = {
			"ORBIT_MOON": (orbit, mix(orbit, shade, 0.30), mix(orbit, shade, 0.60)),
			"CRYPT_MOON": (crypt, mix(crypt, shade, 0.30), mix(crypt, shade, 0.60)),
			"VIGIL_EYE": (vigil, mix(vigil, (255, 255, 255), 0.04), mix(vigil, (255, 255, 255), 0.11)),
		}
		root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
		preview(os.path.join(root, "build", "engravings", "motifs.png"), tones)
		# the featured backdrop motifs on their backdrops (ScreenLook.backdropShallow/Deep): Cryptlight's bricks under the dark
		# (flat here) cut in the shade at 60 and 100 %, Orbit's ink engraved in its text colour at 13 and 30 %, Vigil's black in
		# white at 7 and 18 %
		bricks, ink, black = (0x14, 0x16, 0x18), (0x0A, 0x0E, 0x18), (0x08, 0x09, 0x0B)
		text = (0xC9, 0xD3, 0xEA)
		back = {}
		for name in BACKDROP_MOTIFS:
			if name.startswith("ORBIT"):
				back[name] = (ink, mix(ink, text, 0.13), mix(ink, text, 0.30))
			elif name.startswith("CRYPT"):
				back[name] = (bricks, mix(bricks, shade, 0.60), mix(bricks, shade, 1.0))
			else:
				back[name] = (black, mix(black, (255, 255, 255), 0.07), mix(black, (255, 255, 255), 0.18))
		preview(os.path.join(root, "build", "engravings", "backdrop-motifs.png"), back, BACKDROP_MOTIFS)
		# the field's marks on their backdrops, in the field's tones (ScreenLook.fieldShallow/Deep): Orbit's text colour at 8 and
		# 18 % on its ink, Cryptlight's shade at 45 and 85 % on its bricks, Vigil's white at 5 and 12 %
		field = {}
		for name in ORBIT_FIELD:
			field[name] = (ink, mix(ink, text, 0.08), mix(ink, text, 0.18))
		for name in CRYPT_FIELD:
			field[name] = (bricks, mix(bricks, shade, 0.45), mix(bricks, shade, 0.85))
		for name in VIGIL_FIELD:
			field[name] = (black, mix(black, (255, 255, 255), 0.05), mix(black, (255, 255, 255), 0.12))
		preview(os.path.join(root, "docs", "screens", "field-marks.png"), field, FIELD_MOTIFS)
