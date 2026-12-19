package dev.dungeonkit.feature.splits

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.splits.ScoredStates
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.splits.SplitStates.M3
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.hud.HudScene
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicBoolean

/** "When S and S+ came": Run splits' "S+ reached" row. */
class SPlusRowTest {
	private val config = Config()
	private val bests = SplitBests()
	private val colourblind = AtomicBoolean()
	private val prefs = object : UiPrefs {
		override fun reduceMotion() = true
		override fun colourblind() = colourblind.get()
	}
	private val splits = RunSplits(config, bests, { true }, Toasts(UiPrefs.fixed(true, false)), { 1_000L },
		{ it.length * 6 }, prefs)

	/** Under S+ until blood is cleared (4: 2:30) in the first run, from the boss (5: 3:32) in the second. */
	private val first = ScoredStates.run(SplitStates.run(M3, 61, 150, 212, 400), 5)
	private val second = ScoredStates.run(SplitStates.run(M3, 60, 152, 229, 420), 4)

	private fun on(on: Boolean = true) {
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.S_PLUS_KEY, on)
	}

	private fun feed(states: List<DungeonState>) = states.forEach(splits::onState)

	private fun row(p: Panel, label: String): Panel.Row? = (0 until p.rowCount()).map(p::rowAt).firstOrNull { it.label() == label }

	@Test
	fun offByDefault() {
		feed(first)
		assertNull(row(splits.live()!!, RunSplits.S_PLUS))
		assertNull(row(splits.narrow()!!, RunSplits.S_PLUS))
		assertNull(row(splits.preview(), RunSplits.S_PLUS))
	}

	@Test
	fun theFirstRunHasItsMomentWithoutADeltaAndSetsTheEarliest() {
		on()
		feed(first)
		val table = splits.live()!!
		assertEquals(table.rowCount() - 1, (0 until table.rowCount()).indexOfFirst { table.rowAt(it).label() == RunSplits.S_PLUS },
			"last, below End")
		assertEquals("3:32", row(table, RunSplits.S_PLUS)!!.shownValue())
		assertNull(row(table, RunSplits.S_PLUS)!!.note())
		assertNull(row(table, RunSplits.S_PLUS)!!.column(), "no segment: it is no split")
		assertEquals(212_000, bests.sPlus(M3))
	}

	@Test
	fun theSecondRunIsComparedWithTheEarliestBeforeIt() {
		on()
		feed(first)
		feed(second)
		val table = splits.live()!!
		val r = row(table, RunSplits.S_PLUS)!!
		assertEquals("2:32", r.shownValue())
		assertEquals("-1:00", r.note())
		assertEquals(Theme.delta(-60_000, false), r.noteColour())
		val narrow = row(splits.narrow()!!, RunSplits.S_PLUS)!!
		assertEquals("2:32", narrow.shownValue())
		assertNull(narrow.note(), "the narrow table has no deltas")
		assertEquals(152_000, bests.sPlus(M3))
	}

	@Test
	fun duringTheRunTheRowWaitsWithADashAndKeepsItsRoom() {
		on()
		feed(first)
		feed(second.subList(0, 4)) // the next run ends the table
		val p = splits.live()!!
		assertEquals(Theme.UNKNOWN, row(p, RunSplits.S_PLUS)!!.shownValue())
		val width = p.width()
		splits.onState(second[4])
		val later = splits.live()!!
		assertEquals("2:32", row(later, RunSplits.S_PLUS)!!.shownValue())
		assertEquals("-1:00", row(later, RunSplits.S_PLUS)!!.note())
		assertEquals(width, later.width(), "its room was kept")
	}

	@Test
	fun colourblindHasTheGlyph() {
		on()
		feed(first)
		feed(second)
		colourblind.set(true)
		assertEquals(Theme.GLYPH_GOOD + " -1:00", row(splits.live()!!, RunSplits.S_PLUS)!!.note())
	}

	@Test
	fun thePreviewsShowTheSampleRunWhichNeverHadSPlus() {
		on()
		assertEquals(Theme.UNKNOWN, row(splits.preview(HudScene.BOSS), RunSplits.S_PLUS)!!.shownValue())
		val alt = splits.altPreview()!!
		assertEquals(Theme.UNKNOWN, row(alt.panel(), RunSplits.S_PLUS)!!.shownValue())
		assertFalse(row(alt.narrow(), RunSplits.S_PLUS) == null)
	}
}
