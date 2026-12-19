package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.feature.SettingsWordingTest
import dev.dungeonkit.ui.UiPrefs
import java.util.function.ToIntFunction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The search's text as the ClickGUI draws it: the no-match line and the search box's tail are worked out
 * once per query and room, not every frame, and never go stale when the query changes.
 */
class ClickGuiSearchTextTest {
	/** 6 px a character, as the game's font is for most letters. */
	private val sixEach = ToIntFunction<String> { it.codePointCount(0, it.length) * 6 }

	private fun model(): ClickGuiModel {
		val config = Config()
		SettingsWordingTest.SPECS.forEach(config::register)
		return ClickGuiModel(config, UiPrefs.fixed(true, false), sixEach).also { it.layout(960, 540) }
	}

	private fun ClickGuiModel.typeAll(s: String) = s.codePoints().forEach { type(it) }

	@Test
	fun theNoMatchLineIsKeptWhileNothingChangesAndFollowsTheQuery() {
		val gui = model()
		gui.typeAll("zzqx")
		assertTrue(gui.noMatch())
		val first = gui.noMatchText(400, sixEach)
		assertEquals("No settings match \"zzqx\"", first)
		assertSame(first, gui.noMatchText(400, sixEach), "the same frame after frame")
		gui.typeAll("q")
		assertEquals("No settings match \"zzqxq\"", gui.noMatchText(400, sixEach), "a new letter shows at once")
		gui.backspace(false)
		gui.backspace(false)
		assertEquals("No settings match \"zzq\"", gui.noMatchText(400, sixEach), "so does a removed one")
		val wide = gui.noMatchText(400, sixEach)
		assertNotSame(wide, gui.noMatchText(130, sixEach), "a narrower window works it out again")
		assertTrue(sixEach.applyAsInt(gui.noMatchText(130, sixEach)) <= 130)
	}

	@Test
	fun aSearchThatEmptiesAndFillsAgainShowsTheNewQuery() {
		val gui = model()
		gui.typeAll("zzqx")
		val before = gui.noMatchText(400, sixEach)
		assertTrue(gui.clearSearch())
		assertFalse(gui.searching())
		assertFalse(gui.noMatch())
		gui.typeAll("zzqx")
		assertTrue(gui.noMatch())
		assertEquals(before, gui.noMatchText(400, sixEach))
		gui.clearSearch()
		gui.typeAll("wwvv")
		assertEquals("No settings match \"wwvv\"", gui.noMatchText(400, sixEach), "same length, other letters")
	}

	@Test
	fun searchingFollowsEveryKindOfEdit() {
		val gui = model()
		assertFalse(gui.searching())
		gui.typeAll("ti")
		assertTrue(gui.searching())
		gui.backspace(true)
		assertFalse(gui.searching(), "a word deleted")
		assertTrue(gui.paste("timer"))
		assertTrue(gui.searching(), "pasted")
		assertTrue(gui.clearSearch())
		assertFalse(gui.searching())
		assertFalse(gui.clearSearch(), "an empty search lets Esc close the screen")
	}

	@Test
	fun theSearchBoxShowsTheQuerysEndAndFollowsIt() {
		val gui = model()
		gui.typeAll("abcdefghij")
		assertEquals("fghij", gui.queryShown(30, sixEach))
		assertSame(gui.queryShown(30, sixEach), gui.queryShown(30, sixEach))
		gui.typeAll("k")
		assertEquals("ghijk", gui.queryShown(30, sixEach))
		assertEquals("abcdefghijk", gui.queryShown(200, sixEach))
	}

	@Test
	fun theTailCutsWholeCharactersFromTheLeft() {
		assertEquals("", ClickGuiLayout.tail("", 10, sixEach))
		assertEquals("abc", ClickGuiLayout.tail("abc", 18, sixEach))
		assertEquals("bc", ClickGuiLayout.tail("abc", 17, sixEach))
		assertEquals("c", ClickGuiLayout.tail("abc", 1, sixEach), "at least the last character")
		// A character outside the BMP is two UTF-16 units: never split it.
		val face = String(Character.toChars(0x1F600))
		assertEquals("${face}b", ClickGuiLayout.tail("a${face}b", 12, sixEach))
		assertEquals(face, ClickGuiLayout.tail("a$face", 1, sixEach))
	}
}
