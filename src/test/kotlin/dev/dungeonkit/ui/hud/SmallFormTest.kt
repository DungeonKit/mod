package dev.dungeonkit.ui.hud

import com.google.gson.JsonParser
import dev.dungeonkit.core.hud.HudAnchor
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudPositions
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.sample.SampleRun
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreSummary
import dev.dungeonkit.feature.score.ScoreHud
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.TargetCard
import dev.dungeonkit.ui.Theme
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.util.function.ToIntFunction

/** "Small form of a panel": the header line alone, set in the HUD editor and saved with the position. */
class SmallFormTest {
	@AfterEach
	fun cryptlightAgain() = Look.use(Look.CRYPTLIGHT)

	// Saved with the position

	@Test
	fun `small is saved with the position, and only when it is set`() {
		val positions = HudPositions {}
		positions.apply(mapOf(
			"run_overview" to HudStack.COLUMN.withSmall(true),
			"run_splits" to HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4)))
		val json = positions.toJson()
		assertTrue(json.getAsJsonObject("run_overview").get("small").asBoolean)
		assertFalse(json.getAsJsonObject("run_splits").has("small"))
		val back = HudPositions {}
		back.readSilently(JsonParser.parseString(json.toString()))
		assertEquals(positions.all(), back.all())
		assertTrue(back.getOr("run_overview", HudStack.COLUMN).small())
	}

	@Test
	fun `an odd small value is the usual form, and the position stays`() {
		val positions = HudPositions {}
		positions.readSilently(JsonParser.parseString(
			"""{"a": {"anchor": "TOP_LEFT", "x": 1, "y": 2, "small": "yes"}, "b": {"anchor": "TOP_LEFT", "x": 1, "y": 2, "small": 1}}"""))
		assertEquals(HudPosition.of(HudAnchor.TOP_LEFT, 1, 2), positions.get("a").orElseThrow())
		assertEquals(HudPosition.of(HudAnchor.TOP_LEFT, 1, 2), positions.get("b").orElseThrow())
	}

	@Test
	fun `moving and scaling keep it small`() {
		val p = HudPosition.of(HudAnchor.TOP_LEFT, 4, 4).withSmall(true)
		assertTrue(p.withScale(1.5f).small())
		assertTrue(HudPosition.fromScreen(10, 10, 50, 18, 480, 270, 1f, true).small())
		assertFalse(HudPosition.fromScreen(10, 10, 50, 18, 480, 270, 1f).small())
		assertTrue(HudStack.flows(HudStack.COLUMN.withSmall(true)), "a small one still flows in the column")
	}

	// The form

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	fun `the big number goes on the header line, nothing else`(look: Look) {
		Look.use(look)
		val run = Panel(WIDTH).header("Run", "F7", Theme.TEXT_SECONDARY).clearRows()
		run.hero("4:07", "Boss")
		run.row("Secrets", "31/45")
		run.row("Crypts", "5")
		run.layout()
		val small = SmallForms().of("run_overview", run)!!
		assertEquals("Run", small.title())
		assertEquals("4:07", small.status())
		assertNull(small.hero())
		assertEquals(0, small.rowCount())
		assertTrue(small.height() <= 18, "about a header high: ${small.height()} in $look")
		assertTrue(small.height() < run.height() / 2, "${small.height()} of ${run.height()} in $look")
		assertTrue(small.width() <= run.width(), "no wider than the panel")
		assertSame(look, small.look())
	}

	@Test
	fun `without a big number it is the status, and an unknown number stays muted`() {
		val party = Panel(WIDTH).header("Party", "4/5 alive", Theme.TEXT_PRIMARY).clearRows()
		party.row("Steve", "Healer")
		party.layout()
		val forms = SmallForms()
		val small = forms.of("teammates", party)!!
		assertEquals("4/5 alive", small.status())
		assertEquals(Theme.TEXT_PRIMARY, small.statusColour())

		val score = Panel(WIDTH).header("Score", null, 0).clearRows()
		score.hero(null, null)
		score.layout()
		val unknown = forms.of("score", score)!!
		assertEquals(Theme.UNKNOWN, unknown.status())
		assertEquals(Theme.TEXT_MUTED, unknown.statusColour())
	}

	@Test
	fun `a value the panel names wins over the big number, and a new header clears it`() {
		val forms = SmallForms()
		val score = Panel(WIDTH).header("Score", "S", Theme.TEXT_PRIMARY).clearRows()
		score.hero("278", "8 to S+")
		score.small("278 S", Theme.WARNING)
		score.layout()
		val small = forms.of("score", score)!!
		assertEquals("278 S", small.status())
		assertEquals(Theme.WARNING, small.statusColour())

		score.header("Score", "S", Theme.TEXT_PRIMARY)
		score.layout()
		assertNull(score.smallValue())
		assertEquals("278", forms.of("score", score)!!.status(), "the usual rule again")
		score.headerCount("Score", 3, "", "", Theme.TEXT_PRIMARY).small("x", 0)
		score.headerCount("Score", 3, "", "", Theme.TEXT_PRIMARY)
		assertNull(score.smallValue(), "a counted header clears it too")
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	fun `Score says its rank beside the number, in the rank's colour`(look: Look) {
		Look.use(look)
		val score = Panel(WIDTH).sigil(Sigil.SEAL)
		val state = SampleRun.state(RunPhase.BOSS)
		ScoreHud.fill(score, state, false)
		score.layout()
		val summary = ScoreSummary.of(state, ScoreEstimate.of(state))
		val rank = summary.rank().orElseThrow()
		val small = SmallForms().of("score_estimate", score)!!
		assertEquals("Score", small.title())
		assertEquals("${summary.total().asInt} $rank", small.status())
		assertEquals(Theme.tierColour(rank), small.statusColour())
		assertTrue(small.height() <= 18, "${small.height()} in $look")
	}

	@Test
	fun `an unknown score is a muted dash, without a rank`() {
		val score = Panel(WIDTH)
		ScoreHud.fill(score, SampleRun.state(RunPhase.BOSS), false)
		ScoreHud.total(score, ScoreSummary.of(DungeonState.OUTSIDE, ScoreEstimate.of(DungeonState.OUTSIDE)))
		score.layout()
		val small = SmallForms().of("score_estimate", score)!!
		assertEquals(Theme.UNKNOWN, small.status())
		assertEquals(Theme.TEXT_MUTED, small.statusColour())
	}

	@Test
	fun `the same panel every frame, and gold stays gold`() {
		val forms = SmallForms()
		val secrets = Panel(WIDTH).header("Secrets", null, 0).gold(true).clearRows()
		secrets.hero("5/5", "found")
		secrets.layout()
		val first = forms.of("room_secrets", secrets)
		assertSame(first, forms.of("room_secrets", secrets))
		assertTrue(first!!.gold())
	}

	@Test
	fun `no title or a card has no small form`() {
		val untitled = Panel(WIDTH).clearRows()
		untitled.row("a", "b")
		assertNull(SmallForms().of("x", untitled.layout()))
		val card = Panel(WIDTH).header("Necron", null, 0).card(TargetCard(WIDTH)).clearRows()
		assertNull(SmallForms().of("y", card))
	}

	// In the editor

	@Test
	fun `S or a right click sets it small in the column, and undo puts it back`() {
		val panels = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).first()
		val e = HudEditor(panels, HudPositions {})
		e.frame(480, 270, 1f, 4)
		e.measure()
		val usual = e.rect("run_overview")
		assertTrue(e.toggleSmallAt(usual.x() + 2.0, usual.y() + 2.0))
		assertEquals("run_overview", e.selected())
		assertTrue(e.isSmall("run_overview"))
		e.measure()
		val small = e.rect("run_overview")
		assertEquals(usual.x(), small.x())
		assertEquals(usual.y(), small.y())
		assertTrue(small.h() <= 18, "$small")
		assertEquals(0, e.panel(panels[0]).rowCount())
		assertTrue(HudStack.flows(e.changes()["run_overview"]!!), "still in the column")
		assertTrue(e.changes()["run_overview"]!!.small())

		assertTrue(e.undo())
		assertFalse(e.isSmall("run_overview"))
		assertNull(e.changes()["run_overview"], "back to the default")
		assertTrue(e.redo())
		assertTrue(e.isSmall("run_overview"))
		assertTrue(e.toggleSelectedSmall())
		assertFalse(e.isSmall("run_overview"))
	}

	@Test
	fun `nothing to set small where there is no element or no title`() {
		val untitled = Untitled()
		val e = HudEditor(listOf(untitled), HudPositions {})
		e.frame(480, 270, 1f, 4)
		e.measure()
		assertFalse(e.toggleSmallAt(470.0, 260.0))
		val r = e.rect(untitled.id())
		assertFalse(e.toggleSmallAt(r.x() + 1.0, r.y() + 1.0))
		assertFalse(e.isSmall(untitled.id()))
		assertFalse(e.toggleSelectedSmall())
	}

	/**
	 * At GUI scale 4 with Run splits and Party small, every fifth panel stands clear of the chat, also in colourblind mode,
	 * where with all of them full Puzzle status and Terminals don't ([HudEditorTest.fivePanelsLeaveTheChatAloneAtGuiScale4]).
	 */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	fun `two small panels make room for the fifth at GUI scale 4`(look: Look) {
		Look.use(look)
		val chat = Rect(0, 270 - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90)
		for (colourblind in listOf(false, true)) {
			for (panels in HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind)) {
				val positions = HudPositions {}
				positions.apply(mapOf("run_splits" to HudStack.COLUMN.withSmall(true), "teammates" to HudStack.COLUMN.withSmall(true)))
				val e = HudEditor(panels, positions)
				e.frame(480, 270, 1f, 4)
				e.measure()
				for ((i, p) in panels.withIndex()) {
					val a = e.rect(p.id())
					val what = "${p.id()} $a with ${panels.last().id()} in $look, colourblind $colourblind"
					assertFalse(overlap(a, chat), "the chat: $what")
					assertTrue(a.right() <= 480 && a.bottom() <= 270, "on screen: $what")
					for (j in 0 until i) assertFalse(overlap(a, e.rect(panels[j].id())), "$what vs ${panels[j].id()}")
				}
			}
		}
	}

	// Live

	@Test
	fun `the live HUD draws the header line of one set small`() {
		val panels = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).first()
		val live = panels.map { Live(it) }
		val positions = HudPositions {}
		val layout = HudLayout()
		layout.update(live, positions, 1f, 480, 270)
		val fullHeight = layout.panel(0).height()
		positions.apply(mapOf("run_overview" to HudStack.COLUMN.withSmall(true)))
		layout.update(live, positions, 1f, 480, 270)
		val small = layout.panel(0)
		assertEquals("Run", small.title())
		assertEquals(0, small.rowCount())
		assertTrue(small.height() < fullHeight / 2, "${small.height()} of $fullHeight")
		for (i in 1 until layout.count()) assertFalse(layout.overlap(0, i), "clear of ${live[layout.element(i)].id()}")
		layout.update(live, positions, 1f, 480, 270)
		assertSame(small, layout.panel(0), "no new panel each frame")
	}

	private class Live(private val e: HudElement) : HudElement by e {
		override fun live(): Panel = e.preview()
	}

	private class Untitled : HudElement {
		private val panel = Panel(WIDTH).clearRows().also { it.row("Thing", "1") }.layout()
		override fun id() = "untitled"
		override fun name() = "Untitled"
		override fun defaultPosition(): HudPosition = HudStack.COLUMN
		override fun enabled() = true
		override fun preview() = panel
		override fun live() = panel
	}

	private companion object {
		val WIDTH = ToIntFunction<String> { it.length * 6 }

		fun overlap(a: Rect, b: Rect) = a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom()
	}
}
