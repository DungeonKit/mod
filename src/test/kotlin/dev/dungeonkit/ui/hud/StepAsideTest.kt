package dev.dungeonkit.ui.hud

import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Panels make way for the player list and the debug screen. */
class StepAsideTest {
	private val moving = StepAside(UiPrefs.fixed(false, false))

	@Test
	fun fullyThereWithNothingHeld() {
		moving.update(true, false, false, 0)
		assertEquals(1f, moving.alpha)
		assertFalse(moving.hidden)
	}

	@Test
	fun fadesWhileTheListIsHeldAndComesBack() {
		moving.update(true, false, false, 0)
		moving.update(true, true, false, 1_000)
		assertEquals(1f, moving.alpha, "starts where it was")
		moving.update(true, true, false, 1_000 + Theme.MOTION_ENTER_MS / 2L)
		assertTrue(moving.alpha < 1f && moving.alpha > StepAside.UNDER_PLAYER_LIST, "on its way: ${moving.alpha}")
		moving.update(true, true, false, 1_000 + Theme.MOTION_ENTER_MS.toLong())
		assertEquals(StepAside.UNDER_PLAYER_LIST, moving.alpha, 1e-6f)
		moving.update(true, true, false, 5_000)
		assertEquals(StepAside.UNDER_PLAYER_LIST, moving.alpha, 1e-6f, "stays while held")
		moving.update(true, false, false, 6_000)
		assertEquals(StepAside.UNDER_PLAYER_LIST, moving.alpha, 1e-6f, "comes back from where it is")
		moving.update(true, false, false, 6_000 + Theme.MOTION_ENTER_MS.toLong())
		assertEquals(1f, moving.alpha)
	}

	@Test
	fun atOnceWithReduceMotion() {
		val still = StepAside(UiPrefs.fixed(true, false))
		still.update(true, true, false, 0)
		assertEquals(StepAside.UNDER_PLAYER_LIST, still.alpha, 1e-6f)
		still.update(true, false, false, 1)
		assertEquals(1f, still.alpha)
	}

	@Test
	fun hiddenUnderTheDebugScreen() {
		moving.update(true, false, true, 0)
		assertTrue(moving.hidden)
		moving.update(true, false, false, 10)
		assertFalse(moving.hidden)
	}

	@Test
	fun offChangesNothing() {
		moving.update(true, true, false, 0)
		moving.update(true, true, false, 500)
		moving.update(false, true, true, 600)
		assertEquals(1f, moving.alpha)
		assertFalse(moving.hidden)
		moving.update(true, false, false, 700)
		assertEquals(1f, moving.alpha, "turned on again with the key up: no fade left over")
	}
}
