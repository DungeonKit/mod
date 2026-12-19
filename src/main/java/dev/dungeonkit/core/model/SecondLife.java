package dev.dungeonkit.core.model;

/**
 * What saves you from a deadly hit, and then needs a while before it can again. Times from NoammAddons
 * ({@code features/impl/visual/MaskTimers.kt}).
 */
public enum SecondLife {
	BONZO_MASK("Bonzo's Mask", "Bonzo", 180, 3),
	SPIRIT_MASK("Spirit Mask", "Spirit", 30, 3),
	PHOENIX_PET("Phoenix Pet", "Phoenix", 60, 4);

	private final String itemName;
	private final String shortName;
	private final int cooldownSeconds;
	private final int safeSeconds;

	SecondLife(String itemName, String shortName, int cooldownSeconds, int safeSeconds) {
		this.itemName = itemName;
		this.shortName = shortName;
		this.cooldownSeconds = cooldownSeconds;
		this.safeSeconds = safeSeconds;
	}

	/** The game's name for it. */
	public String itemName() {
		return itemName;
	}

	/** One word, for a narrow row. */
	public String shortName() {
		return shortName;
	}

	/** From the save until it can save you again. */
	public int cooldownSeconds() {
		return cooldownSeconds;
	}

	/** From the save until you can die again. */
	public int safeSeconds() {
		return safeSeconds;
	}
}
