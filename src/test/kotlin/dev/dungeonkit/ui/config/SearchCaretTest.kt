package dev.dungeonkit.ui.config

import dev.dungeonkit.ui.FontVersion
import java.util.function.ToIntFunction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SearchCaretTest {
	private var measured = 0
	private val width = ToIntFunction<String> { measured++; it.length * 6 }
	private val field = SearchField(32)
	private val caret = SearchCaret(field, width)

	@Test
	fun theCursorStandsBehindTheTextAndNothingMovesWhileItFits() {
		"secrets".forEach { field.type(it.code) }
		caret.measure(100)
		assertEquals(42, caret.x)
		assertEquals(0, caret.shift)
	}

	@Test
	fun aLongTextMovesLeftJustEnoughForTheCursorAndBackWhenItGoesHome() {
		"blood room secrets".forEach { field.type(it.code) } // 108 px
		caret.measure(60)
		assertEquals(108 + 2 - 60, caret.shift, "the cursor and its gap stay in the box")
		field.home()
		caret.measure(60)
		assertEquals(0, caret.shift)
	}

	@Test
	fun aRestingFrameMeasuresNothingButAFontOrBoxChangeDoes() {
		field.type('a'.code)
		caret.measure(60)
		val once = measured
		caret.measure(60)
		assertEquals(once, measured, "same text, cursor, box and font")
		caret.measure(50)
		assertEquals(once * 2, measured, "the box changed")
		FontVersion.changed()
		caret.measure(50)
		assertEquals(once * 3, measured, "the font changed")
	}

	@Test
	fun theLineStandsClearOfTheLastGlyphAtTheEndAndInTheGapMidText() {
		"abc".forEach { field.type(it.code) }
		caret.measure(100)
		assertEquals(18 + 1, caret.line(), "one pixel clear of the last glyph")
		field.left(false)
		caret.measure(100)
		assertEquals(12 - 1, caret.line(), "on the gap between b and c")
	}

	@Test
	fun theLineMovesWithALongTextAndStaysInTheBox() {
		"blood room secrets".forEach { field.type(it.code) } // 108 px
		caret.measure(60)
		assertEquals(108 + 1 - caret.shift, caret.line())
		assertEquals(59, caret.line(), "its pixel is the box's last")
		field.home()
		caret.measure(60)
		assertEquals(-1, caret.line(), "home: on the box's left edge, like an empty box's")
	}
}
