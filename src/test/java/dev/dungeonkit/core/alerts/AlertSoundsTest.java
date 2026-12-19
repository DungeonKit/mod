package dev.dungeonkit.core.alerts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlertSoundsTest {
	private record Played(Severity severity, float volume) {}

	private final Config config = new Config();
	private final List<Played> played = new ArrayList<>();
	private final SoundOut out = (s, v) -> played.add(new Played(s, v));

	private FeatureSettings withSound() {
		return config.register(FeatureSpec.of("loud", "Loud", "Plays things.", Category.ALERTS, true,
				AlertSounds.soundOption("the thing"), AlertSounds.volumeOption()));
	}

	@Test
	void playsAtTheChosenVolume() {
		FeatureSettings f = withSound();
		AlertSounds.play(f, out, Severity.WARNING);
		assertEquals(List.of(new Played(Severity.WARNING, AlertSounds.DEFAULT_VOLUME / 100f)), played);
		f.options().set(AlertSounds.VOLUME_KEY, 100);
		AlertSounds.play(f, out, Severity.INFO);
		assertEquals(new Played(Severity.INFO, 1f), played.get(1));
	}

	@Test
	void silentWhenSoundOffOrVolumeZeroOrNoOutput() {
		FeatureSettings f = withSound();
		AlertSounds.play(f, null, Severity.INFO);
		f.options().set(AlertSounds.SOUND_KEY, false);
		assertFalse(AlertSounds.audible(f.options()));
		AlertSounds.play(f, out, Severity.INFO);
		f.options().set(AlertSounds.SOUND_KEY, true);
		f.options().set(AlertSounds.VOLUME_KEY, 0);
		assertFalse(AlertSounds.audible(f.options()));
		AlertSounds.play(f, out, Severity.INFO);
		assertTrue(played.isEmpty());
	}

	@Test
	void featuresWithoutTheOptionsNeverPlay() {
		FeatureSettings quiet = config.register(FeatureSpec.of("quiet", "Quiet", "Shows things.", Category.ALERTS, true,
				OptionSpec.bool("other", "Other", "Does other things.", true)));
		assertFalse(AlertSounds.declares(quiet.options()));
		assertFalse(AlertSounds.audible(quiet.options()));
		AlertSounds.play(quiet, out, Severity.CRITICAL);
		assertTrue(played.isEmpty());
		assertTrue(AlertSounds.declares(withSound().options()));
	}

	@Test
	void optionsAreSentenceCaseWithTheirKeys() {
		assertEquals(AlertSounds.SOUND_KEY, AlertSounds.soundOption("x").key());
		assertEquals("Plays a short note-block sound with each alert.",
				AlertSounds.soundOption("each alert").description());
		assertEquals(AlertSounds.VOLUME_KEY, AlertSounds.volumeOption().key());
		assertEquals(AlertSounds.DEFAULT_VOLUME, AlertSounds.volumeOption().defaultValue());
	}
}
