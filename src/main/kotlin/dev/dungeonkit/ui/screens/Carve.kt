package dev.dungeonkit.ui.screens

import dev.dungeonkit.ui.draw.DrawGeometry

/**
 * The crafted details that give each theme's screens their own character (docs/DESIGN.md "Themed screens"):
 * Cryptlight's carved corner notches, Orbit's station ports and press inset, Vigil's accent edge. Whole pixels and flat
 * colours only (no glow, no gradient); everything draws into a [DrawGeometry.FillSink] and allocates nothing.
 */
object Carve {
	/** A button's notch: 2 px cut out of each corner. */
	const val BUTTON_NOTCH = 2

	/** A window's notch (pause menu, containers): 3 px. */
	const val WINDOW_NOTCH = 3

	/** Orbit's port: 1 px wide, this far in from the end, [PORT_HALF] above and below the middle. */
	const val PORT_IN = 2
	const val PORT_HALF = 3
	const val PORT_MIN_W = 40

	/** Vigil's accent edge on the hovered button. */
	const val EDGE = 2

	/**
	 * A slab with a square [n]x[n] notch carved out of each corner: the [border] steps round the notch, so each corner reads
	 * as cut stone. Nothing is drawn in the notch itself (what is behind shows). Smaller than (2n + 3) a side: a plain slab.
	 */
	@JvmStatic
	fun notchedSlab(s: DrawGeometry.FillSink, x: Int, y: Int, w: Int, h: Int, fill: Int, border: Int, n: Int) {
		if (w < 2 * n + 3 || h < 2 * n + 3) {
			DrawGeometry.slab(s, x, y, w, h, fill, border)
			return
		}
		val r = x + w
		val b = y + h
		if (seen(fill)) {
			s.fill(x + n + 1, y + 1, r - n - 1, y + n + 1, fill)
			s.fill(x + 1, y + n + 1, r - 1, b - n - 1, fill)
			s.fill(x + n + 1, b - n - 1, r - n - 1, b - 1, fill)
		}
		if (!seen(border)) return
		s.fill(x + n, y, r - n, y + 1, border)
		s.fill(x + n, b - 1, r - n, b, border)
		s.fill(x, y + n, x + 1, b - n, border)
		s.fill(r - 1, y + n, r, b - n, border)
		notches(s, x, y, w, h, n, border)
	}

	/** Only the inner steps of the four notches of a [notchedSlab] (what the soul fire lights on a hovered button). */
	@JvmStatic
	fun notches(s: DrawGeometry.FillSink, x: Int, y: Int, w: Int, h: Int, n: Int, argb: Int) {
		if (w < 2 * n + 3 || h < 2 * n + 3 || !seen(argb)) return
		val r = x + w
		val b = y + h
		// Each notch: a column from the edge down to the step's corner, and a row from the side up to it (the corner pixel once).
		s.fill(x + n, y + 1, x + n + 1, y + n + 1, argb)
		s.fill(x + 1, y + n, x + n, y + n + 1, argb)
		s.fill(r - n - 1, y + 1, r - n, y + n + 1, argb)
		s.fill(r - n, y + n, r - 1, y + n + 1, argb)
		s.fill(x + n, b - n - 1, x + n + 1, b - 1, argb)
		s.fill(x + 1, b - n - 1, x + n, b - n, argb)
		s.fill(r - n - 1, b - n - 1, r - n, b - 1, argb)
		s.fill(r - n, b - n - 1, r - 1, b - n, argb)
	}

	/**
	 * Orbit's "station" ports: at each end of a button a 1 px upright line [PORT_IN] px in, [PORT_HALF] px either side of the
	 * middle, like a docking hatch. Narrower than [PORT_MIN_W] (the 20 px icon buttons): none, the icon is enough.
	 */
	@JvmStatic
	fun ports(s: DrawGeometry.FillSink, x: Int, y: Int, w: Int, h: Int, argb: Int) {
		if (w < PORT_MIN_W || h < 2 * PORT_HALF + 4 || !seen(argb)) return
		val mid = y + h / 2
		s.fill(x + PORT_IN, mid - PORT_HALF, x + PORT_IN + 1, mid + PORT_HALF, argb)
		s.fill(x + w - PORT_IN - 1, mid - PORT_HALF, x + w - PORT_IN, mid + PORT_HALF, argb)
	}

	/** A pressed button's inset: a 1 px shadow along the top and left just inside its border, so the face sits 1 px deeper. */
	@JvmStatic
	fun pressInset(s: DrawGeometry.FillSink, x: Int, y: Int, w: Int, h: Int, argb: Int) {
		if (w < 4 || h < 4 || !seen(argb)) return
		s.fill(x + 1, y + 1, x + w - 1, y + 2, argb)
		s.fill(x + 1, y + 2, x + 2, y + h - 1, argb)
	}

	/** Vigil's accent edge: an [EDGE] px bar the button's whole height along its left side. */
	@JvmStatic
	fun edge(s: DrawGeometry.FillSink, x: Int, y: Int, h: Int, argb: Int) {
		if (h <= 0 || !seen(argb)) return
		s.fill(x, y, x + EDGE, y + h, argb)
	}

	/** The soul fire's brightness at [now] ms, 0.45..1: two slow waves and a step that changes every 90 ms, never smooth. 0: still. */
	@JvmStatic
	fun flicker(now: Long): Float {
		if (now == 0L) return STILL
		val step = (now / FLICKER_STEP).toInt()
		val jitter = ((step * 1103515245 + 12345) ushr 16 and 0xFF) / 255f
		val wave = (Math.sin(now / 410.0) * 0.5 + Math.sin(now / 157.0) * 0.5).toFloat()
		return (0.72f + wave * 0.18f + (jitter - 0.5f) * 0.18f).coerceIn(0.45f, 1f)
	}

	/** The soul fire held still (Reduce motion or the animated backdrop off). */
	const val STILL = 0.8f
	private const val FLICKER_STEP = 90L

	private fun seen(argb: Int) = argb ushr 24 != 0
}
