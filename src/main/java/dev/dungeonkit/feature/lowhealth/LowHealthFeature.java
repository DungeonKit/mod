package dev.dungeonkit.feature.lowhealth;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.SoundOut;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.life.LowHealth;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.config.AlertSample;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * "Low health warning": a {@code danger} alert with the sharp sound when the player's health falls under the threshold
 * during a run (logic in {@link LowHealth}). Quiet in the lobby, after the run, while dead (the game's own state or the
 * tab list's "(DEAD)", which is how Hypixel's ghosts show) and while spectating. Draws nothing but the alert.
 */
public final class LowHealthFeature {
	static final String THRESHOLD_KEY = "threshold";
	public static final FeatureSpec SPEC = FeatureSpec.of("low_health", "Low health warning",
			"Alerts when your health falls under a share of its maximum during a run.", Category.ALERTS, true,
			OptionSpec.range(THRESHOLD_KEY, "Threshold", "Sets the share of your health that counts as low.",
					LowHealth.DEFAULT_PERCENT, LowHealth.MIN_PERCENT, LowHealth.MAX_PERCENT, "%"),
			AlertSounds.soundOption("the alert"), AlertSounds.volumeOption());

	static final String TITLE = "Low health";
	private static final Subtitle SUBTITLE = Subtitle.explaining("Heal or step back");

	private final FeatureSettings settings;
	private final Alerts alerts;
	private final SoundOut sound;
	private final LongSupplier now;
	private final Supplier<String> localPlayer;
	private final LowHealth tracker = new LowHealth();
	private boolean inRun;
	private boolean deadInTab;

	/** @param sound where alert sounds go; {@code null} for silent (tests) */
	public LowHealthFeature(Config config, Alerts alerts, SoundOut sound, LongSupplier now, Supplier<String> localPlayer) {
		this.settings = config.register(SPEC);
		this.alerts = alerts;
		this.sound = sound;
		this.now = now;
		this.localPlayer = localPlayer;
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		inRun = s != null && s.runActive();
		deadInTab = false;
		if (!inRun) return;
		String me = localPlayer.get();
		for (PartyMember m : s.party()) {
			if (m.dead() && m.name().equalsIgnoreCase(me)) deadInTab = true;
		}
	}

	/**
	 * Every client tick with the local player's health and maximum, as the game has them.
	 *
	 * @param out dead or spectating by the game's own state; {@code true} too when there is no player
	 */
	public void onHealth(float health, float max, boolean out) {
		boolean watching = settings.enabled() && inRun && !deadInTab && !out;
		int percent = settings.options().integer(THRESHOLD_KEY);
		if (!tracker.update(health, max, percent, watching)) return;
		alerts.show(Sigil.HEART, TITLE, SUBTITLE, Theme.DANGER, Severity.CRITICAL, now.getAsLong());
		AlertSounds.play(settings, sound, Severity.CRITICAL);
	}

	/** Preview for the config screen. */
	public AlertSample alertSample() {
		return new AlertSample(Sigil.HEART, TITLE, SUBTITLE, Theme.DANGER, Severity.CRITICAL);
	}
}
