package dev.dungeonkit.core.alerts;

/**
 * The small line of an alert and what it is for (docs/DESIGN.md "Components", the table of all alerts). Whoever writes one says which of the two
 * kinds it is; a theme that shows only the facts leaves the second one out.
 */
public record Subtitle(String text, boolean explains) {
	public Subtitle {
		if (text == null || text.isEmpty()) throw new IllegalArgumentException("no subtitle is null");
	}

	/** It has a name or a time that the title doesn't: "Picked up by Steve", "Full points until 14:00". */
	public static Subtitle detail(String text) {
		return new Subtitle(text, false);
	}

	/** It only says what the title means: "The reward is inside". */
	public static Subtitle explaining(String text) {
		return new Subtitle(text, true);
	}
}
