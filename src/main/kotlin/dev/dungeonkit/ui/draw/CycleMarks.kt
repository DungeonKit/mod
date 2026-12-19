package dev.dungeonkit.ui.draw

/**
 * The sign that a choice box turns over on a click: a small ‹ at its left and › at its right, each 2 px across and 3 high,
 * in whole pixels and centred on the letters of a line whose top is `y`. The value is centred between them in [room].
 */
object CycleMarks {
	/** From the box's edge to a mark (the 1 px edge and a 2 px gap). */
	const val INSET = 3

	/** A mark's width. */
	const val WIDTH = 2

	/** Least space between a mark and the value. */
	const val GAP = 2

	/** Width a value may take in a box [boxWidth] wide without touching a mark. */
	@JvmStatic
	fun room(boxWidth: Int): Int = boxWidth - 2 * (INSET + WIDTH + GAP)

	/** Both marks in the box from [left] to [right] (exclusive). */
	@JvmStatic
	fun draw(s: DrawGeometry.FillSink, left: Int, right: Int, y: Int, argb: Int) {
		val l = left + INSET
		val r = right - INSET - WIDTH
		// ‹: the tip one column in front of a 3 px bar; › the same, mirrored.
		s.fill(l, y + 3, l + 1, y + 4, argb)
		s.fill(l + 1, y + 2, l + 2, y + 5, argb)
		s.fill(r, y + 2, r + 1, y + 5, argb)
		s.fill(r + 1, y + 3, r + 2, y + 4, argb)
	}
}
