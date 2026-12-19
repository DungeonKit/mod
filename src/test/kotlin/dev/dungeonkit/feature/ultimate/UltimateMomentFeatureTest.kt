package dev.dungeonkit.feature.ultimate

import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.boss.UltimateMoment
import dev.dungeonkit.core.boss.UltimateMomentsTest
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class UltimateMomentFeatureTest {
	private val config = Config()
	private val alerts = Alerts(UiPrefs.fixed(false, false))
	private val sounds = mutableListOf<Severity>()
	private val feature = UltimateMomentFeature(config, alerts, { severity, _ -> sounds.add(severity) }, { 0L })
	private val settings = config.feature(UltimateMomentFeature.SPEC.id()).orElseThrow()
	private val f7 = Floor(false, 7)

	@Test
	fun aHealerGetsTheTitleWithTheReasonOnce() {
		feature.onState(UltimateMomentsTest.state(f7, DungeonClass.HEALER))
		feature.onLine(UltimateMoment.MAXOR.line)
		assertEquals(UltimateMomentFeature.TITLE, alerts.title())
		assertEquals("Maxor is enraged", alerts.subtitle())
		assertEquals(listOf(Severity.INFO), sounds)
		alerts.clear()
		feature.onLine(UltimateMoment.MAXOR.line)
		assertNull(alerts.title(), "the subtitle after the chat line")
	}

	@Test
	fun otherClassesGetOnlyTheirs() {
		feature.onState(UltimateMomentsTest.state(f7, DungeonClass.MAGE))
		feature.onLine(UltimateMoment.MAXOR.line)
		feature.onLine(UltimateMoment.GOLDOR.line)
		assertNull(alerts.title())
		feature.onState(UltimateMomentsTest.state(Floor(true, 6), DungeonClass.MAGE))
		feature.onLine(UltimateMoment.SADAN.line)
		assertEquals("Sadan's giants are out", alerts.subtitle())
	}

	@Test
	fun eachMomentHasItsOwnToggleAndNothingIsReplayed() {
		settings.options().set(UltimateMoment.MAXOR.key, false)
		feature.onState(UltimateMomentsTest.state(f7, DungeonClass.HEALER))
		feature.onLine(UltimateMoment.MAXOR.line)
		assertNull(alerts.title())
		settings.options().set(UltimateMoment.MAXOR.key, true)
		feature.onLine(UltimateMoment.MAXOR.line)
		assertNull(alerts.title(), "switching it on later replays nothing")
		feature.onLine(UltimateMoment.GOLDOR.line)
		assertEquals("Goldor's fight starts", alerts.subtitle())
		alerts.clear()
		settings.setEnabled(false)
		feature.onState(UltimateMomentsTest.state(Floor(false, 5), DungeonClass.TANK))
		feature.onLine(UltimateMoment.LIVID.line)
		assertNull(alerts.title(), "feature off")
		assertEquals(listOf(Severity.INFO), sounds)
	}

	@Test
	fun theSampleFollowsTheOptions() {
		val first = feature.alertSample(null)!!
		assertEquals(UltimateMomentFeature.TITLE, first.title())
		assertEquals("Maxor is enraged", first.subtitle().text())
		assertEquals(Theme.TEXT_PRIMARY, first.colour())
		assertEquals(Severity.INFO, first.severity())
		assertEquals("Livid's fight starts", feature.alertSample(UltimateMoment.LIVID.key)!!.subtitle().text())
		for (m in UltimateMoment.entries) settings.options().set(m.key, false)
		assertNull(feature.alertSample(null))
		assertNull(feature.alertSample(UltimateMoment.SADAN.key))
	}
}
