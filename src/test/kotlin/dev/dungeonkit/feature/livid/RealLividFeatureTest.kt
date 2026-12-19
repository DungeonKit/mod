package dev.dungeonkit.feature.livid

import dev.dungeonkit.core.boss.Livid
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.mobs.HighlightStyle
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RealLividFeatureTest {
	private val config = Config()
	private val feature = RealLividFeature(config, HudEditorTest::vanillaWidth, UiPrefs.fixed(false, false), null)
	private val f5Boss: DungeonState = SplitStates.at(Floor(false, 5), RunPhase.BOSS, 300, true, true)

	private fun set(key: String, value: Any) = config.feature("real_livid").orElseThrow().options().set(key, value)

	@Test
	fun outlinesTheRealLividOnlyWhileItIsSeenInTheFight() {
		feature.see(1.0, 2.0, 3.0, 1.0, 2.0, 3.0, 0.6, 1.8)
		assertTrue(feature.highlights().isEmpty(), "outside the fight")
		feature.onState(f5Boss)
		assertTrue(feature.active())
		feature.onWool("red_wool")
		assertSame(Livid.HOCKEY, feature.real())
		feature.see(1.0, 2.0, 3.0, 0.5, 2.0, 3.0, 0.6, 1.8)
		val box = feature.highlights().single()
		assertEquals(0.7, box.minX(), 1e-9)
		assertEquals(3.8, box.maxY(), 1e-9)
		assertEquals(0.5, box.dx(), 1e-9, "glides from where it was a tick ago")
		assertEquals(Theme.DANGER, box.outline())
		assertSame(feature.highlights(), feature.highlights(), "the same list while it stands still")
		feature.see(1.0, 2.0, 3.0, 0.5, 2.0, 3.0, 0.6, 1.8)
		assertSame(box, feature.highlights().single(), "not rebuilt when nothing moved")
		feature.lost()
		assertTrue(feature.highlights().isEmpty(), "out of sight")
	}

	@Test
	fun anotherColourDropsTheOldBox() {
		feature.onState(f5Boss)
		feature.onWool("red_wool")
		feature.see(1.0, 2.0, 3.0, 1.0, 2.0, 3.0, 0.6, 1.8)
		feature.onWool("lime_wool")
		assertTrue(feature.highlights().isEmpty(), "until the scanner finds Smile Livid")
		feature.see(1.0, 2.0, 3.0, 1.0, 2.0, 3.0, 0.6, 1.8)
		feature.onState(DungeonState.OUTSIDE)
		assertTrue(feature.highlights().isEmpty(), "gone with the fight")
		assertFalse(feature.active())
	}

	@Test
	fun bracketsFollowTheStyle() {
		feature.onState(f5Boss)
		feature.onWool("blue_wool")
		feature.see(1.0, 2.0, 3.0, 1.0, 2.0, 3.0, 0.6, 1.8)
		assertSame(HighlightStyle.LOCK_ON, feature.style())
		assertEquals(1, feature.bracketed().size)
		set(RealLividFeature.STYLE_KEY, HighlightStyle.BOX)
		assertTrue(feature.bracketed().isEmpty())
		assertEquals(1, feature.highlights().size)
	}

	@Test
	fun thePanelNamesTheColourOnceTheWoolIsRead() {
		assertFalse(feature.enabled(), "the panel is off on a fresh install")
		set(RealLividFeature.PANEL_KEY, true)
		assertTrue(feature.enabled())
		assertNull(feature.live(), "outside the fight")
		feature.onState(f5Boss)
		val before = feature.live()!! // in the fight with the panel on
		assertEquals(Theme.UNKNOWN, before.status())
		assertEquals(Theme.TEXT_MUTED, before.statusColour())
		val width = before.width()
		feature.onWool("white_wool")
		val after = feature.live()!!
		assertEquals("Livid", after.title())
		assertEquals("White", after.status())
		assertEquals(width, after.width(), "room for every colour from the start")
		assertEquals(0, after.rowCount(), "the header alone")
		assertEquals("Red", feature.preview().status())
	}

	@Test
	fun offMeansNothingAtAll() {
		config.feature("real_livid").orElseThrow().setEnabled(false)
		feature.onState(f5Boss)
		feature.onWool("red_wool")
		feature.see(1.0, 2.0, 3.0, 1.0, 2.0, 3.0, 0.6, 1.8)
		assertFalse(feature.active(), "the scanner does nothing")
		assertTrue(feature.highlights().isEmpty())
		assertNull(feature.live())
	}
}
