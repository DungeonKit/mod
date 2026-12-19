package dev.dungeonkit.core.config;

/** Config screen sidebar sections (docs/DESIGN.md "Screens"), in display order. */
public enum Category {
	GENERAL("General"),
	RUN_INFO("Run info"),
	PUZZLES("Puzzles"),
	BOSS("Boss"),
	ALERTS("Alerts"),
	HUD("HUD");

	private final String label;

	Category(String label) {
		this.label = label;
	}

	/** Sentence-case name shown to the player. */
	public String label() {
		return label;
	}
}
