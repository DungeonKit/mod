package dev.dungeonkit.core.terminal.board

import dev.dungeonkit.core.terminal.SameColour
import dev.dungeonkit.core.terminal.TerminalColour
import dev.dungeonkit.core.terminal.TerminalKind
import dev.dungeonkit.core.terminal.TerminalSlot
import dev.dungeonkit.core.terminal.TerminalSolver.Mark
import dev.dungeonkit.core.terminal.TerminalTitle
import java.util.Optional

/**
 * One open terminal as our own board (docs/DESIGN.md "Terminal board"): only the slots that matter, as tiles on a grid cut to
 * them, each with what to show and whether it is the one to click. A snapshot of what the server's container says, never a
 * prediction; a tile clicked and not yet answered is [Tile.pending].
 *
 * Slot rules per kind as in NoammAddons (features/impl/floor7/terminals/impl) and
 * [dev.dungeonkit.core.terminal.TerminalSolver]: the black stained glass pane is the filler and never a tile.
 *
 * A record for Java callers (`board.tiles()`, `t.face()`).
 *
 * @property cols width of the grid in tiles, from the leftmost to the rightmost slot that matters
 * @property rows height of the grid in tiles
 * @property tiles in slot order, never changed after
 * @property done how much of the terminal is done (panes turned, items clicked); see [hasProgress]
 * @property total what "done" counts up to
 */
@JvmRecord
data class Board(
	val title: TerminalTitle,
	val cols: Int,
	val rows: Int,
	val tiles: List<Tile>,
	val done: Int,
	val total: Int,
) {
	/** What a tile is about to the player. */
	enum class Status {
		/** Click it now: the next number, a red pane, a right item, a pane with clicks left. */
		NEXT,
		/** "Click in order!": one of the next few after [NEXT], drawn fainter ([Tile.rank] 1 and up). */
		AHEAD,
		/** "Click in order!": a number further on. */
		TODO,
		/** Already done: a lime pane, an item with the glint, a pane at the target colour. */
		DONE,
		/** An item that isn't an answer. */
		WRONG,
		/** Nothing to do with it now: an on-time lane still to come, the target marker, a lane before the terminal moved. */
		IDLE,
	}

	/** What a tile shows big. */
	enum class Face {
		/** The order number ([Tile.number]). */
		NUMBER,
		/** The item's first letter ([Tile.letter]). */
		LETTER,
		/** The item's colour ([Tile.colour]). */
		COLOUR,
		/** Clicks left to the target, signed: left clicks if positive, right clicks if negative ([Tile.number]). */
		CLICKS,
		/** Only the state (pane terminal). */
		PLAIN,
		/**
		 * "Click the button on time!": the magenta pane over (and under) the lane that marks the target column. Never a
		 * click to make.
		 */
		MARK,
		/**
		 * "Click the button on time!": a pane of a lane. In the live lane the moving lime pane is [Status.NEXT] when it
		 * stands in the target column ("now") and [Status.AHEAD] elsewhere; the other panes there are [Status.TODO],
		 * [Tile.number] 1 for the one in the target column. Lanes done are [Status.DONE], lanes to come [Status.IDLE].
		 * A click on a lane does nothing on Hypixel, so it is never wrong.
		 */
		LANE,
		/**
		 * "Click the button on time!": a lane's terracotta button. The live lane's (lime) is [Status.NEXT] at the moment
		 * and [Status.AHEAD] while the pane is elsewhere (a click then is wrong: Hypixel holds the pane); buttons of lanes
		 * done are [Status.DONE], those to come [Status.TODO].
		 */
		BUTTON,
	}

	/**
	 * One tile.
	 *
	 * @property item the slot as the server last said, for [PendingClicks]
	 * @property col column on the board's grid, from 0
	 * @property row row on the board's grid, from 0
	 * @property number the order number, or the signed clicks left; 0 otherwise
	 * @property letter the first letter of the item's name, upper case; empty otherwise
	 * @property colour the item's colour, if it has one
	 * @property rank for [Status.AHEAD]: 1 is the one after next; 0 otherwise
	 * @property pending clicked, and the server hasn't answered yet
	 */
	@JvmRecord
	data class Tile(
		val item: TerminalSlot,
		val col: Int,
		val row: Int,
		val face: Face,
		val status: Status,
		val number: Int,
		val letter: String,
		val colour: Optional<TerminalColour>,
		val rank: Int,
		val pending: Boolean,
	) {
		fun slot(): Int = item.index()

		/**
		 * Whether a click with `button` (0 left, 1 right) is a wrong one: on anything but the tile to click now, or with
		 * the other button on a "Change all to same color!" pane. Never on an [Status.IDLE] tile.
		 */
		fun wrong(button: Int): Boolean {
			if (face == Face.LANE || face == Face.MARK) return false
			return when (status) {
				Status.IDLE -> false
				Status.NEXT -> face == Face.CLICKS && button != (if (number > 0) 0 else 1)
				else -> true
			}
		}
	}

	/** The tile for container slot `slot`. */
	fun tile(slot: Int): Optional<Tile> = Optional.ofNullable(tiles.firstOrNull { it.slot() == slot })

	/** Whether [done]/[total] mean anything. */
	fun hasProgress(): Boolean = total > 0

	/** Every tile done. */
	fun solved(): Boolean = hasProgress() && done >= total

	/** The kind in short words: "Click in order", "Starts with 'A'", "Select all light blue". */
	fun heading(): String = when (title.kind()) {
		TerminalKind.IN_ORDER -> "Click in order"
		TerminalKind.PANES -> "Correct the panes"
		TerminalKind.STARTS_WITH -> "Starts with '" + title.letter() + "'"
		TerminalKind.SELECT_COLOUR -> "Select all " + title.colour().map(::words).orElse("?")
		TerminalKind.SAME_COLOUR -> "Same colour"
		TerminalKind.ON_TIME -> "Click on time"
	}

	/** "3/14" (the on-time terminal counts its lanes: "1/3"), or empty without progress. */
	fun progress(): String = if (hasProgress()) "$done/$total" else ""

	companion object {
		private const val FILLER = "black_stained_glass_pane"
		private const val RED_PANE = "red_stained_glass_pane"
		private const val LIME_PANE = "lime_stained_glass_pane"

		@JvmStatic
		fun words(c: TerminalColour): String = c.id().replace('_', ' ')

		/**
		 * The board for a terminal's container slots (not the player's inventory).
		 *
		 * @param marks [dev.dungeonkit.core.terminal.TerminalSolver.solve] for these slots
		 * @param clicks [dev.dungeonkit.core.terminal.SameColourTarget.update] for "Change all to same color!", else ignored
		 * @param pending slots clicked and not answered yet ([PendingClicks.slots])
		 * @return empty when nothing matters yet (the items haven't arrived) or a slot holds something this kind never has:
		 *     the vanilla screen is the fallback
		 */
		@JvmStatic
		fun of(
			title: TerminalTitle,
			slots: List<TerminalSlot>,
			marks: List<Mark>,
			clicks: List<SameColour.Clicks>,
			pending: Set<Int>,
		): Optional<Board> {
			val kind = title.kind()
			val rankOf = marks.associate { it.index() to it.rank() }
			val clicksOf = clicks.associate { it.index() to it.clicks() }

			val matter = ArrayList<TerminalSlot>()
			for (s in slots) {
				if (s.empty() || s.path() == FILLER) continue
				if (!matters(kind, s)) return Optional.empty()
				matter.add(s)
			}
			if (matter.isEmpty()) return Optional.empty()
			matter.sortBy { it.index() }

			val grid = BoardGrid.of(matter)
			if (kind == TerminalKind.ON_TIME) return Optional.of(OnTimeBoard.of(title, matter, grid, pending))

			val tiles = matter.map { tile(title, it, grid.col(it), grid.row(it), rankOf, clicksOf, it.index() in pending) }
			val done = tiles.count { it.status == Status.DONE }
			val total = when (kind) {
				TerminalKind.STARTS_WITH, TerminalKind.SELECT_COLOUR -> done + rankOf.size
				else -> tiles.size
			}
			return Optional.of(Board(title, grid.cols, grid.rows, java.util.List.copyOf(tiles), done, total))
		}

		/** Whether a slot that is neither empty nor filler belongs to this kind's board. */
		private fun matters(kind: TerminalKind, s: TerminalSlot): Boolean = when (kind) {
			TerminalKind.IN_ORDER, TerminalKind.PANES -> s.path() == RED_PANE || s.path() == LIME_PANE
			TerminalKind.SAME_COLOUR -> s.pane() && sameColourPane(s)
			TerminalKind.STARTS_WITH, TerminalKind.SELECT_COLOUR -> true
			TerminalKind.ON_TIME -> s.pane() || s.path().endsWith("_terracotta")
		}

		private fun sameColourPane(s: TerminalSlot): Boolean = when (TerminalColour.ofItem(s.itemId(), s.name()).orElse(null)) {
			TerminalColour.RED, TerminalColour.ORANGE, TerminalColour.YELLOW, TerminalColour.GREEN, TerminalColour.BLUE -> true
			else -> false
		}

		private fun tile(
			title: TerminalTitle,
			s: TerminalSlot,
			col: Int,
			row: Int,
			rankOf: Map<Int, Int>,
			clicksOf: Map<Int, Int>,
			pending: Boolean,
		): Tile {
			val colour = TerminalColour.ofItem(s.itemId(), s.name())
			val rank = rankOf[s.index()]
			return when (title.kind()) {
				TerminalKind.IN_ORDER -> {
					val st = if (s.path() == LIME_PANE) Status.DONE
					else if (rank == null) Status.TODO
					else if (rank == 0) Status.NEXT
					else Status.AHEAD
					Tile(s, col, row, Face.NUMBER, st, s.count(), "", colour, if (st == Status.AHEAD) rank ?: 0 else 0, pending)
				}
				TerminalKind.PANES -> Tile(s, col, row, Face.PLAIN, if (s.path() == LIME_PANE) Status.DONE else Status.NEXT, 0, "",
					colour, 0, pending)
				TerminalKind.STARTS_WITH -> {
					val name = s.name().trim(Character::isWhitespace)
					val letter = if (name.isEmpty()) "" else name.substring(0, 1).uppercase()
					val fits = name.uppercase().startsWith(title.letter())
					Tile(s, col, row, Face.LETTER, answerStatus(s, rank, fits), 0, letter, colour, 0, pending)
				}
				TerminalKind.SELECT_COLOUR -> Tile(s, col, row, Face.COLOUR,
					answerStatus(s, rank, colour.isPresent && colour == title.colour()), 0, "", colour, 0, pending)
				TerminalKind.SAME_COLOUR -> {
					val left = clicksOf[s.index()] ?: 0
					Tile(s, col, row, Face.CLICKS, if (left == 0) Status.DONE else Status.NEXT, left, "", colour, 0, pending)
				}
				TerminalKind.ON_TIME -> throw IllegalStateException("on-time tiles come from OnTimeBoard")
			}
		}

		/**
		 * Starts-with and colour terminals: marked is an answer, a right item with the glint is done, the rest (a wrong
		 * item, clicked or not) is wrong.
		 */
		private fun answerStatus(s: TerminalSlot, rank: Int?, fits: Boolean): Status = when {
			rank != null -> Status.NEXT
			s.glint() && fits -> Status.DONE
			else -> Status.WRONG
		}
	}
}
