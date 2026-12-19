package dev.dungeonkit.feature.score

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreTables
import dev.dungeonkit.core.splits.ScoredStates
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.splits.SplitStates.F7
import dev.dungeonkit.core.text.TimeFormat
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.Panel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertTrue
import dev.dungeonkit.ui.Looks
import org.junit.jupiter.api.Test

/** The moment beside Score's number after a run makes the panel no wider than its usual form, at GUI scale 4 in every theme. */
class ScoreMomentWidthTest {
	@AfterEach
	fun cryptlightAgain() = Look.use(Look.CRYPTLIGHT)

	private fun panel() = Panel(HudEditorTest::vanillaWidth)

	private fun state(phase: RunPhase, pct: Double): DungeonState =
		ScoredStates.scored(SplitStates.at(F7, phase, 754, true, true), pct)

	@Test
	fun noWiderThanTheUsualFormInEveryTheme() = Looks.themes().forEach(::noWiderThanTheUsualForm)

	private fun noWiderThanTheUsualForm(look: Look) {
		Look.use(look)
		val pcts = (0..100).map(Int::toDouble)
		fun total(pct: Double) = ScoreEstimate.of(state(RunPhase.BOSS, pct)).total().asInt
		// A panel keeps the widest it had in a run, and a run that comes to a rank was seen short of it first: "N to S+",
		// two digits as the estimate is at least that far off early on. Not "1 to S+": joined at 299, it can be 6 px wider.
		val usual = panel()
		ScoreHud.fill(usual, state(RunPhase.BOSS, pcts.last { total(it) <= ScoreTables.S_PLUS - 10 }), true)
		val usualWidth = usual.layout().width()
		// The widest moment before ten minutes. Past them Competitive, whose number, rank and moment share its first line, is a
		// digit wider (a known limit): an S+ that late is a slow F7 or M7, mostly with no panel beside Score.
		val moments = if (look.plain()) listOf(599_000L) else listOf(599_000L, 3_599_000L)
		for (pct in listOf(pcts.first { total(it) >= ScoreTables.S_PLUS }, pcts.first { total(it) >= ScoreTables.S })) {
			for (at in moments) {
				val end = panel()
				ScoreHud.fill(end, state(RunPhase.END, pct), true, true, at, at)
				val label = end.hero().label()
				assertTrue(label!!.endsWith(TimeFormat.seconds(at / 1000)), label) // !!: S or S+ with a moment
				assertTrue(end.layout().width() <= usualWidth,
					"$look: '$label' ${end.width()} > $usualWidth with '${usual.hero().label()}'")
			}
		}
	}
}
