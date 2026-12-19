package dev.dungeonkit.feature.alerts;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.AlertSpec;
import dev.dungeonkit.core.alerts.RunAlert;
import dev.dungeonkit.core.alerts.RunAlerts;
import dev.dungeonkit.core.alerts.SoundOut;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.AlertSample;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * "Run alerts": a centred title and a sound for the moments of a run worth noticing without reading chat (key picked
 * up, blood opened, blood cleared, Mimic dead), each with its own toggle. The logic is {@link RunAlerts}; this maps
 * its colour roles to Theme tokens, shows the title on the shared {@link Alerts} host and plays the sound.
 */
public final class RunAlertsFeature {
	public static final FeatureSpec SPEC = spec();

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final Alerts alerts;
	private final SoundOut sound;
	private final LongSupplier now;
	private final UiPrefs prefs;
	private final RunAlerts logic;

	/** @param sound where sounds go; {@code null} for silent (tests)
	 * @param localPlayer your own name, because the game names you like anybody else */
	public RunAlertsFeature(Config config, Supplier<DungeonState> state, Alerts alerts, SoundOut sound,
			LongSupplier now, UiPrefs prefs, Supplier<String> localPlayer) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.alerts = alerts;
		this.sound = sound;
		this.now = now;
		this.prefs = prefs;
		this.logic = new RunAlerts(kind -> settings.enabled() && on(kind), localPlayer);
	}

	private static FeatureSpec spec() {
		List<OptionSpec<?>> options = new ArrayList<>();
		for (RunAlert a : RunAlert.values()) options.add(OptionSpec.bool(a.optionKey(), a.label(), a.description(), true));
		options.add(AlertSounds.soundOption("each alert"));
		options.add(AlertSounds.volumeOption());
		return new FeatureSpec("run_alerts", "Run alerts",
				"Shows a title and plays a sound at keys, blood opening, the last blood mobs, blood cleared and the Mimic.",
				Category.ALERTS, true, options);
	}

	public void onState(DungeonState s) {
		logic.onState(s);
	}

	public void onChat(ChatEvent event) {
		logic.onChat(event, state.get(), now.getAsLong()).ifPresent(this::fire);
	}

	private void fire(AlertSpec spec) {
		if (spec.completes()) {
			alerts.complete(sigil(spec.kind()), spec.title(), spec.subtitle(), now.getAsLong());
			return;
		}
		alerts.show(sigil(spec.kind()), spec.title(), spec.subtitle(), colour(spec.tone(), prefs.colourblind()), spec.severity(),
				now.getAsLong());
		AlertSounds.play(settings, sound, spec.severity());
	}

	/** Preview for the config screen ({@link AlertPreview}), in the current palette. */
	public AlertSample alertSample(String option) {
		return RunAlerts.sample(kind -> on(kind) && (option == null || option.equals(kind.optionKey())))
				.map(this::sample).orElse(null);
	}

	/** "Blood cleared" as it would come, {@code null} while it or the feature is off. */
	public AlertSample clearedSample() {
		return settings.enabled() ? alertSample(RunAlert.WATCHER_DONE.optionKey()) : null;
	}

	private boolean on(RunAlert kind) {
		return settings.options().bool(kind.optionKey());
	}

	private AlertSample sample(AlertSpec s) {
		return new AlertSample(sigil(s.kind()), s.title(), s.subtitle(), colour(s.tone(), prefs.colourblind()), s.severity());
	}

	static Sigil sigil(RunAlert kind) {
		return switch (kind) {
			case KEY -> Sigil.KEY;
			case BLOOD_OPENED -> Sigil.DOOR;
			case LAST_BLOOD_MOBS -> Sigil.HOURGLASS;
			case WATCHER_DONE -> Sigil.EYE;
			case MIMIC_DEAD -> Sigil.MIMIC;
		};
	}

	/** The Theme token for a colour role. Blood red is the blood door's identity, not a verdict, so it stays red. */
	static int colour(AlertSpec.Tone tone, boolean colourblind) {
		return switch (tone) {
			case NEUTRAL -> Theme.TEXT_PRIMARY;
			case BLOOD -> Theme.DANGER;
			case SUCCESS -> Theme.verdict(true, colourblind);
		};
	}
}
