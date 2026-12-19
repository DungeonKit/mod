package dev.dungeonkit.feature.alerts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.AlertSpec;
import dev.dungeonkit.core.alerts.RunAlert;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RunAlertsFeatureTest {
	private static final UiPrefs PLAIN = UiPrefs.fixed(false, false);
	private static final DungeonState CLEARING = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false);

	private record Played(Severity severity, float volume) {}

	private final Config config = new Config();
	private final Alerts alerts = new Alerts(PLAIN);
	private final List<Played> played = new ArrayList<>();

	private long clock = 1_000;

	private RunAlertsFeature feature(UiPrefs prefs) {
		RunAlertsFeature f = new RunAlertsFeature(config, () -> CLEARING, alerts,
				(s, v) -> played.add(new Played(s, v)), () -> clock, prefs, () -> "Me");
		f.onState(CLEARING);
		return f;
	}

	private FeatureSettings settings() {
		return config.feature(RunAlertsFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specHasAToggleForEachAlertPlusSound() {
		assertEquals(Category.ALERTS, RunAlertsFeature.SPEC.category());
		assertTrue(RunAlertsFeature.SPEC.enabledByDefault());
		List<String> keys = RunAlertsFeature.SPEC.options().stream().map(o -> o.key()).toList();
		for (RunAlert a : RunAlert.values()) assertTrue(keys.contains(a.optionKey()), a.name());
		assertTrue(keys.contains(AlertSounds.SOUND_KEY));
		assertTrue(keys.contains(AlertSounds.VOLUME_KEY));
	}

	@Test
	void showsTitleAndPlaysSound() {
		feature(PLAIN).onChat(new ChatEvent.BloodCleared());
		assertTrue(alerts.visible(1_000));
		assertEquals("Blood cleared", alerts.title());
		assertEquals("The way to the boss is open", alerts.subtitle());
		assertEquals(Theme.SUCCESS, alerts.colour());
		assertEquals(List.of(new Played(Severity.WARNING, 0.7f)), played);
	}

	@Test
	void colourblindSuccessUsesTheSafeColour() {
		feature(UiPrefs.fixed(false, true)).onChat(new ChatEvent.MimicKilled("Alex"));
		assertEquals(Theme.SUCCESS_CB, alerts.colour());
	}

	/** The sigil says which alert it is before the title is read. */
	@Test
	void everyAlertHasItsOwnSigilInItsOwnColour() {
		RunAlertsFeature f = feature(PLAIN);
		f.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.empty()));
		assertEquals(Sigil.KEY, alerts.sigil());
		clock += 5_000;
		f.onChat(new ChatEvent.BloodOpened());
		assertEquals(Sigil.DOOR, alerts.sigil());
		clock += 5_000;
		f.onChat(new ChatEvent.BloodCleared());
		assertEquals(Sigil.EYE, alerts.sigil());
		clock += 5_000;
		f.onChat(new ChatEvent.MimicKilled("Alex"));
		assertEquals(Sigil.MIMIC, alerts.sigil());
		for (RunAlert a : RunAlert.values()) {
			for (AlertSpec.Tone tone : AlertSpec.Tone.values()) {
				for (boolean cb : new boolean[] {false, true}) {
					assertTrue(RunAlertsFeature.sigil(a).has(Sigil.Tone.of(RunAlertsFeature.colour(tone, cb))), a + " " + tone);
				}
			}
		}
	}

	@Test
	void coloursPerTone() {
		assertEquals(Theme.TEXT_PRIMARY, RunAlertsFeature.colour(AlertSpec.Tone.NEUTRAL, false));
		assertEquals(Theme.DANGER, RunAlertsFeature.colour(AlertSpec.Tone.BLOOD, true), "blood stays red");
	}

	@Test
	void featureOffOrAlertOffShowsNothing() {
		RunAlertsFeature f = feature(PLAIN);
		settings().options().set(RunAlert.KEY.optionKey(), false);
		f.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.empty()));
		settings().setEnabled(false);
		f.onChat(new ChatEvent.BloodOpened());
		assertFalse(alerts.visible(1_000));
		assertTrue(played.isEmpty());
	}

	@Test
	void soundOffOrZeroVolumeIsSilentButStillShows() {
		RunAlertsFeature f = feature(PLAIN);
		settings().options().set(AlertSounds.SOUND_KEY, false);
		f.onChat(new ChatEvent.BloodOpened());
		assertEquals("Blood opened", alerts.title());
		assertNull(alerts.subtitle());
		settings().options().set(AlertSounds.SOUND_KEY, true);
		settings().options().set(AlertSounds.VOLUME_KEY, 0);
		f.onChat(new ChatEvent.BloodCleared());
		assertEquals("Blood cleared", alerts.title());
		assertTrue(played.isEmpty());
	}

	@Test
	void alertSampleIsBloodClearedInTheCurrentPalette() {
		var sample = feature(PLAIN).alertSample(null);
		assertEquals("Blood cleared", sample.title());
		assertEquals(Sigil.EYE, sample.sigil());
		assertEquals("The way to the boss is open", sample.subtitle().text());
		assertEquals(Theme.SUCCESS, sample.colour());
		assertEquals(Severity.WARNING, sample.severity());
		RunAlertsFeature cb = new RunAlertsFeature(new Config(), () -> CLEARING, alerts, null, () -> 0L,
				UiPrefs.fixed(false, true), () -> "Me");
		assertEquals(Theme.SUCCESS_CB, cb.alertSample(null).colour());
	}

	/** The preview shows what would really come: of the alerts that are on, the one that matters most. */
	@Test
	void alertSampleFollowsTheOptions() {
		RunAlertsFeature f = feature(PLAIN);
		settings().options().set(RunAlert.WATCHER_DONE.optionKey(), false);
		assertEquals("Wither key", f.alertSample(null).title());
		assertEquals("Picked up by Steve", f.alertSample(null).subtitle().text());
		assertEquals(Sigil.KEY, f.alertSample(null).sigil());
		assertEquals(Severity.INFO, f.alertSample(null).severity());
		settings().options().set(RunAlert.KEY.optionKey(), false);
		assertEquals("Blood opened", f.alertSample(null).title());
		settings().options().set(RunAlert.BLOOD_OPENED.optionKey(), false);
		assertEquals("Last blood mobs", f.alertSample(null).title());
		assertEquals(Sigil.HOURGLASS, f.alertSample(null).sigil());
		settings().options().set(RunAlert.LAST_BLOOD_MOBS.optionKey(), false);
		assertEquals("Mimic dead", f.alertSample(null).title());
		settings().options().set(RunAlert.MIMIC_DEAD.optionKey(), false);
		assertNull(f.alertSample(null));
	}

	@Test
	void anOptionGivesItsOwnAlertWhileItIsOn() {
		RunAlertsFeature f = feature(PLAIN);
		assertEquals("Mimic dead", f.alertSample(RunAlert.MIMIC_DEAD.optionKey()).title());
		assertNull(f.alertSample(AlertSounds.SOUND_KEY));
		settings().options().set(RunAlert.MIMIC_DEAD.optionKey(), false);
		assertNull(f.alertSample(RunAlert.MIMIC_DEAD.optionKey()));
	}

	@Test
	void aLaterNameIsAddedWithoutASecondSound() {
		RunAlertsFeature f = feature(PLAIN);
		f.onChat(new ChatEvent.KeyUsable(ChatEvent.KeyType.WITHER));
		assertNull(alerts.subtitle());
		f.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Steve")));
		assertEquals("Wither key", alerts.title());
		assertEquals("Picked up by Steve", alerts.subtitle());
		assertEquals(1, played.size());
	}
}
