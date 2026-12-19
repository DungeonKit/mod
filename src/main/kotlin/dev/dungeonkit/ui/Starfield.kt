package dev.dungeonkit.ui

/**
 * Orbit's sky (docs/DESIGN.md "Orbit, the space theme"): two pictures of stars blitted over a screen's backdrop, never behind HUD
 * panels. Their sizes are primes, so together they repeat only after thousands of pixels and the eye finds no grid; inside each,
 * stars lie where a seeded walk with a smooth density put them (clusters and empty patches), never touching. Most are single
 * pixels at a few strengths; the near layer adds a few 2x2 stars and four sparkles (a bright pixel with a dimmer plus). One colour
 * ([COLOUR]), the strength in the pictures' alpha. The near layer also links a few bright stars by faint 1 px lines, two
 * small constellations that drift with it ([LINE_ALPHA]). Drawn by `tools/strips.py`; `StarfieldTest` checks them.
 *
 * Tiles are anchored at the screen's top left, so a resize only shows more or less of the same sky. On the title screen the
 * layers drift right at their own slow pace (the far one slower: depth, no other motion); elsewhere they stand still.
 */
object Starfield {
	/** Cold white, a touch of the starlight accent in it. */
	const val COLOUR = 0xFFC9D3EA.toInt()

	/** A constellation line's alpha in the near picture (a far star's strength, 20 %); no star there has it. */
	const val LINE_ALPHA = 51

	/** One picture of stars: its [texture], its size, and the ms it takes to drift one pixel on the title screen. */
	class Layer(@JvmField val texture: String, @JvmField val w: Int, @JvmField val h: Int, @JvmField val driftMs: Long)

	/** Faint single pixels. */
	@JvmField
	val FAR = Layer("textures/gui/stars_far.png", 509, 317, 6_000L)

	/** Brighter ones, a few 2x2 and the sparkles. */
	@JvmField
	val NEAR = Layer("textures/gui/stars_near.png", 769, 541, 3_000L)

	/** Back to front. An array, so a frame walks it without an iterator. */
	@JvmField
	val LAYERS = arrayOf(FAR, NEAR)

	/** Where a (possibly cut) piece of a layer goes: its spot on the backdrop, and from where in the picture, how much. */
	fun interface TileSink {
		fun tile(x: Int, y: Int, u: Int, v: Int, w: Int, h: Int)
	}

	/**
	 * Every piece of [layer] over a [w]x[h] backdrop, the whole sky moved [shift] px to the right (wrapping), cut at all four
	 * edges so each backdrop pixel is covered exactly once: one blit per piece, not per star.
	 */
	@JvmStatic
	fun tiles(layer: Layer, w: Int, h: Int, shift: Long, sink: TileSink) {
		if (w <= 0 || h <= 0) return
		val sx = Math.floorMod(shift, layer.w.toLong()).toInt()
		var x = if (sx == 0) 0 else sx - layer.w
		while (x < w) {
			val x0 = maxOf(x, 0)
			val x1 = minOf(x + layer.w, w)
			var y = 0
			while (y < h) {
				sink.tile(x0, y, x0 - x, 0, x1 - x0, minOf(layer.h, h - y))
				y += layer.h
			}
			x += layer.w
		}
	}

	/** How far [layer] has drifted at [now] ms (0: standing still). */
	@JvmStatic
	fun shift(layer: Layer, now: Long): Long = now / layer.driftMs
}
