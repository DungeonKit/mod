package dev.dungeonkit.feature.score

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreTables
import dev.dungeonkit.core.splits.ScoredStates
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.splits.SplitStates.M3
import dev.dungeonkit.feature.splits.RunSplits
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.Toasts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicBoolean

/** "When S and S+ came": the moment beside Score's number for the 15 s after a run. */
class ScoreMomentTest {
	private val config = Config()
	private val bests = SplitBests()
	private val colourblind = AtomicBoolean()
	private val prefs = object : UiPrefs {
		override fun reduceMotion() = true
		override fun colourblind() = colourblind.get()
	}
	private var state: DungeonState? = null
	private val splits = RunSplits(config, bests, { true }, Toasts(UiPrefs.fixed(true, false)), { 1_000L }, { it.length * 6 }, prefs)
	private val score = ScoreHud(config, { state }, bests, null, null, { 1_000L }, { it.length * 6 }, prefs)

	/** Under S+ until blood is cleared (4: 2:30) in the first run, from the boss (5: 3:32) in the second. */
	private val first = ScoredStates.run(SplitStates.run(M3, 61, 150, 212, 400), 5)
	private val second = ScoredStates.run(SplitStates.run(M3, 60, 152, 229, 420), 4)

	/** Low until the boss, then an S that never becomes S+. */
	private fun onlyS(): List<DungeonState> {
		val run = SplitStates.run(M3, 61, 150, 212, 400)
		fun total(pct: Double) = ScoreEstimate.of(ScoredStates.scored(run.last(), pct)).total().asInt
		val pcts = (0..100).map(Int::toDouble)
		val low = pcts.first { total(it) < ScoreTables.S }
		val pct = pcts.first { total(it) in ScoreTables.S until ScoreTables.S_PLUS }
		return run.mapIndexed { i, s -> ScoredStates.scored(s, if (i >= 5) pct else low) }
	}

	private fun feed(states: List<DungeonState>) = states.forEach {
		state = it
		splits.onState(it)
		score.onState(it)
	}

	private fun hero(): Panel.Row = score.live()!!.hero() // !!: a panel with a number at the score screen

	@Test
	fun theFirstRunSaysWhenSPlusCameInTheMutedColour() {
		feed(first)
		assertEquals("S+ 3:32", hero().label())
		assertEquals(Theme.TEXT_SECONDARY, hero().labelColour())
	}

	@Test
	fun theSecondHasItsOwnMomentWithoutADelta() {
		feed(first)
		feed(second)
		assertEquals("S+ 2:32", hero().label(), "no room for the delta at GUI scale 4")
		assertEquals(Theme.TEXT_SECONDARY, hero().labelColour())
		assertEquals(152_000, bests.sPlus(M3))
		colourblind.set(true)
		assertEquals("S+ 2:32", hero().label())
	}

	@Test
	fun aRunThatOnlyMadeSSaysWhen() {
		feed(onlyS())
		assertEquals("S 3:32", hero().label())
		assertEquals(212_000, bests.s(M3))
		assertEquals(-1L, bests.sPlus(M3))
	}

	@Test
	fun theMomentTakesTheRankOutOfTheHeaderSoAPlainLineSaysItOnce() {
		feed(first)
		val p = score.live()!! // !!: the score screen has a panel
		assertEquals(null, p.status(), "Competitive's line was \"Score: 301 S+ S+ 3:32\"")
		assertEquals("S+ 3:32", hero().label())
		assertEquals("${hero().shownValue()} S+", p.smallValue(), "the small form keeps the rank")
	}

	@Test
	fun withoutAMomentTheHeaderKeepsTheRank() {
		feed(first.drop(5))
		assertEquals("S+", score.live()!!.status()) // !!: as above
	}

	@Test
	fun theEstimateIsMarkedWithAnAboutSignThatDoesNotRunIntoTheMinus() {
		assertEquals("≈", ScoreHud.ABOUT)
		assertEquals(ScoreHud.ABOUT, RunSplits.ABOUT, "one mark for an estimate across the HUD")
	}

	@Test
	fun duringTheRunItIsWhatIsMissing() {
		feed(first.dropLast(1))
		assertNotEquals("S+ 3:32", hero().label())
		assertEquals(null, hero().label(), "S+ reached: nothing is missing")
	}

	@Test
	fun withoutAMomentItIsAsBefore() {
		// Joined in the boss with S+: no moment, the line stays empty as it always was.
		feed(first.drop(5))
		assertEquals(null, hero().label())
		assertEquals(null, ScoreHud.momentText(dev.dungeonkit.core.score.ScoreSummary.UNKNOWN, 200_000))
	}
}
