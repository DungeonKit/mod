package dev.dungeonkit.core.splits

import com.google.gson.JsonParser
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreTables
import dev.dungeonkit.core.splits.ScoredStates.scored
import dev.dungeonkit.core.splits.SplitStates.F7
import dev.dungeonkit.core.splits.SplitStates.M7
import dev.dungeonkit.core.splits.SplitStates.at
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The S moment beside the S+ one, and the floor's earliest S ("When S and S+ came"). */
class SMomentTest {
	private fun total(s: DungeonState) = ScoreEstimate.of(s).total().asInt
	private val boss = at(F7, RunPhase.BOSS, 250, true, true)
	private val low = (0..100).map { scored(boss, it.toDouble()) }.first { total(it) < ScoreTables.S }
	private val high = scored(boss, 100.0)
	/** Between S and S+. */
	private val mid = (0..100).map { scored(boss, it.toDouble()) }
		.first { total(it) in ScoreTables.S until ScoreTables.S_PLUS }
	private val run = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_000).with(Split.END, 400_000)

	@Test
	fun theStatesAreWhatTheySay() {
		assertTrue(ScoreEstimate.of(low).total().asInt < ScoreTables.S)
		assertTrue(ScoreEstimate.of(high).total().asInt >= ScoreTables.S_PLUS)
	}

	@Test
	fun sComesFirstThenSPlus() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(mid, 1, 200_000)
		assertEquals(200_000, m.s)
		assertEquals(SplitTimes.UNKNOWN, m.at)
		m.update(high, 1, 250_000)
		assertEquals(200_000, m.s)
		assertEquals(250_000, m.at)
		assertEquals(200_000, m.of(ScoreTables.S))
		assertEquals(250_000, m.of(ScoreTables.S_PLUS))
	}

	@Test
	fun bothAtOnceAreBothThen() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(high, 1, 250_000)
		assertEquals(250_000, m.s)
		assertEquals(250_000, m.at)
	}

	@Test
	fun joinedWithSOnlySPlusHasAMoment() {
		val m = SPlusMoment()
		m.update(mid, 1, 200_000)
		m.update(low, 1, 210_000) // a death takes S away
		m.update(high, 1, 250_000)
		assertEquals(SplitTimes.UNKNOWN, m.s, "S came before the run was seen")
		assertEquals(250_000, m.at)
	}

	@Test
	fun aLostSComingBackKeepsTheFirst() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(mid, 1, 200_000)
		m.update(low, 1, 210_000)
		m.update(mid, 1, 220_000)
		assertEquals(200_000, m.s)
	}

	@Test
	fun theNextRunStartsOver() {
		val m = SPlusMoment()
		m.update(low, 1, 100_000)
		m.update(mid, 1, 200_000)
		m.update(low, 2, 10_000)
		assertEquals(SplitTimes.UNKNOWN, m.s)
	}

	@Test
	fun theEarliestSIsKeptSavedAndRead() {
		val b = SplitBests()
		assertEquals(SplitTimes.UNKNOWN, b.s(F7))
		b.record(F7, run, 250_000, 200_000)
		b.record(F7, run, SplitTimes.UNKNOWN, 210_000)
		assertEquals(200_000, b.s(F7))
		assertEquals(250_000, b.sPlus(F7))
		b.record(F7, run, SplitTimes.UNKNOWN, 190_000)
		assertEquals(190_000, b.s(F7))
		val json = b.toJson()
		assertEquals(190_000, json.getAsJsonObject("floors").getAsJsonObject("F7").get("s").asLong)
		assertEquals(b.saved(F7), SplitBests.fromJson(json).saved(F7))
		assertEquals(SplitTimes.UNKNOWN, b.s(M7))
	}

	@Test
	fun anOldFileHasNoSAndJunkIsIgnored() {
		val old = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"end":400000,"s_plus":250000}}}"""))
		assertEquals(SplitTimes.UNKNOWN, old.s(F7))
		assertEquals(250_000, old.sPlus(F7))
		val junk = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"end":400000,"s":"soon"}}}"""))
		assertEquals(SplitTimes.UNKNOWN, junk.s(F7))
		val onlyS = SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"s":200000}}}"""))
		assertEquals(200_000, onlyS.s(F7))
	}
}
