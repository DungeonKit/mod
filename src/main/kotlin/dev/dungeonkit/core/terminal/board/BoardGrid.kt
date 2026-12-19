package dev.dungeonkit.core.terminal.board

import dev.dungeonkit.core.terminal.TerminalSlot

/** The container's 9-wide grid cut to the slots that matter: where a slot lands on the board, and the board's size. */
internal class BoardGrid private constructor(private val minCol: Int, private val minRow: Int, val cols: Int, val rows: Int) {
	fun col(s: TerminalSlot): Int = s.index() % 9 - minCol

	fun row(s: TerminalSlot): Int = s.index() / 9 - minRow

	companion object {
		/** The grid round `matter`, which holds at least one slot. */
		fun of(matter: List<TerminalSlot>): BoardGrid {
			val minCol = matter.minOf { it.index() % 9 }
			val minRow = matter.minOf { it.index() / 9 }
			return BoardGrid(minCol, minRow, matter.maxOf { it.index() % 9 } - minCol + 1, matter.maxOf { it.index() / 9 } - minRow + 1)
		}
	}
}
