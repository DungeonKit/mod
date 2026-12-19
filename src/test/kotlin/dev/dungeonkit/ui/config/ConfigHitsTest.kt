package dev.dungeonkit.ui.config

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.feature.SettingsWordingTest
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** What a point of the classic settings screen is over ([ConfigHits]) and the held slider ([SliderGrip]). */
class ConfigHitsTest {
	private lateinit var config: Config
	private lateinit var model: ConfigScreenModel
	private var saves = 0

	@BeforeEach
	fun setUp() {
		config = Config()
		SettingsWordingTest.SPECS.forEach(config::register)
		config.addListener { saves++ }
		model = ConfigScreenModel(config, mapOf(), { it.length * 6 }, UiPrefs.fixed(true, false))
		model.layout(480, 800)
	}

	/** The first shown card with a switch. */
	private fun switchCard() = model.cards().first { it.toggle != null }

	@Test
	fun theSamePointWithNothingChangedGivesTheSameHit() {
		val t = switchCard().toggle
		val first = model.hit(t.x() + 1.0, t.y() + 1.0)
		assertSame(first, model.hit(t.x() + 1.0, t.y() + 1.0))
		model.scrollBy(-1.0) // a relayout: the version goes up
		model.layout(480, 800)
		assertNotSame(first, model.hit(t.x() + 1.0, t.y() + 1.0))
	}

	@Test
	fun theSwitchTakesClicksTwoPixelsRoundIt() {
		val c = switchCard()
		val t = c.toggle
		assertEquals(Hit(Kind.TOGGLE, c, null, null), model.hit(t.x() - 2.0, t.y() + 1.0))
		assertEquals(Hit(Kind.TOGGLE, c, null, null), model.hit(t.right() + 1.5, t.y() - 2.0))
		assertNotEquals(Kind.TOGGLE, model.hit(t.x() - 3.0, t.y() + 1.0).kind())
	}

	@Test
	fun theClearButtonIsThereOnlyWhileSearching() {
		model.type('x'.code)
		model.layout(480, 800)
		val clear = model.searchClear()
		assertEquals(Kind.SEARCH_CLEAR, model.hit(clear.x() + 1.0, clear.y() + 1.0).kind())
		model.clearSearch()
		model.layout(480, 800)
		assertNotEquals(Kind.SEARCH_CLEAR, model.hit(clear.x() + 1.0, clear.y() + 1.0).kind())
	}

	@Test
	fun aCardBelowTheListTakesNoClicks() {
		model.layout(480, 140)
		val below = model.cards().first { it.box.y() > model.list().bottom() }
		assertEquals(Kind.NONE, model.hit(below.box.x() + 1.0, below.box.y() + 1.0).kind())
	}

	@Test
	fun anOptionResetCountsOnlyWhileTheOptionDiffers() {
		val general = model.cards().first()
		val bool = general.rows.first { it.spec is OptionSpec.BoolOption }
		val r = bool.reset
		assertEquals(Kind.CARD, model.hit(r.x() + 1.0, r.y() + 1.0).kind())
		general.options.set(bool.spec.key(), !general.options.bool(bool.spec.key()))
		model.layout(480, 800)
		assertEquals(Hit(Kind.OPTION_RESET, general, bool, null), model.hit(bool.reset.x() + 1.0, bool.reset.y() + 1.0))
	}

	/** A card with a plain slider (not "HUD scale"), opened, and that slider. */
	private fun openSlider(): Pair<Card, OptionRow> {
		val card = model.cards().first { c -> c.rows.any { it.spec is OptionSpec.IntOption && !it.sharpOnly } }
		if (!model.isExpanded(card.id)) model.toggleExpanded(card.id)
		model.layout(480, 800)
		return card to card.rows.first { it.spec is OptionSpec.IntOption && !it.sharpOnly }
	}

	@Test
	fun aSliderHeldByKeySavesOnceWhenTheKeyIsLetGo() {
		val (general, slider) = openSlider()
		val before = general.options.integer(slider.spec.key())
		while (model.focus().row !== slider) model.focusNext(1)
		saves = 0
		repeat(3) { model.adjust(-1, false) }
		assertSame(slider, model.sliding())
		assertTrue(config.inBatch())
		assertEquals(0, saves)
		model.keyReleased()
		assertFalse(config.inBatch())
		assertEquals(1, saves)
		assertNotEquals(before, general.options.integer(slider.spec.key()))
	}

	@Test
	fun theMouseTakesTheSliderFromTheKeysAndSavesOnRelease() {
		val (general, slider) = openSlider()
		while (model.focus().row !== slider) model.focusNext(1)
		model.adjust(1, false)
		val t = slider.track
		model.press(t.x().toDouble(), t.y() + 1.0, false) // ends the key's hold first, then grabs
		assertSame(slider, model.sliding())
		assertTrue(config.inBatch())
		model.adjust(1, false) // the mouse has it: the key leaves it alone
		assertSame(slider, model.sliding())
		saves = 0
		model.drag(t.right().toDouble())
		model.release()
		assertFalse(config.inBatch())
		assertEquals(1, saves)
		assertEquals((slider.spec as OptionSpec.IntOption).max(), general.options.integer(slider.spec.key()))
	}
}
