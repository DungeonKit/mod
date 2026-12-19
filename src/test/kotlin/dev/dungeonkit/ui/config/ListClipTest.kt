package dev.dungeonkit.ui.config

import dev.dungeonkit.core.hud.Rect
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ListClipTest {
	private val list = Rect(100, 50, 200, 120) // y 50..170

	@Test
	fun theCutLeavesTheGlowRoomAboveAndLeftAndEndsWithTheList() {
		val clip = ListClip.rect(list)
		assertEquals(list.x() - ListClip.GLOW, clip.x())
		assertEquals(list.y() - ListClip.GLOW, clip.y())
		assertEquals(list.right(), clip.right())
		assertEquals(list.bottom(), clip.bottom())
	}

	@Test
	fun aCardIsDrawnWhileItOrItsGlowReachesIntoTheCut() {
		assertTrue(ListClip.shows(Rect(102, 60, 196, 40), list), "inside")
		assertTrue(ListClip.shows(Rect(102, 20, 196, 28), list), "ends at 48: its glow is in the cut")
		assertFalse(ListClip.shows(Rect(102, 10, 196, 37), list), "ends at 47: nothing of it shows")
		assertTrue(ListClip.shows(Rect(102, 170, 196, 40), list), "starts on the list's last line")
		assertFalse(ListClip.shows(Rect(102, 171, 196, 40), list), "starts below the list")
	}

	@Test
	fun everyCardThatShowsMeetsTheCutAndNoneThatDoesNot() {
		val clip = ListClip.rect(list)
		for (y in -100..300) {
			val box = Rect(102, y, 196, 30)
			val meets = box.bottom() >= clip.y() && box.y() <= clip.bottom()
			assertEquals(meets, ListClip.shows(box, list), "card at $y")
		}
	}
}
