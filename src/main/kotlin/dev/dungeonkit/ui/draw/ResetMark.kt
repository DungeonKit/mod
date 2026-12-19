package dev.dungeonkit.ui.draw

/**
 * An option's "back to default" mark drawn in whole pixels: the font's ↺ came out as a speck at the far right of a row. A
 * ring 7 px across with a gap at the top right, where an arrowhead points up: it runs round anticlockwise, like ↺. Centred in a
 * [COLUMN] px column (`ConfigLayout.RESET_WIDTH`) and on the letters of a line whose top is `y`.
 */
object ResetMark {
	/** The column it is centred in (`ConfigLayout.RESET_WIDTH`). */
	const val COLUMN = 12

	/** Its width and height. */
	const val SIZE = 7

	/** Each row's runs of pixels as x pairs (start inclusive, end exclusive), top row first. */
	private val ROWS = arrayOf(
		intArrayOf(2, 4, 6, 7),
		intArrayOf(1, 2, 5, 7),
		intArrayOf(0, 1, 4, 7),
		intArrayOf(0, 1),
		intArrayOf(0, 1, 6, 7),
		intArrayOf(1, 2, 5, 6),
		intArrayOf(2, 5),
	)

	@JvmStatic
	fun draw(s: DrawGeometry.FillSink, x: Int, y: Int, argb: Int) {
		val left = x + (COLUMN - SIZE) / 2
		for (row in ROWS.indices) {
			val runs = ROWS[row]
			for (i in runs.indices step 2) s.fill(left + runs[i], y + row, left + runs[i + 1], y + row + 1, argb)
		}
	}
}
