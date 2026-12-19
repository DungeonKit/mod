package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.feature.SettingsWordingTest
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.config.OptionRow
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Hit
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Kind
import java.util.function.ToIntFunction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** The ClickGUI by keyboard: Tab, Up and Down, Enter, Left and Right over every real feature. */
class ClickGuiKeysTest {
	private val sixEach = ToIntFunction<String> { it.codePointCount(0, it.length) * 6 }
	private lateinit var config: Config
	private lateinit var gui: ClickGuiModel

	@BeforeEach
	fun setUp() {
		config = Config()
		SettingsWordingTest.SPECS.forEach(config::register)
		gui = ClickGuiModel(config, UiPrefs.fixed(true, false), sixEach)
		gui.now(0, false)
		gui.layout(960, 540)
	}

	private fun tab(times: Int = 1, dir: Int = 1) = repeat(times) { gui.focusNext(dir) }

	/** Tabs until `stop` has the focus (at most once round). */
	private fun tabTo(test: (Hit) -> Boolean): Hit {
		repeat(500) {
			gui.focusNext(1)
			if (test(gui.focus())) return gui.focus()
		}
		error("never reached")
	}

	/** A module with a switch option, a slider and a choice among its rows. */
	private fun richModule(): ClickModule = gui.panels().flatMap { it.modules() }.first { m ->
		m.switchable() && m.rows().any { it.spec() is OptionSpec.BoolOption } && m.rows().any { it.spec() is OptionSpec.IntOption }
			&& m.rows().any { it.spec() is OptionSpec.EnumOption<*> }
	}

	private fun panelOf(m: ClickModule) = gui.panels().first { m in it.modules() }

	@Test
	fun nothingHasTheFocusUntilAKeyIsUsed() {
		assertSame(Hit.NONE, gui.focus())
		assertNull(gui.focusRect())
		assertNull(gui.enterPressed(), "Enter without focus is the game's")
		assertFalse(gui.adjust(1, false))
		assertFalse(gui.keysLead())
	}

	@Test
	fun tabGoesThroughEveryHeaderAndModuleThenTheButtonsAndRound() {
		val seen = ArrayList<Hit>()
		tab()
		val first = gui.focus()
		do {
			seen += gui.focus()
			tab()
		} while (gui.focus() != first)
		val expected = ArrayList<Hit>()
		for (p in gui.panels()) {
			expected += Hit(Kind.HEADER, p, null, null)
			for (m in p.modules()) expected += Hit(Kind.MODULE, p, m, null)
		}
		expected += Hit(Kind.CLASSIC, null, null, null)
		expected += Hit(Kind.HUD_EDITOR, null, null, null)
		assertEquals(expected, seen, "panels in category order, no Reset while nothing moved")
	}

	@Test
	fun shiftTabFromNothingStartsAtTheLastButtonAndGoesBack() {
		tab(dir = -1)
		assertEquals(Kind.HUD_EDITOR, gui.focus().kind)
		tab(dir = -1)
		assertEquals(Kind.CLASSIC, gui.focus().kind)
		tab(dir = -1)
		val last = gui.panels().last()
		assertEquals(Hit(Kind.MODULE, last, last.modules().last(), null), gui.focus())
	}

	@Test
	fun rightOpensAModulesOptionsAndTabGoesThroughThemUpAndDownSkipThem() {
		val m = richModule()
		val p = panelOf(m)
		tabTo { it.module === m }
		assertTrue(gui.adjust(1, false))
		assertTrue(m.expanded())
		tab()
		assertEquals(Hit(Kind.OPTION, p, m, m.rows().first()), gui.focus())
		gui.focusHead(-1)
		assertEquals(Hit(Kind.MODULE, p, m, null), gui.focus(), "Up goes back past the rows")
		gui.focusHead(1)
		val next = p.modules().getOrNull(p.modules().indexOf(m) + 1)
		if (next != null) assertSame(next, gui.focus().module, "Down skips the open rows")
		gui.focusHead(-1)
		assertTrue(gui.adjust(-1, false))
		assertFalse(m.expanded(), "Left closes it again")
	}

	@Test
	fun enterSwitchesAModuleOnceWhileHeld() {
		val m = richModule()
		tabTo { it.module === m && it.kind == Kind.MODULE }
		val before = m.on()
		assertEquals(Kind.MODULE, gui.enterPressed()?.kind)
		assertNotEquals(before, m.on())
		assertSame(Hit.NONE, gui.enterPressed(), "a held key presses once")
		assertNotEquals(before, m.on())
		gui.enterReleased()
		gui.enterPressed()
		assertEquals(before, m.on())
	}

	@Test
	fun enterOnTheGeneralSettingsModuleOpensIt() {
		tab(2)
		val m = gui.focus().module
		assertNotNull(m)
		assertFalse(m!!.switchable())
		gui.activate()
		assertTrue(m.expanded())
	}

	@Test
	fun enterOnAHeaderFoldsItAndTabGoesOnToTheNextPanel() {
		tab()
		val p = gui.panels().first()
		assertEquals(Hit(Kind.HEADER, p, null, null), gui.focus())
		gui.activate()
		assertTrue(p.folded())
		assertEquals(Hit(Kind.HEADER, p, null, null), gui.focus(), "the header keeps it")
		tab()
		assertEquals(Hit(Kind.HEADER, gui.panels()[1], null, null), gui.focus())
		assertNotNull(gui.button(Kind.RESET), "a fold counts for Reset")
		tab(dir = -1)
		assertTrue(gui.adjust(1, false))
		assertFalse(p.folded(), "Right opens it")
	}

	@Test
	fun leftAndRightStepEachKindOfOption() {
		val m = richModule()
		tabTo { it.module === m }
		gui.adjust(1, false)
		val bool = m.rows().first { it.spec() is OptionSpec.BoolOption }
		tabTo { it.row === bool && it.kind == Kind.OPTION }
		gui.adjust(-1, false)
		assertFalse(m.options().bool(bool.spec().key()))
		gui.adjust(1, false)
		assertTrue(m.options().bool(bool.spec().key()))
		gui.adjust(1, false)
		assertTrue(m.options().bool(bool.spec().key()), "Right on a switch that is on leaves it on")

		val choice = m.rows().first { it.spec() is OptionSpec.EnumOption<*> }
		tabTo { it.row === choice && it.kind == Kind.OPTION }
		val was = choice.valueText()
		gui.adjust(1, false)
		assertNotEquals(was, choice.valueText())
		gui.adjust(-1, false)
		assertEquals(was, choice.valueText())
	}

	@Test
	fun aSliderStepsByOneOrATenthAndSavesOnceWhenTheKeyIsLetGo() {
		val m = richModule()
		val slider = m.rows().first { it.spec() is OptionSpec.IntOption }
		val spec = slider.spec() as OptionSpec.IntOption
		tabTo { it.module === m }
		gui.adjust(1, false)
		tabTo { it.row === slider && it.kind == Kind.OPTION }
		var saves = 0
		config.addListener { saves++ }
		val start = m.options().integer(spec.key())
		val dir = if (start < spec.max()) 1 else -1
		gui.adjust(dir, false)
		gui.adjust(dir, false)
		assertSame(slider, gui.sliding(), "held like a mouse drag")
		assertEquals(0, saves, "nothing saved while the key is held")
		gui.keyReleased()
		assertEquals(1, saves)
		assertNull(gui.sliding())
		val stepped = m.options().integer(spec.key())
		assertEquals((start + 2 * dir).coerceIn(spec.min(), spec.max()), stepped)
		gui.adjust(-dir, true)
		gui.keyReleased()
		val tenth = maxOf(1, (spec.max() - spec.min()) / 10)
		assertEquals((stepped - dir * tenth).coerceIn(spec.min(), spec.max()), m.options().integer(spec.key()))
	}

	@Test
	fun aChangedOptionHasAResetStopThatHandsBackToItsRow() {
		val m = richModule()
		val p = panelOf(m)
		val bool = m.rows().first { it.spec() is OptionSpec.BoolOption }
		tabTo { it.module === m }
		gui.adjust(1, false)
		tabTo { it.row === bool && it.kind == Kind.OPTION }
		gui.activate()
		tab()
		assertEquals(Hit(Kind.OPTION_RESET, p, m, bool), gui.focus())
		assertNotNull(gui.focusRect())
		gui.activate()
		assertTrue(m.options().isDefault(bool.spec().key()))
		assertEquals(Hit(Kind.OPTION, p, m, bool), gui.focus(), "the reset went, its row has the focus")
	}

	@Test
	fun whatTheSearchHidesGivesTheFocusBack() {
		val m = richModule()
		val p = panelOf(m)
		tabTo { it.module === m }
		gui.adjust(1, false)
		tab()
		assertEquals(Kind.OPTION, gui.focus().kind)
		gui.adjust(-1, false) // a switch, a choice or a slider: something changes, the row stays
		gui.keyReleased()
		gui.toggleExpanded(p, m)
		assertEquals(Hit(Kind.MODULE, p, m, null), gui.focus(), "a closed module's row gives it to the module")
		"zzqx".codePoints().forEach { gui.type(it) }
		assertSame(Hit.NONE, gui.focus(), "no panel left")
		gui.clearSearch()
		tab()
		assertEquals(Kind.HEADER, gui.focus().kind, "Tab starts again")
	}

	@Test
	fun aClickTakesTheFocusAndTabGoesOnFromWhatWasClicked() {
		val p = gui.panels()[1]
		val m = p.modules().first()
		tab()
		val row = p.moduleRow(m)
		gui.press(row.x() + 30.0, row.y() + 4.0, ClickGuiModel.LEFT)
		assertSame(Hit.NONE, gui.focus())
		tab()
		assertEquals(Kind.MODULE, gui.focus().kind)
		assertNotEquals(m, gui.focus().module, "the one after the clicked module")
		assertSame(p, gui.focus().panel)
	}

	@Test
	fun theFocusedRowIsScrolledIntoViewAndItsPanelComesToTheFront() {
		gui.layout(320, 240)
		val p = gui.panels().maxBy { it.modules().size }
		val m = p.modules().last()
		tabTo { it.module === m && it.kind == Kind.MODULE }
		assertSame(p, gui.drawOrder().last())
		val rect = gui.focusRect()!!
		val body = p.body()
		assertTrue(rect.y() >= body.y() && rect.bottom() <= body.bottom(), "$rect in $body")
		assertTrue(rect.x() >= p.x && rect.right() <= p.x + p.w, "inside the panel's edges")
	}

	@Test
	fun enterOnResetPutsThePanelsBackAndHandsTheFocusToClassic() {
		gui.fold(gui.panels().first(), true)
		tab(dir = -1)
		tab(dir = -1)
		tab(dir = -1)
		assertEquals(Kind.RESET, gui.focus().kind)
		assertEquals(Kind.RESET, gui.activate().kind)
		assertTrue(gui.folds().isEmpty())
		assertEquals(Kind.CLASSIC, gui.focus().kind)
	}

	@Test
	fun theMouseMovingHandsTheTooltipBack() {
		tab()
		assertTrue(gui.keysLead())
		gui.mouseMoved()
		assertFalse(gui.keysLead())
		assertNotEquals(Hit.NONE, gui.focus(), "the brackets stay")
	}

	/** The first slider of [richModule], its module opened; the focus on its row. */
	private fun focusedSlider(): Pair<ClickModule, OptionRow> {
		val m = richModule()
		tabTo { it.module === m }
		gui.adjust(1, false)
		val slider = m.rows().first { it.spec() is OptionSpec.IntOption }
		tabTo { it.row === slider && it.kind == Kind.OPTION }
		return m to slider
	}

	@Test
	fun theArrowsLeaveASliderTheMouseHolds() {
		val (m, slider) = focusedSlider()
		val track = ClickGuiLayout.track(panelOf(m).optionRow(m, slider)!!)
		val key = (slider.spec() as OptionSpec.IntOption).key()
		gui.press(track.x() + track.w() / 2.0, track.y() + 1.0, ClickGuiModel.LEFT)
		assertSame(slider, gui.sliding(), "grabbed by the mouse")
		val held = m.options().integer(key)
		tab(dir = -1)
		tabTo { it.row === slider && it.kind == Kind.OPTION }
		gui.adjust(1, false)
		gui.keyReleased()
		assertEquals(held, m.options().integer(key), "the mouse has it")
		assertSame(slider, gui.sliding(), "letting go of a key doesn't end the drag")
		var saves = 0
		config.addListener { saves++ }
		gui.release()
		assertEquals(1, saves, "saved once, when the button is let go")
		assertNull(gui.sliding())
	}

	@Test
	fun anArrowOnASliderEndsAPanelDrag() {
		val (m, slider) = focusedSlider()
		val header = panelOf(m).header()
		gui.press(header.x() + 4.0, header.y() + 4.0, ClickGuiModel.LEFT)
		assertSame(panelOf(m), gui.dragging())
		tabTo { it.row === slider && it.kind == Kind.OPTION }
		gui.adjust(1, false)
		assertNull(gui.dragging(), "the keys took over")
		assertSame(slider, gui.sliding())
		gui.keyReleased()
		assertNull(gui.sliding())
	}

	@Test
	fun closingTheScreenSavesASliderHeldByKey() {
		val (_, slider) = focusedSlider()
		var saves = 0
		config.addListener { saves++ }
		gui.adjust(1, false)
		gui.adjust(-1, false)
		assertSame(slider, gui.sliding())
		gui.close()
		assertNull(gui.sliding())
		assertEquals(1, saves)
		assertFalse(config.inBatch())
	}
}
