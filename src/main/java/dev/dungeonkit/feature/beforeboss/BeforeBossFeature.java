package dev.dungeonkit.feature.beforeboss;

import dev.dungeonkit.core.alerts.RunAlerts;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.score.BeforeBossCheck;
import dev.dungeonkit.core.score.MissingPoint;
import dev.dungeonkit.core.score.RunGoal;
import dev.dungeonkit.core.score.ScoreTables;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.config.ToastSample;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * "Before-boss check": when blood is cleared, one line lists what the run can still get for S+, with an option for each
 * kind. It is the small line of the "Blood cleared" alert, or a toast when that alert is off, so there is one thing to
 * read. The logic is {@link BeforeBossCheck}.
 */
public final class BeforeBossFeature {
	static final String PUZZLES_KEY = "puzzles", FAILED_KEY = "failed", SECRETS_KEY = "secrets", CRYPTS_KEY = "crypts";
	static final String TITLE = title(ScoreTables.S_PLUS);
	/** Longer than other toasts and alerts: it is a list. */
	static final long SHOW_MS = 6_000, ALERT_HOLD_MS = 4_000;
	public static final FeatureSpec SPEC = FeatureSpec.of("before_boss", "Before-boss check",
			"Shows what is still open for S+ (or S) once blood is cleared, in that alert or a small message.", Category.ALERTS, true,
			OptionSpec.bool(PUZZLES_KEY, "Puzzles", "Lists puzzles that are not done yet.", true),
			OptionSpec.bool(FAILED_KEY, "Failed puzzles", "Lists failed puzzles, which an Architect's First Draft can reset.", true),
			OptionSpec.bool(SECRETS_KEY, "Secrets", "Lists how many more secrets that rank takes.", true),
			OptionSpec.bool(CRYPTS_KEY, "Crypts", "Lists how many crypts are missing to five.", true));

	/** Sample for the config screen; worth what they are on a normal floor. */
	private static final List<MissingPoint> PREVIEW = List.of(
			new MissingPoint(MissingPoint.Kind.PUZZLE, Optional.of("Ice Fill"), 1, 10),
			new MissingPoint(MissingPoint.Kind.SECRETS, Optional.empty(), 4, 4),
			new MissingPoint(MissingPoint.Kind.CRYPTS, Optional.empty(), 2, 2));

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final Toasts toasts;
	private final Alerts alerts;
	private final Supplier<AlertSample> cleared;
	private final LongSupplier now;
	private final BeforeBossCheck check;

	/**
	 * Has to hear of a chat line after the "Blood cleared" alert does.
	 *
	 * @param cleared that alert as it would come, {@code null} while it is off (for the settings cards)
	 */
	public BeforeBossFeature(Config config, Supplier<DungeonState> state, Toasts toasts, Alerts alerts,
			Supplier<AlertSample> cleared, LongSupplier now) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.toasts = toasts;
		this.alerts = alerts;
		this.cleared = cleared;
		this.now = now;
		this.check = new BeforeBossCheck(this::listed);
	}

	private boolean listed(MissingPoint.Kind kind) {
		return settings.options().bool(key(kind));
	}

	/** The alert with the kinds that are on, also while the feature is off; {@code null} when none is, or the alert is off. */
	public AlertSample alertSample() {
		AlertSample a = cleared.get();
		return a == null ? null : check.line(PREVIEW).map(open -> with(a, open)).orElse(null);
	}

	/** For the card of Run alerts: {@code a} as it would come, so "Blood cleared" with the list while this feature is on. */
	public AlertSample withList(AlertSample a) {
		if (a == null || a.sigil() != Sigil.EYE || !settings.enabled()) return a;
		return check.line(PREVIEW).map(open -> with(a, open)).orElse(a);
	}

	private static AlertSample with(AlertSample a, String open) {
		return new AlertSample(a.sigil(), a.title(), subtitle(ScoreTables.S_PLUS, open), a.colour(), a.severity());
	}

	/**
	 * "For S+: Ice Fill, 4 secrets". A detail: nothing else on the alert says it. Kept short ("Open for" until 180): at GUI
	 * scale 4 it is the widest alert line and runs over the panels either side.
	 */
	static Subtitle subtitle(int threshold, String open) {
		return Subtitle.detail("For " + ScoreTables.tier(threshold) + ": " + open);
	}

	/** The toast with the kinds that are on, also while the feature is off; {@code null} when none is, or the alert says it. */
	public ToastSample toastSample() {
		if (cleared.get() != null) return null;
		return check.line(PREVIEW).map(open -> new ToastSample(Sigil.SEAL, TITLE, open, Theme.WARNING)).orElse(null);
	}

	/** "Still open for S" when S+ is out of reach. */
	private static String title(int threshold) {
		return "Still open for " + ScoreTables.tier(threshold);
	}

	private static String key(MissingPoint.Kind kind) {
		return switch (kind) {
			case PUZZLE -> PUZZLES_KEY;
			case FAILED_PUZZLE -> FAILED_KEY;
			case SECRETS -> SECRETS_KEY;
			case CRYPTS -> CRYPTS_KEY;
		};
	}

	public void onState(DungeonState s) {
		check.onState(s);
	}

	public void onChat(ChatEvent event) {
		DungeonState s = state.get();
		check.onChat(event, s).filter(open -> settings.enabled()).ifPresent(open -> show(RunGoal.of(s).threshold(), open));
	}

	private void show(int threshold, String open) {
		long at = now.getAsLong();
		if (alerts.complete(Sigil.EYE, RunAlerts.BLOOD_CLEARED.title(), subtitle(threshold, open), ALERT_HOLD_MS, at)) return;
		toasts.push(Sigil.SEAL, title(threshold), open, Theme.WARNING, SHOW_MS, at);
	}
}
