package dev.dungeonkit.feature.arrows

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.device.ArrowAlign
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.Theme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArrowAlignFeatureTest {
	private val config = Config()
	private val feature = ArrowAlignFeature(config)
	private val goldor: DungeonState = SplitStates.boss(SplitStates.F7, 400, BossPhase.GOLDOR)

	/** Board 0 with two arrows wrong: index 0 (y 120, z 75) two clicks short, index 11 (y 121, z 77) one. */
	private fun wrongTwice(): IntArray = ArrowAlign.board(0).also { it[0] = 5; it[11] = 2 }

	@Test
	fun labelsTheWrongArrowsWithTheirClicksInGoldorsPhase() {
		feature.onState(goldor)
		assertTrue(feature.active())
		feature.onWall(wrongTwice())
		val labels = feature.labels()
		assertEquals(listOf("2", "1"), labels.map { it.text() })
		val first = labels[0]
		assertEquals(ArrowAlign.X + 0.15, first.x(), 1e-9)
		assertEquals(120 + ArrowAlignFeature.LABEL_RISE, first.y(), 1e-9)
		assertEquals(75.5, first.z())
		assertEquals(77.5, labels[1].z())
		assertEquals(Theme.TEXT_PRIMARY, first.colour())
	}

	@Test
	fun aDoneWallSaysAlignedInItsMiddle() {
		feature.onState(goldor)
		feature.onWall(ArrowAlign.board(4))
		val labels = feature.labels()
		assertEquals(1, labels.size)
		assertEquals(ArrowAlignFeature.ALIGNED, labels[0].text())
		assertEquals(Theme.SUCCESS, labels[0].colour())
		assertEquals(77.5, labels[0].z())
	}

	@Test
	fun anUnchangedWallKeepsTheSameList() {
		feature.onState(goldor)
		feature.onWall(wrongTwice())
		val before = feature.labels()
		feature.onWall(wrongTwice())
		assertSame(before, feature.labels())
		feature.onWall(ArrowAlign.board(0))
		assertEquals(listOf(ArrowAlignFeature.ALIGNED), feature.labels().map { it.text() })
	}

	@Test
	fun anUnknownWallShowsNothing() {
		feature.onState(goldor)
		feature.onWall(IntArray(ArrowAlign.SIZE) { ArrowAlign.EMPTY })
		assertTrue(feature.labels().isEmpty())
		feature.onWall(ArrowAlign.board(0).also { it[2] = 3 })
		assertTrue(feature.labels().isEmpty())
	}

	@Test
	fun onlyInGoldorsPhase() {
		for (phase in listOf(BossPhase.MAXOR, BossPhase.STORM, BossPhase.NECRON)) {
			feature.onState(SplitStates.boss(SplitStates.M7, 400, phase))
			assertFalse(feature.active(), phase.name)
		}
		feature.onState(goldor)
		feature.onWall(wrongTwice())
		assertEquals(2, feature.labels().size)
		feature.onState(SplitStates.boss(SplitStates.F7, 500, BossPhase.NECRON))
		assertTrue(feature.labels().isEmpty())
		feature.onState(goldor)
		assertTrue(feature.labels().isEmpty(), "forgotten until read again")
		feature.onState(DungeonState.OUTSIDE)
		assertFalse(feature.active())
	}

	@Test
	fun farFromTheWallForgets() {
		feature.onState(goldor)
		feature.onWall(wrongTwice())
		feature.forget()
		assertTrue(feature.labels().isEmpty())
		feature.onWall(wrongTwice())
		assertEquals(2, feature.labels().size)
	}

	@Test
	fun offMeansNothing() {
		config.feature("arrow_align").orElseThrow().setEnabled(false)
		feature.onState(goldor)
		assertFalse(feature.active())
		feature.onWall(wrongTwice())
		assertTrue(feature.labels().isEmpty())
	}
}
