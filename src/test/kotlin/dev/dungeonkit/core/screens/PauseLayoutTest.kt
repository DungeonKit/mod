package dev.dungeonkit.core.screens

import dev.dungeonkit.core.hud.Rect
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PauseLayoutTest {
	/** The game's pause grid on a 480x270 screen (GUI scale 4 at 1920x1080): 204 wide, rows 24 apart. */
	private val x0 = 480 / 2 - 102
	private val grid = listOf(
		Rect(x0, 73, 204, 20),
		Rect(x0, 97, 98, 20), Rect(x0 + 106, 97, 98, 20),
		Rect(x0, 121, 98, 20), Rect(x0 + 106, 121, 98, 20),
		Rect(x0, 145, 98, 20), Rect(x0 + 106, 145, 98, 20),
		Rect(x0, 169, 204, 20))

	@Test
	fun windowIsTheButtonsPlusPaddingAndAHeader() {
		val l = PauseLayout.of(grid, 480, 270, false)!!
		assertEquals(Rect(x0 - 8, 73 - PauseLayout.HEADER, 220, 189 + 8 - (73 - PauseLayout.HEADER)), l.box)
		assertFalse(l.row)
	}

	@Test
	fun rowGoesTwelveUnderTheLowestButtonInsideTheWindow() {
		val l = PauseLayout.of(grid, 480, 270, true)!!
		assertTrue(l.row)
		assertEquals(189 + 12, l.rowY)
		assertEquals(x0, l.rowX)
		assertEquals(x0 + 106, l.rowX2)
		assertEquals(l.rowY + 20 + 8, l.box.bottom())
	}

	@Test
	fun rowLeftOutWhenTheScreenIsTooShort() {
		val l = PauseLayout.of(grid, 480, 225, true)!!
		assertFalse(l.row)
		assertEquals(189 + 8, l.box.bottom())
	}

	@Test
	fun widgetsOutsideTheColumnDontCount() {
		// A mod's corner button and the game's own title text far left stay out of the window.
		val l = PauseLayout.of(grid + Rect(2, 2, 20, 20) + Rect(460, 250, 20, 20), 480, 270, false)!!
		assertEquals(x0 - 8, l.box.x)
		assertEquals(220, l.box.w)
	}

	@Test
	fun oddWidthStillFindsTheGrid() {
		val x = (481 - 212) / 2 + 4
		val l = PauseLayout.of(listOf(Rect(x, 80, 204, 20)), 481, 270, false)
		assertNotNull(l)
	}

	@Test
	fun nothingInTheColumnIsNoWindow() {
		assertNull(PauseLayout.of(listOf(Rect(0, 0, 20, 20)), 480, 270, true))
		assertNull(PauseLayout.of(emptyList(), 480, 270, true))
	}

	@Test
	fun headerNeverStartsAboveTheScreen() {
		assertEquals(0, PauseLayout.of(listOf(Rect(x0, 10, 204, 20)), 480, 270, false)!!.box.y)
	}

	@Test
	fun motifSitsAtTheHeadersRightLevelWithTheTitleOverTheRule() {
		val box = PauseLayout.of(grid, 480, 270, true)!!.box
		val e = Engravings.ORBIT_MOON
		assertTrue(PauseLayout.motifFits(box, 50, e.w))
		// its right edge on the buttons' right edge
		assertEquals(x0 + 204, PauseLayout.motifX(box, e.w) + e.w)
		for (m in listOf(Engravings.ORBIT_MOON, Engravings.CRYPT_MOON, Engravings.VIGIL_EYE)) {
			val y = PauseLayout.motifY(box, m.h)
			assertTrue(y >= box.y + PauseLayout.MOTIF_TOP, "under the window's top")
			assertTrue(y + m.h < box.y + PauseLayout.RULE_Y, "clear of the rule")
		}
		// a short motif's middle is the title's middle
		assertEquals(box.y + PauseLayout.TITLE_Y + 4, PauseLayout.motifY(box, Engravings.VIGIL_EYE.h) + Engravings.VIGIL_EYE.h / 2)
	}

	@Test
	fun motifLeftOutBesideATitleThatReachesIt() {
		val box = PauseLayout.of(grid, 480, 270, true)!!.box
		assertFalse(PauseLayout.motifFits(box, 190, Engravings.CRYPT_MOON.w))
	}
}
