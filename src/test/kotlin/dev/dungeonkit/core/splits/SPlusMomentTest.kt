package dev.dungeonkit.core.splits

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.splits.ScoredStates.scored
import dev.dungeonkit.core.splits.SplitStates.F7
import dev.dungeonkit.core.splits.SplitStates.at
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.OptionalLong

class SPlusMomentTest {
	private val low = scored(at(F7, RunPhase.CLEARING, 100, true, false), 20.0)
	private val high = scored(at(F7, RunPhase.BOSS, 250, true, true), 100.0)

	@Test
	fun theStatesAreWhatTheySay() {
		assertTrue(ScoreEstimate.of(low).total().asInt < 300)
		assertTrue(ScoreEstimate.of(high).total().asInt >= 300)
	}

	@Test
	fun theMomentIsTheFirstStateWithSPlusAndStays() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		assertEquals(SplitTimes.UNKNOWN, m.at)
		m.update(high, 1, 250_400)
		assertEquals(250_400, m.at)
		m.update(low, 1, 260_000) // a death takes it away
		m.update(high, 1, 270_000) // and it comes back: the first time counts
		assertEquals(250_400, m.at)
	}

	@Test
	fun aRunJoinedWithSPlusHasNone() {
		val m = SPlusMoment()
		m.update(high, 1, 250_000)
		m.update(high, 1, 251_000)
		assertEquals(SplitTimes.UNKNOWN, m.at)
	}

	@Test
	fun unknownTotalsAreNoStart() {
		val m = SPlusMoment()
		m.update(at(F7, RunPhase.CLEARING, 10, false, false), 1, 10_000) // nothing known yet
		m.update(high, 1, 250_000)
		assertEquals(SplitTimes.UNKNOWN, m.at, "its first known total: joined, not reached")
	}

	@Test
	fun theScoreScreenAndOutsideReachNothing() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(scored(at(F7, RunPhase.END, 400, true, true), 100.0), 1, 400_000)
		m.update(DungeonState.OUTSIDE, 1, SplitTimes.UNKNOWN)
		m.update(null, 1, SplitTimes.UNKNOWN)
		assertEquals(SplitTimes.UNKNOWN, m.at)
	}

	@Test
	fun theNextRunStartsOver() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(high, 1, 250_000)
		m.update(low, 2, 90_000)
		assertEquals(SplitTimes.UNKNOWN, m.at)
		m.update(high, 2, 200_000)
		assertEquals(200_000, m.at)
	}

	@Test
	fun anUnknownTimeStaysUnknown() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(high, 1, SplitTimes.UNKNOWN)
		m.update(high, 1, 260_000)
		assertEquals(SplitTimes.UNKNOWN, m.at, "the moment was missed, a later one is no moment")
	}

	@Test
	fun theDeltaNeedsBoth() {
		assertEquals(OptionalLong.of(-8_000), SPlusTime(242_000, 250_000).delta())
		assertEquals(OptionalLong.of(3_000), SPlusTime(253_000, 250_000).delta())
		assertEquals(OptionalLong.empty(), SPlusTime(SplitTimes.UNKNOWN, 250_000).delta())
		assertEquals(OptionalLong.empty(), SPlusTime(242_000, SplitTimes.UNKNOWN).delta())
		assertEquals(OptionalLong.empty(), SPlusTime.NONE.delta())
	}
}
