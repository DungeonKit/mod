package dev.dungeonkit.core.alerts;

/**
 * The run moments that get a title + sound. {@code optionKey} is the per-alert toggle's key in the feature's options;
 * names and descriptions are what the config screen shows.
 */
public enum RunAlert {
	KEY("keyPickedUp", "Key picked up", "Alerts when a Wither or Blood key is picked up.", Severity.INFO),
	BLOOD_OPENED("bloodOpened", "Blood opened", "Alerts when the blood door opens.", Severity.INFO),
	LAST_BLOOD_MOBS("lastBloodMobs", "Last blood mobs",
			"Alerts when the Watcher stops sending mobs: once the ones in the blood room are dead, the way to the boss opens.",
			Severity.INFO),
	WATCHER_DONE("watcherDone", "Blood cleared",
			"Alerts when the Watcher is done: every blood mob is dead and the way to the boss is open.", Severity.WARNING),
	MIMIC_DEAD("mimicDead", "Mimic dead",
			"Alerts when a teammate's mod calls the Mimic kill in party chat, on floors 6 and 7.",
			Severity.INFO);

	private final String optionKey;
	private final String label;
	private final String description;
	private final Severity severity;

	RunAlert(String optionKey, String label, String description, Severity severity) {
		this.optionKey = optionKey;
		this.label = label;
		this.description = description;
		this.severity = severity;
	}

	public String optionKey() {
		return optionKey;
	}

	public String label() {
		return label;
	}

	public String description() {
		return description;
	}

	public Severity severity() {
		return severity;
	}
}
