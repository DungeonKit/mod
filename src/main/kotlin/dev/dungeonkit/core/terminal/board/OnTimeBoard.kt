package dev.dungeonkit.core.terminal.board

import dev.dungeonkit.core.terminal.OnTimeLane
import dev.dungeonkit.core.terminal.TerminalColour
import dev.dungeonkit.core.terminal.TerminalSlot
import dev.dungeonkit.core.terminal.TerminalTitle
import dev.dungeonkit.core.terminal.board.Board.Face
import dev.dungeonkit.core.terminal.board.Board.Status
import dev.dungeonkit.core.terminal.board.Board.Tile

/**
 * "Click the button on time!" as a board: the magenta marks, lanes and buttons, read through [OnTimeLane] (see
 * [Face.MARK], [Face.LANE], [Face.BUTTON] for what each tile says). Progress counts lanes: a button done is a lane done.
 */
internal object OnTimeBoard {
	fun of(title: TerminalTitle, matter: List<TerminalSlot>, grid: BoardGrid, pending: Set<Int>): Board {
		val lane = OnTimeLane.of(matter)
		val tiles = matter.map { tile(it, grid.col(it), grid.row(it), lane, it.index() in pending) }
		val buttons = tiles.count { it.face == Face.BUTTON }
		val done = tiles.count { it.face == Face.BUTTON && it.status == Status.DONE }
		return Board(title, grid.cols, grid.rows, java.util.List.copyOf(tiles), done, buttons)
	}

	/** One slot's tile; `col` and `row` are on the board's grid. */
	fun tile(s: TerminalSlot, col: Int, row: Int, lane: OnTimeLane, pending: Boolean): Tile {
		val colour = TerminalColour.ofItem(s.itemId(), s.name())
		if (s.path() == OnTimeLane.MAGENTA_PANE) return Tile(s, col, row, Face.MARK, Status.IDLE, 0, "", colour, 0, pending)
		val r = s.index() / 9
		val settled = when {
			lane.row() < 0 -> Status.IDLE
			r < lane.row() -> Status.DONE
			r > lane.row() -> if (s.pane()) Status.IDLE else Status.TODO
			else -> null
		}
		val face = if (s.pane()) Face.LANE else Face.BUTTON
		if (settled != null) return Tile(s, col, row, face, settled, 0, "", colour, 0, pending)
		// The live lane: its button, the runner (the lime pane) and the panes it runs over.
		val runner = !s.pane() || s.index() % 9 == lane.runner()
		val st = if (!runner) Status.TODO else if (lane.now()) Status.NEXT else Status.AHEAD
		val target = if (!runner && s.index() % 9 == lane.target()) 1 else 0
		return Tile(s, col, row, face, st, target, "", colour, if (st == Status.AHEAD) 1 else 0, pending)
	}
}
