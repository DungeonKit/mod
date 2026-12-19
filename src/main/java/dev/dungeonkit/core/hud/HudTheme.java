package dev.dungeonkit.core.hud;

/** The option "Theme": how the HUD looks (docs/DESIGN.md "Themes"). What each one draws is in {@code ui.Look}. */
public enum HudTheme {
	/**
	 * In the order of the picker: from the most decorated to the plainest. Orbit stands next to Cryptlight because it is Cryptlight's
	 * structure (bordered slabs, full motion, sigils) in another material; Vigil is the flat mix between those and Competitive.
	 */
	CRYPTLIGHT, ORBIT, VIGIL, COMPETITIVE
}
