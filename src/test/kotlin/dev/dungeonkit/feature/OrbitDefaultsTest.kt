package dev.dungeonkit.feature

import dev.dungeonkit.core.hud.HudTheme
import dev.dungeonkit.core.config.ThemeDefaults
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Orbit is Cryptlight's structure and motion in another material, so it keeps
 * Cryptlight's settings and offers nothing on a switch. A default of its own needs a reason.
 */
class OrbitDefaultsTest {
	@Test
	fun orbitHasNoDefaultsOfItsOwn() {
		assertTrue(ThemeDefaults.keys(HudTheme.ORBIT).isEmpty(), "Orbit's defaults are Cryptlight's")
		assertTrue(ThemeDefaults.overrides(HudTheme.ORBIT).isEmpty())
	}
}
