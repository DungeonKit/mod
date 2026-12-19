package dev.dungeonkit.feature.blood

import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.feature.runoverview.RunOverview
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Optional

class BloodMobsFeatureTest {
	private val config = Config()
	private val alerts = Alerts(UiPrefs.fixed(false, false))
	private val sounds = mutableListOf<Severity>()
	private val feature = BloodMobsFeature(config, alerts, { severity, _ -> sounds.add(severity) }, { 0L })
	private val options = config.feature(BloodMobsFeature.SPEC.id()).orElseThrow().options()

	private fun Panel.row(label: String): Panel.Row? = (0 until rowCount()).map(::rowAt).firstOrNull { it.label() == label }

	private fun clearing(open: Boolean, cls: DungeonClass? = DungeonClass.MAGE): DungeonState {
		val s = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, if (open) 40 else 30, open, false)
		return DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(), s.elapsedSeconds(), s.party(),
			Optional.ofNullable(cls), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(), s.puzzleCount(), s.puzzles(),
			s.witherKeysPicked(), s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(), s.boss(), s.bossPhase(), s.score(),
			s.scoreRank(), s.completedRooms(), s.bloodRoomCounted(), s.won(), s.mimicKilled())
	}

	/** The door opens on tick 100 of an F7 run (420 ticks to wait). */
	private fun open(cls: DungeonClass? = DungeonClass.MAGE) {
		feature.onTick(0)
		feature.onState(clearing(false, cls))
		feature.onTick(100)
		feature.onState(clearing(true, cls))
	}

	@Test
	fun countsDownThenAlertsOnceAndSaysReady() {
		open()
		assertEquals(21, feature.bloodLeft())
		feature.onTick(500)
		assertEquals(1, feature.bloodLeft())
		assertNull(alerts.title())
		feature.onTick(520)
		assertEquals(0, feature.bloodLeft())
		assertEquals(BloodMobsFeature.TITLE, alerts.title())
		assertNull(alerts.subtitle())
		assertEquals(listOf(Severity.INFO), sounds)
		alerts.clear()
		feature.onTick(521)
		assertNull(alerts.title(), "once")
		assertEquals(listOf(Severity.INFO), sounds)
	}

	@Test
	fun onlyAsMageByDefault() {
		for (cls in listOf(DungeonClass.HEALER, null)) {
			val f = BloodMobsFeature(Config(), alerts, null) { 0L }
			f.onTick(0)
			f.onState(clearing(false, cls))
			f.onTick(100)
			f.onState(clearing(true, cls))
			assertEquals(-1, f.bloodLeft(), "$cls")
			f.onTick(600)
			assertNull(alerts.title(), "$cls")
		}
		options.set(BloodMobsFeature.MAGE_KEY, false)
		open(DungeonClass.HEALER)
		assertEquals(21, feature.bloodLeft(), "for anyone with the option off")
	}

	@Test
	fun theAlertAndTheRowHaveTheirOwnToggles() {
		options.set(BloodMobsFeature.ALERT_KEY, false)
		assertNull(feature.alertSample())
		open()
		feature.onTick(520)
		assertNull(alerts.title())
		assertEquals(0, feature.bloodLeft())
		options.set(BloodMobsFeature.ALERT_KEY, true)
		feature.onTick(521)
		assertNull(alerts.title(), "switching it on later replays nothing")
		options.set(BloodMobsFeature.ROW_KEY, false)
		assertEquals(-1, feature.bloodLeft())
		config.feature(BloodMobsFeature.SPEC.id()).orElseThrow().setEnabled(false)
		options.set(BloodMobsFeature.ROW_KEY, true)
		assertEquals(-1, feature.bloodLeft(), "feature off")
	}

	@Test
	fun theSampleIsASoftInfoAlert() {
		val sample = feature.alertSample()!!
		assertEquals(BloodMobsFeature.TITLE, sample.title())
		assertEquals(Theme.TEXT_PRIMARY, sample.colour())
		assertEquals(Severity.INFO, sample.severity())
	}

	@Test
	fun theRunOverviewShowsTheRowLast() {
		open()
		var s = clearing(true)
		val overview = RunOverview(config, { s }, { it.length }, UiPrefs.fixed(false, false), null,
			{ java.util.OptionalInt.empty() }, feature::bloodLeft)
		val p = overview.live()!!
		assertEquals("0:21", p.row(RunOverview.BLOOD)!!.shownValue())
		assertEquals(RunOverview.BLOOD, p.rowAt(p.rowCount() - 1).label())
		feature.onTick(520)
		val ready = overview.live()!!.row(RunOverview.BLOOD)!!
		assertEquals("Ready", ready.shownValue())
		assertEquals(Theme.SUCCESS, ready.shownColour())
		s = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 90, true, true)
		feature.onState(s)
		assertNull(overview.live()!!.row(RunOverview.BLOOD), "blood cleared")
	}
}
