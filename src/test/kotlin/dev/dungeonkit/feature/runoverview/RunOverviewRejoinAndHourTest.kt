package dev.dungeonkit.feature.runoverview

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.DungeonTracker
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.parse.ScoreboardParser
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Audit 184: a rejoin in the boss reads "Boss" at once; a run over an hour widens the panel once and then holds. */
class RunOverviewRejoinAndHourTest {
	@AfterEach
	fun back() = Look.use(Look.CRYPTLIGHT)

	@Test
	fun rejoinedInTheBossTheHeroSaysBossBeforeAnyBossLine() {
		val sidebar = Samples.lines("scoreboard_f7_clearing.txt")
		val t = DungeonTracker()
		t.onScoreboard(ScoreboardParser.parse(sidebar.first(), sidebar.drop(1)))
		val o = RunOverview(Config(), { t.state() }, { it.length * 6 })
		assertEquals("Clear", o.live()!!.hero().label())
		t.onPosition(73.0, 221.0, 14.0) // standing in floor 7's boss room
		assertEquals("Boss", o.live()!!.hero().label())
	}

	@Test
	fun aRunOverAnHourWidensOnceAtTheHourAndHolds() {
		for (look in listOf(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)) {
			Look.use(look)
			for (cb in listOf(false, true)) {
				var s: DungeonState = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 30, false, false)
				val o = RunOverview(Config(), { s }, HudEditorTest::vanillaWidth, UiPrefs.fixed(false, cb))
				val underAnHour = o.live()!!.width()
				s = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 3599, true, true)
				assertEquals(underAnHour, o.live()!!.width(), "59:59, $look, colourblind $cb")
				s = SplitStates.at(SplitStates.F7, RunPhase.BOSS, 3600, true, true)
				val hour = o.live()!!.width()
				assertTrue(hour > underAnHour, "1:00:00 needs more room, $look")
				for (secs in listOf(3601, 4444, 7199)) {
					s = SplitStates.at(SplitStates.F7, RunPhase.BOSS, secs, true, true)
					assertEquals(hour, o.live()!!.width(), "$secs s, $look, colourblind $cb")
				}
				s = SplitStates.at(SplitStates.F7, RunPhase.END, 7199, true, true)
				assertEquals(hour, o.live()!!.width(), "end, $look")
			}
		}
	}
}
