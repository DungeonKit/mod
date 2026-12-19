package dev.dungeonkit.core.alerts;

import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;

/**
 * The shared "Sound" + "Volume" options of every feature with an alert (Run alerts, Score, Three Weirdos) and the one
 * rule for playing through them. Features declare {@link #soundOption} and {@link #volumeOption} in their spec, then
 * call {@link #play}; the config screen's "Test sound" button uses the same path.
 */
public final class AlertSounds {
	public static final String SOUND_KEY = "sound";
	public static final String VOLUME_KEY = "volume";
	public static final int DEFAULT_VOLUME = 70;

	private AlertSounds() {
	}

	/** The "Sound" toggle (key {@code sound}); pair with {@link #volumeOption}. */
	public static OptionSpec<?> soundOption(String what) {
		return OptionSpec.bool(SOUND_KEY, "Sound", "Plays a short note-block sound with " + what + ".", true);
	}

	/** The "Volume" option (key {@code volume}), {@value #DEFAULT_VOLUME}% by default. */
	public static OptionSpec<?> volumeOption() {
		return OptionSpec.range(VOLUME_KEY, "Volume", "Sets how loud the note plays, within the game's master volume.", DEFAULT_VOLUME, 0, 100, "%");
	}

	/** These options declare the shared sound options. */
	public static boolean declares(OptionValues options) {
		return options.has(SOUND_KEY) && options.has(VOLUME_KEY);
	}

	/** Sound is on and the volume isn't 0. {@code false} for options that don't {@linkplain #declares declare} them. */
	public static boolean audible(OptionValues options) {
		return declares(options) && options.bool(SOUND_KEY) && options.integer(VOLUME_KEY) > 0;
	}

	/** Plays {@code severity} through {@code out} at the feature's volume, if {@link #audible}. */
	public static void play(FeatureSettings settings, SoundOut out, Severity severity) {
		play(settings.options(), out, severity);
	}

	public static void play(OptionValues options, SoundOut out, Severity severity) {
		if (out == null || !audible(options)) return;
		out.play(severity, options.integer(VOLUME_KEY) / 100f);
	}
}
