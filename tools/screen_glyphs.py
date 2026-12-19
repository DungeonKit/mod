#!/usr/bin/env python3
"""Prints the 1x shapes of the machine screens (crafting table, furnaces, brewing stand, anvil, villager, smithing table, grindstone) as Kotlin run tables for
src/main/kotlin/dev/dungeonkit/core/screens/Glyphs.kt (docs/DESIGN.md "Themed screens", "Machines").

Reads the game's own textures from the client jar: every pixel of a shape that isn't the texture's background grey becomes part of
the shape, flattened to one colour. Only the shape's geometry is kept (which pixels), as with the inventory's arrow.

Usage: python3 tools/screen_glyphs.py [path/to/minecraft-client.jar]
(run with plain python3 from a scratch directory: `python3 -I` hides PIL on this machine)
"""
import io
import os
import sys
import zipfile

from PIL import Image

JAR = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar")
BG = (198, 198, 198, 255)

# name -> (texture, [regions (x0, y0, x1, y1) inclusive], [excluded rectangles], slot boxes to leave out)
GLYPHS = {
	"CRAFTING_ARROW": ("crafting_table", [(86, 30, 116, 52)], [], []),
	"FURNACE_FLAME": ("furnace", [(55, 35, 71, 51)], [], []),
	"FURNACE_ARROW": ("furnace", [(78, 33, 104, 52)], [], []),
	"BREWING_COIL": ("brewing_stand", [(33, 27, 59, 48)], [], [(16, 16, 33, 33)]),
	"BREWING_BUBBLES": ("brewing_stand", [(62, 13, 76, 44)], [], []),
	"BREWING_ARROW": ("brewing_stand", [(97, 15, 106, 44)], [], []),
	"BREWING_CHANNELS": ("brewing_stand", [(60, 43, 78, 48), (73, 34, 101, 57)], [(97, 15, 106, 44), (62, 13, 76, 44)],
		[(55, 50, 72, 67), (78, 57, 95, 74), (101, 50, 118, 67), (78, 16, 95, 33)]),
	"ANVIL_HAMMER": ("anvil", [(16, 6, 47, 37)], [], []),
	"ANVIL_PLUS": ("anvil", [(53, 46, 67, 62)], [], []),
	"ANVIL_ARROW": ("anvil", [(98, 46, 125, 63)], [], []),
	"VILLAGER_ARROW": ("villager", [(186, 38, 208, 52)], [], []),
	"SMITHING_HAMMER": ("smithing", [(4, 4, 40, 40)], [], []),
	"SMITHING_ARROW": ("smithing", [(64, 46, 94, 66)], [], []),
	"GRINDSTONE_ARROW": ("grindstone", [(94, 32, 118, 50)], [], []),
}

# Sprites drawn over the texture: name -> (sprite path, where the game puts its top left in the container, colours kept (RGB))
SPRITES = {
	# The anvil's error: the cross (two reds) and what is left of the arrow round it (the texture's arrow grey).
	"ANVIL_ERROR_CROSS": ("container/anvil/error", (99, 45), [(150, 35, 0), (186, 55, 15)]),
	"ANVIL_ERROR_ARROW": ("container/anvil/error", (99, 45), [(139, 139, 139)]),
	# The villager's out of stock sign, the same make at its own place.
	"VILLAGER_OUT_CROSS": ("container/villager/out_of_stock", (182, 35), [(150, 35, 0), (186, 55, 15)]),
	"VILLAGER_OUT_ARROW": ("container/villager/out_of_stock", (182, 35), [(139, 139, 139)]),
	# The smithing table's error, at (65, 46).
	"SMITHING_ERROR_CROSS": ("container/smithing/error", (65, 46), [(150, 35, 0), (186, 55, 15)]),
	"SMITHING_ERROR_ARROW": ("container/smithing/error", (65, 46), [(139, 139, 139)]),
	# A trade button's small arrow and its out of stock form, at the sprite's own top left (0, 0).
	"TRADE_ARROW": ("container/villager/trade_arrow", (0, 0), [(198, 198, 198)]),
	"TRADE_OUT_CROSS": ("container/villager/trade_arrow_out_of_stock", (0, 0), [(150, 35, 0), (186, 55, 15)]),
	"TRADE_OUT_ARROW": ("container/villager/trade_arrow_out_of_stock", (0, 0), [(198, 198, 198)]),
	# The grindstone's error, at (92, 31).
	"GRINDSTONE_ERROR_CROSS": ("container/grindstone/error", (92, 31), [(150, 35, 0), (186, 55, 15)]),
	"GRINDSTONE_ERROR_ARROW": ("container/grindstone/error", (92, 31), [(139, 139, 139)]),
}


def inside(x, y, rects):
	return any(x0 <= x <= x1 and y0 <= y <= y1 for x0, y0, x1, y1 in rects)


def runs(im, regions, excluded, boxes):
	pixels = set()
	for x0, y0, x1, y1 in regions:
		for y in range(y0, y1 + 1):
			for x in range(x0, x1 + 1):
				if im.getpixel((x, y)) != BG and not inside(x, y, excluded) and not inside(x, y, boxes):
					pixels.add((x, y))
	return to_runs(pixels)


def to_runs(pixels):
	out = []
	for y in sorted({p[1] for p in pixels}):
		xs = sorted(p[0] for p in pixels if p[1] == y)
		start = prev = xs[0]
		for x in xs[1:] + [None]:
			if x is not None and x == prev + 1:
				prev = x
				continue
			out.append((start, y, prev - start + 1))
			if x is not None:
				start = prev = x
	return out


def main():
	with zipfile.ZipFile(JAR) as jar:
		for name, (tex, regions, excluded, boxes) in GLYPHS.items():
			data = jar.read(f"assets/minecraft/textures/gui/container/{tex}.png")
			im = Image.open(io.BytesIO(data)).convert("RGBA")
			r = runs(im, regions, excluded, boxes)
			flat = ", ".join(f"{x}, {y}, {n}" for x, y, n in r)
			print(f"\t@JvmField val {name} = Glyph(intArrayOf({flat}))")
		for name, (path, (ox, oy), keep) in SPRITES.items():
			im = Image.open(io.BytesIO(jar.read(f"assets/minecraft/textures/gui/sprites/{path}.png"))).convert("RGBA")
			w, h = im.size
			pixels = {(ox + x, oy + y) for y in range(h) for x in range(w) if im.getpixel((x, y))[:3] in keep}
			flat = ", ".join(f"{x}, {y}, {n}" for x, y, n in to_runs(pixels))
			print(f"\t@JvmField val {name} = Glyph(intArrayOf({flat}))")


if __name__ == "__main__":
	main()
