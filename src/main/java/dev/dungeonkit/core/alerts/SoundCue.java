package dev.dungeonkit.core.alerts;

import java.util.List;

/**
 * The vanilla note-block sounds behind each {@link Severity} (docs/DESIGN.md "Sound"), as plain data so the Minecraft glue only
 * looks up the sound and plays it. Pitches are note-block pitches (0.5 … 2.0); a delay is in client ticks.
 */
public final class SoundCue {
	public enum Instrument { CHIME, PLING, BELL }

	public record Note(Instrument instrument, float pitch, int delayTicks) {}

	private static final List<Note> INFO = List.of(new Note(Instrument.CHIME, 1.2f, 0));
	/** Two notes a fifth apart, 3 ticks (150 ms) between them. */
	private static final List<Note> WARNING = List.of(new Note(Instrument.PLING, 1.0f, 0),
			new Note(Instrument.PLING, 1.5f, 3));
	private static final List<Note> CRITICAL = List.of(new Note(Instrument.BELL, 0.7f, 0));

	private SoundCue() {}

	public static List<Note> notes(Severity severity) {
		return switch (severity) {
			case INFO -> INFO;
			case WARNING -> WARNING;
			case CRITICAL -> CRITICAL;
		};
	}
}
