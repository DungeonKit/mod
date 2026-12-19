package dev.dungeonkit.core.screens

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackdropMarksTest {
	@Test
	fun competitiveStaysPlain() {
		for (g in MenuGroup.entries) assertNull(BackdropMarks.of(ScreenFamily.PANORAMA, g))
	}

	@Test
	fun orbitsPlanetSitsFlushInTheBottomRightAsOnTheTitle() {
		val m = BackdropMarks.of(ScreenFamily.SPACE, MenuGroup.WORLDS)!!
		assertEquals(Corner.BOTTOM_RIGHT, m.corner)
		assertEquals(480 - m.engraving.w, BackdropMarks.x(m, m.corner, 480))
		assertEquals(270 - m.engraving.h, BackdropMarks.y(m, m.corner, 270))
	}

	@Test
	fun othersKeepTheirMargin() {
		val m = BackdropMarks.of(ScreenFamily.CRYPT, MenuGroup.SERVERS)!!
		assertEquals(Corner.TOP_LEFT, m.corner)
		assertEquals(BackdropMarks.MARGIN, BackdropMarks.x(m, m.corner, 480))
		assertEquals(BackdropMarks.MARGIN, BackdropMarks.y(m, m.corner, 270))
		assertEquals(480 - BackdropMarks.MARGIN - m.engraving.w, BackdropMarks.x(m, m.corner.mirrored(), 480))
	}

	@Test
	fun aWidgetCloserThanTheGapBlocksIt() {
		val m = BackdropMarks.of(ScreenFamily.FLAT, MenuGroup.OPTIONS)!!
		val w = m.engraving.w
		// a button whose left edge is the gap away from the motif's right: clear; one pixel nearer: not
		assertTrue(BackdropMarks.clear(m, 6, 200, 6 + w + BackdropMarks.GAP, 190, 100, 20))
		assertFalse(BackdropMarks.clear(m, 6, 200, 6 + w + BackdropMarks.GAP - 1, 190, 100, 20))
		// a list over the whole middle doesn't reach a footer motif
		assertTrue(BackdropMarks.clear(m, 6, 240, 0, 33, 480, 200))
		// empty boxes never block
		assertTrue(BackdropMarks.clear(m, 6, 200, 6, 200, 0, 0))
	}

	@Test
	fun tooSmallAScreenGetsNone() {
		val m = BackdropMarks.of(ScreenFamily.CRYPT, MenuGroup.WORLDS)!!
		assertTrue(BackdropMarks.fits(m, 480, 270))
		assertFalse(BackdropMarks.fits(m, 120, 270))
	}
}
