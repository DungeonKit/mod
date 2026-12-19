package dev.dungeonkit.ui.screens

import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.DrawGeometry

/**
 * Cryptlight's soul embers on the title backdrop (docs/DESIGN.md "Themed screens"): eight single pixels in the accent that
 * rise slowly from the bottom and fade, each on its own clock, the brightest with a pixel of the deep accent under it. No glow,
 * no trail. With Reduce motion they hold where they are at time 0. Allocates nothing.
 */
object Embers {
	/** Across the width as a share of it, so they spread at every GUI scale; ms for one rise; where in its rise it starts. */
	private val X = floatArrayOf(0.13f, 0.18f, 0.84f, 0.90f, 0.79f, 0.08f, 0.94f, 0.05f)
	private val PERIOD = intArrayOf(17_000, 23_000, 19_000, 29_000, 15_000, 27_000, 21_000, 25_000)
	private val PHASE = floatArrayOf(0.15f, 0.40f, 0.25f, 0.65f, 0.08f, 0.82f, 0.55f, 0.47f)
	/** The strongest alpha of each, out of 1. */
	private val STRENGTH = floatArrayOf(0.59f, 0.35f, 0.47f, 0.27f, 0.63f, 0.24f, 0.35f, 0.43f)

	/** How far up the screen an ember rises before it is gone, as a share of the height. */
	private const val RISE = 0.55f

	/** From this strength on, an ember has a second pixel under it in the deep accent. */
	private const val TAIL_FROM = 0.55f

	const val COUNT = 8

	/**
	 * Every ember over a [w]x[h] backdrop at [timeMs] (hold it for Reduce motion), in [accent] with [accentDeep] under the
	 * brightest.
	 */
	@JvmStatic
	fun draw(w: Int, h: Int, timeMs: Long, accent: Int, accentDeep: Int, sink: DrawGeometry.FillSink) {
		for (i in 0 until COUNT) {
			val life = life(i, timeMs)
			val alpha = alpha(i, life)
			if (alpha <= 0f) continue
			val x = (X[i] * w).toInt()
			val y = h - 1 - (life * RISE * h).toInt()
			sink.fill(x, y, x + 1, y + 1, Theme.argb(alpha, accent and 0xFFFFFF))
			if (STRENGTH[i] >= TAIL_FROM) sink.fill(x, y + 1, x + 1, y + 2, Theme.argb(alpha / 2, accentDeep and 0xFFFFFF))
		}
	}

	/** Where ember [i] is in its rise at [timeMs], 0 (bottom) .. 1 (gone). */
	@JvmStatic
	fun life(i: Int, timeMs: Long): Float {
		val p = PERIOD[i]
		return ((timeMs % p) / p.toFloat() + PHASE[i]) % 1f
	}

	/** Ember [i]'s alpha at [life]: in over the first fifth, out over the last two fifths. */
	@JvmStatic
	fun alpha(i: Int, life: Float): Float {
		val shape = when {
			life < 0.2f -> life / 0.2f
			life > 0.6f -> (1f - life) / 0.4f
			else -> 1f
		}
		return STRENGTH[i] * shape.coerceIn(0f, 1f)
	}
}
