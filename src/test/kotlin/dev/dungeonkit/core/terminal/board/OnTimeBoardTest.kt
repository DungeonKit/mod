package dev.dungeonkit.core.terminal.board

import dev.dungeonkit.core.terminal.OnTimeLane
import dev.dungeonkit.core.terminal.board.Board.Face
import dev.dungeonkit.core.terminal.board.Board.Status
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OnTimeBoardTest {
	private fun built(live: Int, runner: Int, target: Int, pending: Set<Int> = setOf()): Board {
		val slots = Boards.onTime(live, runner, target).filter { !it.empty() && it.path() != "black_stained_glass_pane" }
		return OnTimeBoard.of(Boards.title(Boards.ON_TIME), slots, BoardGrid.of(slots), pending)
	}

	@Test
	fun progressCountsButtonsAndNeverLanePanes() {
		val b = built(3, 1, 4)
		assertEquals(3, b.total, "three lanes, three buttons")
		assertEquals(2, b.done, "two lanes behind: ten done panes, two done buttons")
		assertEquals(10, b.tiles.count { it.face == Face.LANE && it.status == Status.DONE })
	}

	@Test
	fun theSameAsTheBoardBuiltThroughOf() {
		for (live in 0..3) {
			for (runner in 1..5) {
				assertEquals(Boards.board(Boards.ON_TIME, Boards.onTime(live, runner, 3), setOf()), built(live, runner, 3), "$live/$runner")
			}
		}
	}

	@Test
	fun theGridIsCutToTheMarksTheLanesAndTheButtons() {
		val b = built(1, 3, 2)
		assertEquals(7, b.cols, "columns 1 to 7")
		assertEquals(5, b.rows, "the marks above, three lanes, the marks under")
		val button = b.tile(16).orElseThrow()
		assertEquals(6, button.col)
		assertEquals(1, button.row)
	}

	@Test
	fun aLaneToComeIsIdleButItsButtonIsToDo() {
		val b = built(1, 3, 2)
		assertEquals(Status.TODO, b.tile(34).orElseThrow().status)
		assertTrue((1..5).all { b.tile(27 + it).orElseThrow().status == Status.IDLE })
	}

	@Test
	fun withNoLiveLaneEveryTileWaits() {
		val lane = OnTimeLane(-1, 2, -1)
		val slots = Boards.onTime(0, 1, 2)
		for (s in slots.filter { it.pane() || it.path().endsWith("_terracotta") }) {
			val t = OnTimeBoard.tile(s, 0, 0, lane, false)
			assertEquals(Status.IDLE, t.status, s.toString())
			assertEquals(0, t.rank)
		}
	}

	@Test
	fun aPendingClickStaysOnItsTile() {
		val b = built(2, 4, 4, setOf(25))
		assertTrue(b.tile(25).orElseThrow().pending)
		assertEquals(1, b.tiles.count { it.pending })
	}
}
