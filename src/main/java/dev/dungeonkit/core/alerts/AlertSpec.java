package dev.dungeonkit.core.alerts;

/**
 * One alert to show: a title, an optional subtitle ({@code null} for none), a colour role the UI maps to a Theme token,
 * and the sound severity. {@code completes}: not a new moment but the last one again, now with its subtitle; no second sound.
 */
public record AlertSpec(RunAlert kind, String title, Subtitle subtitle, Tone tone, boolean completes) {
	public AlertSpec(RunAlert kind, String title, Subtitle subtitle, Tone tone) {
		this(kind, title, subtitle, tone, false);
	}

	/** Colour role, kept out of core so it doesn't depend on the UI's Theme. */
	public enum Tone {
		/** Wither key: primary text colour. */
		NEUTRAL,
		/** Blood key / blood door: danger red. */
		BLOOD,
		/** Something finished: success (colourblind-safe in the UI). */
		SUCCESS
	}

	public Severity severity() {
		return kind.severity();
	}
}
