package dev.dungeonkit.core.score

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.model.Puzzle
import dev.dungeonkit.core.score.PointLoss.Kind
import dev.dungeonkit.core.score.ScoreEstimateTest.E
import dev.dungeonkit.core.score.ScoreEstimateTest.F5
import dev.dungeonkit.core.score.ScoreEstimateTest.F7
import dev.dungeonkit.core.score.ScoreEstimateTest.state
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PointsLostTest {
	private val solved = Puzzle("Quiz", Puzzle.State.SOLVED)
	private val iceFill = Puzzle("Ice Fill", Puzzle.State.PENDING)
	private val ticTacToe = Puzzle("Tic Tac Toe", Puzzle.State.FAILED)
	private val unknown = Puzzle("???", Puzzle.State.PENDING)

	private fun perfect(floor: Floor): DungeonState = ScoreEstimateTest.perfect(floor).let {
		if (floor.hasMimic()) it.withMimicKilled() else it
	}

	@Test
	fun aPerfectRunLosesNothing() {
		assertEquals(emptyList<PointLoss>(), PointsLost.of(perfect(F7)))
		assertEquals(emptyList<PointLoss>(), PointsLost.of(perfect(F5)))
	}

	@Test
	fun everyPartLargestFirst() {
		// F7, 13:00 of a 14:00 limit: speed full. 20 of 40 secrets (50% of 100%): 20 of 40 points. 3 crypts, 3 deaths (5 points),
		// one failed and one open puzzle, the Mimic not called.
		val s = state(F7, 100, 780, 20, 50.0, 3, 3, 3, listOf(solved, ticTacToe, iceFill))
		assertEquals(listOf(PointLoss(Kind.SECRETS, null, 20), PointLoss(Kind.PUZZLE, "Tic Tac Toe", 10),
			PointLoss(Kind.PUZZLE, "Ice Fill", 10), PointLoss(Kind.DEATHS, null, 5), PointLoss(Kind.CRYPTS, null, 2),
			PointLoss(Kind.MIMIC, null, 2)), PointsLost.of(s))
	}

	@Test
	fun timeAndRooms() {
		// 10% over F7's 840 s: 5 points of speed. 90% of the rooms: the blood and boss room are counted by the estimate.
		val slow = state(F7, 100, 924, 40, 100.0, 5, 0, 0, listOf()).withMimicKilled()
		assertEquals(listOf(PointLoss(Kind.TIME, null, 5)), PointsLost.of(slow))
		val rooms = state(F5, 80, 300, 40, 100.0, 5, 0, 0, listOf())
		val lost = PointsLost.of(rooms).single()
		assertEquals(Kind.ROOMS, lost.kind)
		assertEquals(ScoreTables.MAX_SKILL - ScoreEstimate.of(rooms).skill().asInt
			+ ScoreTables.MAX_EXPLORE - ScoreEstimate.of(rooms).explore().asInt, lost.points)
	}

	@Test
	fun puzzlesWithoutANameAndOnesTheTabOnlyCounts() {
		val s = state(F5, 100, 300, 40, 100.0, 5, 0, 3, listOf(solved, unknown))
		assertEquals(listOf(PointLoss(Kind.PUZZLE, null, 10), PointLoss(Kind.PUZZLE, null, 10)), PointsLost.of(s))
	}

	@Test
	fun theFirstDeathCostsOne() {
		assertEquals(listOf(PointLoss(Kind.DEATHS, null, 1)),
			PointsLost.of(state(F5, 100, 300, 40, 100.0, 5, 1, 0, listOf())))
	}

	@Test
	fun theEntranceCountsSeventyPercent() {
		// 3 deaths: 5 points, 4 on the Entrance; no Mimic there.
		assertEquals(listOf(PointLoss(Kind.DEATHS, null, 4)),
			PointsLost.of(state(E, 100, 300, 40, 100.0, 5, 3, 0, listOf())))
	}

	@Test
	fun unknownIsNotLost() {
		assertEquals(emptyList<PointLoss>(), PointsLost.of(state(F5, null, null, null, null, null, null, null, listOf())))
		assertEquals(emptyList<PointLoss>(), PointsLost.of(DungeonState.OUTSIDE))
		assertEquals(emptyList<PointLoss>(), PointsLost.of(null))
	}
}
