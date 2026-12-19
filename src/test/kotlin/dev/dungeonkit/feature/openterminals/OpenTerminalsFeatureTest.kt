package dev.dungeonkit.feature.openterminals

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.WorldLabel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OpenTerminalsFeatureTest {
	private val config = Config()
	private val feature = OpenTerminalsFeature(config)
	private val goldor = SplitStates.boss(SplitStates.F7, 400, BossPhase.GOLDOR)
	private val necron = SplitStates.boss(SplitStates.F7, 500, BossPhase.NECRON)

	/** Spot 0 (section 1) and spot 4 (the first of section 2) open. */
	private fun twoOpen() {
		feature.onState(goldor)
		feature.onStand("Inactive Terminal", 110.5, 113.0, 73.5, 1.975)
		feature.onStand("Inactive Terminal", 68.5, 109.0, 122.5, 1.975)
	}

	@Test
	fun anOpenTerminalCarriesALabelOverTheGamesNameTag() {
		twoOpen()
		val labels = feature.labels()
		assertEquals(listOf("Terminal", "Terminal"), labels.map { it.text() })
		val first = labels[0]
		assertEquals(110.5, first.x())
		assertEquals(73.5, first.z())
		assertEquals(113.0 + 1.975 + WorldLabel.NAME_GAP, first.y(), 1e-9)
		assertEquals(Theme.TEXT_PRIMARY, first.colour())
	}

	@Test
	fun aDoneTerminalLosesItsLabelAndAnUnchangedOneKeepsTheList() {
		twoOpen()
		val before = feature.labels()
		feature.onStand("Inactive Terminal", 110.5, 113.0, 73.5, 1.975)
		feature.onPlayers(1)
		assertSame(before, feature.labels(), "nothing changed, and the option is off")
		feature.onStand("Terminal Active", 110.5, 113.0, 73.5, 1.975)
		assertEquals(listOf(68.5), feature.labels().map { it.x() })
	}

	@Test
	fun withTheOptionATerminalATeammateStandsAtHasNone() {
		config.feature(OpenTerminalsFeature.SPEC.id()).orElseThrow().options().set(OpenTerminalsFeature.ALONE_KEY, true)
		twoOpen()
		feature.onPlayers(1 shl 4)
		assertEquals(listOf(110.5), feature.labels().map { it.x() })
		feature.onPlayers(0)
		assertEquals(2, feature.labels().size, "back once they left")
	}

	@Test
	fun nothingOutsideTheFightOrWhileOff() {
		twoOpen()
		config.feature(OpenTerminalsFeature.SPEC.id()).orElseThrow().setEnabled(false)
		assertFalse(feature.active())
		assertTrue(feature.labels().isEmpty())
		config.feature(OpenTerminalsFeature.SPEC.id()).orElseThrow().setEnabled(true)
		assertEquals(2, feature.labels().size)
		feature.onState(necron)
		assertFalse(feature.active())
		assertTrue(feature.labels().isEmpty())
	}
}
