package dev.dungeonkit.core.hud

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HudStackEdgeTest {
	private val gap = 6

	private fun HudStack.at(w: Int, h: Int): Int {
		place(w, h)
		return x()
	}

	@Test
	fun aPanelSentToTheRightEdgeKeepsTheSameMarginAsTheColumn() {
		val s = HudStack(gap).begin(480, 270)
		s.at(112, 94)
		val x = s.at(164, 106)
		assertEquals(480 - 164 - HudStack.COLUMN.x(), x)
	}

	@Test
	fun aBiggerFormKeepsTheMarginWhenItHasRoom() {
		val s = HudStack(gap).begin(480, 270)
		s.at(112, 94)
		s.at(164, 106)
		s.grow(1, 230, 106)
		assertEquals(480 - HudStack.EDGE - 230, s.x())
	}

	@Test
	fun aBiggerFormGoesFlushWithTheEdgeRatherThanOntoItsNeighbour() {
		val s = HudStack(gap).begin(480, 270)
		s.at(112, 94)
		s.at(164, 106)
		val middle = s.at(94, 94)
		assertEquals(4 + 112 + gap, middle)
		// 263 px with the margin would start at 213, over the middle panel, which ends at 216.
		s.grow(1, 263, 100)
		assertEquals(480 - 263, s.x())
	}

	@Test
	fun nothingPlacedEndsWithinTheMarginWhenItFits() {
		for ((w, h) in listOf(480 to 270, 640 to 360, 854 to 480, 960 to 540, 1280 to 540)) {
			val s = HudStack(gap).begin(w, h)
			for (size in listOf(112 to 94, 176 to 117, 102 to 103, 153 to 81, 101 to 48)) {
				s.place(size.first, size.second)
				val right = s.x() + size.first
				assertTrue(right <= w - HudStack.EDGE || s.x() == HudStack.COLUMN.x(), "$size on $w: ends at $right")
			}
		}
	}

	@Test
	fun rightOfTheChatAPanelGoesFlushWithTheEdgeRatherThanOntoTheChat() {
		val s = HudStack(gap).begin(480, 270)
		for ((w, h) in listOf(112 to 94, 176 to 117, 102 to 103, 153 to 81)) s.place(w, h)
		// With the margin it would start at 330, two pixels over the chat's right edge.
		assertEquals(480 - 146, s.at(146, 81))
		assertTrue(s.x() >= HudStack.CHAT_WIDTH)
	}
}
