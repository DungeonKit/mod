package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.ui.Theme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "No settings match" stands in the panels' room, clear of the game's hotbar, health and food rows. */
class ClickGuiNoMatchTest {
	/** The hotbar (22 px) with the health and food rows over it reach this far up from the bottom in vanilla. */
	private val gameRows = 22 + 1 + 9 + 1 + 9

	@Test
	fun theLineStandsInThePanelsRoomAboveTheGamesRows() {
		for ((w, h) in listOf(480 to 270, 640 to 360, 960 to 540, 1920 to 1080, 320 to 240)) {
			val y = ClickGuiLayout.noMatchY(h, Theme.LINE_HEIGHT)
			assertTrue(y >= ClickGuiLayout.MARGIN, "below the top at ${w}x$h: $y")
			assertTrue(y + Theme.LINE_HEIGHT <= ClickGuiLayout.roomBottom(h), "above the search box at ${w}x$h: $y")
			assertTrue(y + Theme.LINE_HEIGHT < h - gameRows, "above the health and food rows at ${w}x$h: $y")
			val middle = (ClickGuiLayout.MARGIN + ClickGuiLayout.roomBottom(h)) / 2
			assertTrue(y <= middle && middle <= y + Theme.LINE_HEIGHT, "in the middle of the room at ${w}x$h: $y")
		}
	}

	/** The plate holds the line with room round it and, like the line, stays clear of the search box and the game's rows. */
	@Test
	fun thePlateHoldsTheLineInThePanelsRoom() {
		for ((w, h) in listOf(480 to 270, 640 to 360, 960 to 540, 1920 to 1080, 320 to 240)) {
			val textW = 150
			val y = ClickGuiLayout.noMatchY(h, Theme.LINE_HEIGHT)
			val p = ClickGuiLayout.noMatchPlate(w, h, textW)
			assertEquals(textW + 2 * Theme.PAD_X, p.w(), "padded at the sides at ${w}x$h")
			assertEquals((w - textW) / 2 - Theme.PAD_X, p.x(), "centred like the text at ${w}x$h")
			assertTrue(p.y() <= y - 4, "rows above the letters at ${w}x$h")
			assertTrue(p.bottom() >= y + 8 + 3, "rows under the descenders at ${w}x$h")
			assertTrue(p.y() >= ClickGuiLayout.MARGIN, "below the top at ${w}x$h")
			assertTrue(p.bottom() <= ClickGuiLayout.roomBottom(h), "above the search box at ${w}x$h")
			assertTrue(p.bottom() < h - gameRows, "above the health and food rows at ${w}x$h")
		}
	}
}
