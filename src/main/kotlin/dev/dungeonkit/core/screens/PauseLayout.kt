package dev.dungeonkit.core.screens

import dev.dungeonkit.core.hud.Rect

/**
 * Where the themed pause menu's window and the DungeonKit row go (docs/DESIGN.md "Themed screens", "Pause menu"), from where
 * the game put its widgets. The window is the bounds of the widgets in the middle column plus [PAD], with a header on top for
 * the title and its rule; the row is two [ROW_W] buttons [ROW_GAP] under the lowest widget, inside the window, or left out
 * when it would not fit on the screen. Nothing of the game's moves.
 *
 * @param box    the window
 * @param row    whether the DungeonKit row is in it
 * @param rowY   the row's top
 * @param rowX   the left button's x; the right one is at [rowX2]
 * @param rowX2  the right button's x
 */
data class PauseLayout(val box: Rect, val row: Boolean, val rowY: Int, val rowX: Int, val rowX2: Int) {
	companion object {
		/** Half of the game's full-width pause button (`BUTTON_WIDTH_FULL` 204). */
		const val COLUMN_HALF = 102

		/** How far a widget may lie outside the column and still count: the grid is centred with integer division. */
		private const val SLACK = 2

		/** Round the buttons, left, right and under them. */
		const val PAD = 8

		/** From the window's top to its first button: title at [TITLE_Y], the rule at [RULE_Y], then [PAD]. */
		const val TITLE_Y = 8
		const val RULE_Y = 21
		const val HEADER = RULE_Y + 1 + PAD

		/** The DungeonKit row: two buttons of the game's half width, this far under the lowest widget. */
		const val ROW_GAP = 12
		const val ROW_W = 98
		const val ROW_H = 20

		/** The engraved motif keeps this far from the title, and this far from the header's top. */
		const val MOTIF_GAP = 12
		const val MOTIF_TOP = 2

		/** Whether a motif [w] wide fits at the right of [box]'s header beside a title [titleW] wide. */
		@JvmStatic
		fun motifFits(box: Rect, titleW: Int, w: Int): Boolean = PAD + titleW + MOTIF_GAP + w + PAD <= box.w

		/** The motif's left: its right edge on the buttons' right edge, [PAD] in from the window's. */
		@JvmStatic
		fun motifX(box: Rect, w: Int): Int = box.right() - PAD - w

		/** The motif's top: its middle level with the title's (8 px tall), never nearer the header's top than [MOTIF_TOP]. */
		@JvmStatic
		fun motifY(box: Rect, h: Int): Int = box.y + maxOf(MOTIF_TOP, TITLE_Y + 4 - h / 2)

		/** The window may come this close to the screen's bottom edge. */
		private const val EDGE = 2

		/**
		 * The layout for the game's [widgets] on a [screenW]x[screenH] pause menu, with the DungeonKit row if [wantRow] and it
		 * fits; null when no widget is in the middle column (then nothing of ours is drawn).
		 */
		@JvmStatic
		fun of(widgets: List<Rect>, screenW: Int, screenH: Int, wantRow: Boolean): PauseLayout? {
			val from = screenW / 2 - COLUMN_HALF - SLACK
			val to = screenW / 2 + COLUMN_HALF + SLACK
			val column = widgets.filter { it.w > 0 && it.h > 0 && it.x >= from && it.right() <= to }
			if (column.isEmpty()) return null
			val left = column.minOf { it.x }
			val right = column.maxOf { it.right() }
			val top = column.minOf { it.y }
			val bottom = column.maxOf { it.bottom() }
			val rowY = bottom + ROW_GAP
			// The row needs the column's width for two half buttons; the game's is always 204.
			val row = wantRow && right - left >= 2 * ROW_W && rowY + ROW_H + PAD <= screenH - EDGE
			val end = if (row) rowY + ROW_H else bottom
			val box = Rect(left - PAD, maxOf(0, top - HEADER), right - left + 2 * PAD, end + PAD - maxOf(0, top - HEADER))
			return PauseLayout(box, row, rowY, left, right - ROW_W)
		}
	}
}
