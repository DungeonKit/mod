package dev.dungeonkit.core.screens

import dev.dungeonkit.core.theme.ThemeSpec

/**
 * Which of the four looks of docs/DESIGN.md "Themed screens" a theme's Minecraft screens get: the built-in it is, or the
 * built-in its pack extends (a pack of a pack goes back to the first). The backdrop and the button style come from it; the
 * colours always come from the theme itself, so a pack's own colours show.
 */
enum class ScreenFamily(
	/** The built-in theme this look belongs to. */
	val builtIn: String,
	/** Slabs (Cryptlight, Orbit) instead of flat black (Vigil, Competitive). */
	val slabs: Boolean,
) {
	/** Cryptlight: deepslate bricks in the dark, a few soul embers. */
	CRYPT("cryptlight", true),

	/** Orbit: ink, stars and a planet's limb. */
	SPACE("orbit", true),

	/** Vigil: flat near-black, the accent on hover. */
	FLAT("vigil", false),

	/** Competitive: the game's own panorama, white on hover. */
	PANORAMA("competitive", false);

	companion object {
		/** How many parents are followed before giving up (a pack that names itself as its parent). */
		private const val MAX_DEPTH = 8

		/** The family of [spec]; [parentOf] finds a pack's parent by id. An unknown root is Cryptlight, the default. */
		@JvmStatic
		fun of(spec: ThemeSpec, parentOf: (String) -> ThemeSpec?): ScreenFamily {
			var at: ThemeSpec? = spec
			repeat(MAX_DEPTH) {
				val s = at ?: return CRYPT
				val parent = s.parent() ?: return byBuiltIn(s.id())
				at = parentOf(parent)
			}
			return CRYPT
		}

		private fun byBuiltIn(id: String): ScreenFamily = entries.firstOrNull { it.builtIn == id } ?: CRYPT
	}
}
