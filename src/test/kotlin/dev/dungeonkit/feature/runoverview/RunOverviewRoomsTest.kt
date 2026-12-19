package dev.dungeonkit.feature.runoverview

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.hud.HudScene
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import java.util.OptionalInt

/** The "Rooms left" row: there while clearing with a count from the map, gone otherwise, and the option. */
class RunOverviewRoomsTest {
	private val width = { s: String -> s.length * 6 }
	private var state: DungeonState = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 90, false, false)
	private var rooms: OptionalInt = OptionalInt.of(3)
	private var config = Config()
	private fun overview(colourblind: Boolean = false, config: Config = Config().also { this.config = it }) =
		RunOverview(config, { state }, width, UiPrefs.fixed(false, colourblind), null, { rooms })

	private fun Panel.row(label: String): Panel.Row? = (0 until rowCount()).map(::rowAt).firstOrNull { it.label() == label }

	@Test
	fun whileClearingTheRoomsTheMapShows() {
		val p = overview().live()!!
		assertEquals(5, p.rowCount())
		val row = p.row(RunOverview.ROOMS)!!
		assertEquals("3", row.shownValue())
		assertEquals(Theme.TEXT_PRIMARY, row.shownColour())
	}

	@Test
	fun noneLeftIsSuccess() {
		rooms = OptionalInt.of(0)
		assertEquals(Theme.SUCCESS, overview().live()!!.row(RunOverview.ROOMS)!!.shownColour())
		assertEquals(Theme.GLYPH_GOOD + " 0", overview(colourblind = true).live()!!.row(RunOverview.ROOMS)!!.shownValue())
	}

	@Test
	fun noRowWithoutACountInTheBossOrWithTheOptionOff() {
		rooms = OptionalInt.empty()
		assertNull(overview().live()!!.row(RunOverview.ROOMS), "no map")
		rooms = OptionalInt.of(2)
		state = SplitStates.at(SplitStates.F7, RunPhase.BOSS, 300, true, true)
		assertNull(overview().live()!!.row(RunOverview.ROOMS), "boss")
		state = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 90, false, false)
		val o = overview()
		config.feature(RunOverview.SPEC.id()).orElseThrow().options().set(RunOverview.ROOMS_KEY, false)
		assertNull(o.live()!!.row(RunOverview.ROOMS), "option off")
		assertEquals(4, o.live()!!.rowCount())
	}

	@Test
	fun aNewCountRebuildsTheRowAndTheWidthStaysPut() {
		val o = overview()
		rooms = OptionalInt.empty()
		val before = o.live()!!.width()
		rooms = OptionalInt.of(12)
		val p = o.live()!!
		assertEquals("12", p.row(RunOverview.ROOMS)!!.shownValue())
		assertEquals(before, p.width(), "kept from the start")
		rooms = OptionalInt.of(11)
		assertEquals("11", o.live()!!.row(RunOverview.ROOMS)!!.shownValue())
	}

	@Test
	fun theClearingPreviewHasTheSampleRowAndTheBossOneNot() {
		val o = overview()
		assertEquals(RunOverview.SAMPLE_ROOMS.toString(), o.preview(HudScene.CLEARING).row(RunOverview.ROOMS)!!.shownValue())
		assertNull(o.preview(HudScene.BOSS).row(RunOverview.ROOMS))
		config.feature(RunOverview.SPEC.id()).orElseThrow().options().set(RunOverview.ROOMS_KEY, false)
		assertNull(o.preview(HudScene.CLEARING).row(RunOverview.ROOMS))
		assertSame(o.preview(HudScene.CLEARING), o.preview(HudScene.CLEARING), "cached")
	}
}
