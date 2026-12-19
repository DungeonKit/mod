package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.dungeon.RunPhase;

/**
 * A moment of a run the HUD editor can show (docs/DESIGN.md "HUD editor"): the panels that are up together then, in the places they
 * get in the game. {@link #ALL} is no moment but every panel at once.
 */
public enum HudScene {
	ALL("All", RunPhase.BOSS), CLEARING("Clearing", RunPhase.CLEARING), BOSS("Boss", RunPhase.BOSS), AFTER_RUN("After a run", RunPhase.END);

	private static final HudScene[] VALUES = values();

	private final String label;
	private final RunPhase moment;

	HudScene(String label, RunPhase moment) {
		this.label = label;
		this.moment = moment;
	}

	public String label() {
		return label;
	}

	/** Where the sample run is in this scene; {@link #ALL} shows it in the boss, as the settings cards do. */
	public RunPhase moment() {
		return moment;
	}

	/** The one after it, round at the end. */
	public HudScene next() {
		return VALUES[(ordinal() + 1) % VALUES.length];
	}
}
