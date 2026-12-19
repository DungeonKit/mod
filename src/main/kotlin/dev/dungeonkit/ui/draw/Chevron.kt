package dev.dungeonkit.ui.draw

/**
 * A card's open/shut mark drawn in whole pixels: the font's ▾ and ▸ came out as a 3 px speck at GUI scale 2. A solid triangle,
 * 5 px across and 3 deep, centred in a [WIDTH] px column and on the letters of a line whose top is `y`: pointing down when the
 * card is open, right when it is shut.
 */
object Chevron {
	/** The column it is centred in (`ConfigLayout.CHEVRON_WIDTH`). */
	const val WIDTH = 8

	/** Its long side. */
	const val SPAN = 5

	@JvmStatic
	fun draw(s: DrawGeometry.FillSink, x: Int, y: Int, open: Boolean, argb: Int) {
		val left = x + (WIDTH - SPAN) / 2
		for (i in 0 until (SPAN + 1) / 2) {
			if (open) s.fill(left + i, y + 2 + i, left + SPAN - i, y + 3 + i, argb)
			else s.fill(left + 1 + i, y + 1 + i, left + 2 + i, y + 1 + SPAN - i, argb)
		}
	}
}
