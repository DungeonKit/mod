package dev.dungeonkit.core.alerts;

/** How loud an alert is (docs/DESIGN.md "Sound"): each maps to one {@link SoundCue}. */
public enum Severity {
	/** Something good or expected happened, or there is time to act on it: a soft chime. */
	INFO,
	/** Act now, or lose time or points: a two-note rise. */
	WARNING,
	/** Something went wrong: a sharp hit. */
	CRITICAL
}
