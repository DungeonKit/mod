package dev.dungeonkit.feature.dragons

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.boss.Dragon
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.Looks
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DragonBoardFeatureTest {
	private val config = Config()
	private val feature = DragonBoardFeature(config, HudEditorTest::vanillaWidth, UiPrefs.fixed(false, false), null)
	private val lines = Samples.lines("scoreboard_m7_dragons.txt")
	private val witherKing: DungeonState = SplitStates.boss(SplitStates.M7, 400, BossPhase.WITHER_KING)
	private val necron: DungeonState = SplitStates.boss(SplitStates.M7, 380, BossPhase.NECRON)

	@AfterEach
	fun lookBack() = Look.use(Look.CRYPTLIGHT)

	private fun values(p: Panel) = (0 until p.rowCount()).map { p.rowAt(it).shownValue() }

	@Test
	fun upOnlyInTheWitherKingsPhase() {
		feature.onSidebar(lines)
		assertNull(feature.live(), "outside a run")
		feature.onState(necron)
		assertNull(feature.live())
		assertFalse(feature.active())
		feature.onState(witherKing)
		assertTrue(feature.active())
		val p = feature.live()!!
		assertEquals(listOf("Red", "Orange", "Green", "Blue", "Purple"), (0 until 5).map { p.rowAt(it).label() })
		assertEquals(listOf("1.2B", "640M", "950k", Theme.UNKNOWN, "12.3M"), values(p), "the lines heard before the phase")
		assertEquals((0 until 5).map { Theme.dragon(it) }, (0 until 5).map { p.rowAt(it).dot() })
		assertEquals("0 done", p.status())
		feature.onState(DungeonState.OUTSIDE)
		assertNull(feature.live())
		assertNull(feature.shown(Dragon.POWER), "forgotten after the run")
	}

	@Test
	fun aDestroyedStatueIsDone() {
		feature.onState(witherKing)
		feature.onSidebar(lines.drop(1))
		feature.onChin(Dragon.POWER, true)
		feature.onChin(Dragon.ICE, true)
		val p = feature.live()!!
		assertEquals(listOf("Done", "640M", "950k", "Done", "12.3M"), values(p))
		assertEquals(Theme.success(false), p.rowAt(0).shownColour())
		assertEquals("2 done", p.status())
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour())
	}

	@Test
	fun statuesAreNotReadOutsideThePhaseOrWhenOff() {
		feature.onChin(Dragon.POWER, true)
		feature.onState(witherKing)
		assertNull(feature.shown(Dragon.POWER))
		config.feature("dragon_board").orElseThrow().setEnabled(false)
		assertFalse(feature.active())
		assertNull(feature.live())
	}

	@Test
	fun healthComingInDoesNotWidenThePanel() {
		for (look in Looks.themes()) {
			Look.use(look)
			val f = DragonBoardFeature(Config(), HudEditorTest::vanillaWidth, UiPrefs.fixed(false, false), null)
			f.onState(witherKing)
			val empty = f.live()!!.width()
			f.onSidebar(lines)
			assertEquals(empty, f.live()!!.width(), look.name())
			assertEquals(empty, f.preview().width(), look.name())
		}
	}

	@Test
	fun thePreviewIsMidFight() {
		val p = feature.preview()
		assertEquals(listOf("Done", "640M", Theme.UNKNOWN, "1.2B", Theme.UNKNOWN), values(p))
		assertEquals("1 done", p.status())
		assertEquals(6, 1 + p.rowCount(), "a header and five rows")
	}
}
