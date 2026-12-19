package dev.dungeonkit.feature.crystals;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.SoundOut;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.boss.CrystalTracker;
import dev.dungeonkit.core.boss.CrystalTracker.Crystal;
import dev.dungeonkit.core.boss.CrystalTracker.Signal;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.party.PartyRoster;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Maxor crystals": a small panel during Maxor's phase on floor 7 with the Energy Crystals in place ("1/2") and one row
 * per crystal taken, with its carrier's class dot. Warns once when a crystal is carried for ten seconds, and says when
 * both are placed and the laser is ready. The logic is {@link CrystalTracker}.
 *
 * <p>The tracker is fed while the feature is off too, so switching it on mid-phase shows the right count and replays no
 * alert.
 */
public final class MaxorCrystalsFeature implements HudElement {
	static final String NOT_PLACED_KEY = "not_placed_alert";
	static final String LASER_READY_KEY = "laser_ready_alert";
	public static final FeatureSpec SPEC = FeatureSpec.of("maxor_crystals", "Maxor crystals",
			"Shows how many Energy Crystals are placed in Maxor's phase (F7 and M7), and who has them.", Category.BOSS, true,
			OptionSpec.bool(NOT_PLACED_KEY, "Not placed alert",
					"Alerts when someone has carried a crystal for 10 seconds without placing it.", true),
			OptionSpec.bool(LASER_READY_KEY, "Laser ready alert", "Alerts when both crystals are placed.", true),
			AlertSounds.soundOption("each alert"), AlertSounds.volumeOption());

	/** In the default top-left column ({@link HudStack}); hidden outside the phase, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.BOSS);

	static final String TITLE = "Crystals";
	/** Row label when nobody can be named. */
	static final String NOBODY = "Crystal";
	static final String PLACED = "Placed";
	static final String CARRYING = "Carrying";
	static final String LATE = "Late";
	private static final String PLACED_CB = Theme.verdictPrefix(true, true) + PLACED;
	private static final String[] COUNTS = {"0/2", "1/2", "2/2"};
	private static final String READY_TITLE = "Laser ready";
	private static final Subtitle READY_SUBTITLE = Subtitle.explaining("Both crystals are placed");
	private static final String LATE_TITLE = "Crystal not placed";
	private static final String BOTH_LATE_TITLE = "Crystals not placed";

	/** Sample for the HUD editor and config screen: one crystal in place, the other on its way. Both players are alive in the sample run's boss. */
	static final List<Crystal> PREVIEW = List.of(new Crystal("Steve", true, false), new Crystal("Alex", false, false));
	private static final List<PartyMember> PREVIEW_PARTY = List.of(
			new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.empty(), false),
			new PartyMember("Alex", Optional.of(DungeonClass.HEALER), OptionalInt.empty(), false));

	private final FeatureSettings settings;
	private final Supplier<String> localPlayer;
	private final Alerts alerts;
	private final SoundOut sound;
	private final LongSupplier now;
	private final UiPrefs prefs;
	private final CrystalTracker tracker;
	private final PartyRoster roster = new PartyRoster();
	private final Panel livePanel;
	private final Panel previewPanel;
	private DungeonState fed;
	private boolean shown;
	private int shownVersion;
	private List<PartyMember> shownParty;
	private boolean shownColourblind;
	private boolean previewColourblind;

	/**
	 * @param localPlayer the player's own username
	 * @param sound where alert sounds go; {@code null} for silent (tests)
	 */
	public MaxorCrystalsFeature(Config config, Supplier<String> localPlayer, Alerts alerts, SoundOut sound,
			LongSupplier now, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.localPlayer = localPlayer;
		this.alerts = alerts;
		this.sound = sound;
		this.now = now;
		this.prefs = prefs;
		this.tracker = new CrystalTracker(localPlayer);
		this.livePanel = new Panel(textWidth).sigil(Sigil.CRYSTAL).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.CRYSTAL);
		previewColourblind = prefs.colourblind();
		fill(previewPanel, PREVIEW, true, 1, PREVIEW_PARTY, previewColourblind);
	}

	@Override
	public String id() {
		return SPEC.id();
	}

	@Override
	public String name() {
		return SPEC.name();
	}

	@Override
	public HudPosition defaultPosition() {
		return DEFAULT_POSITION;
	}

	@Override
	public boolean enabled() {
		return settings.enabled();
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		tracker.onState(s);
		if (s == null || !s.inDungeon()) {
			roster.reset();
			fed = null;
			return;
		}
		if (fed != null && RunBoundary.newRun(fed, s)) roster.reset();
		fed = s;
		roster.update(s.party());
	}

	/** Every parsed chat event. */
	public void onChat(ChatEvent event) {
		tracker.onChat(event, now.getAsLong()).ifPresent(this::announce);
	}

	/** Every client tick: a crystal can become late without a chat line. */
	public void onTick() {
		if (tracker.active()) tracker.tick(now.getAsLong()).ifPresent(this::announce);
	}

	private void announce(Signal signal) {
		if (!settings.enabled()) return;
		switch (signal.kind()) {
			case NOT_PLACED -> {
				if (settings.options().bool(NOT_PLACED_KEY)) {
					showLate(signal.player());
				}
			}
			case LASER_READY -> {
				if (settings.options().bool(LASER_READY_KEY)) {
					show(Sigil.LASER, READY_TITLE, READY_SUBTITLE, Theme.verdict(true, prefs.colourblind()), Severity.INFO);
				}
			}
		}
	}

	/** One alert for everyone who is late: the second one would replace the first while it is being read. */
	private void showLate(String player) {
		List<Crystal> crystals = tracker.crystals();
		boolean both = crystals.size() == CrystalTracker.CRYSTALS && crystals.stream().allMatch(Crystal::late);
		if (both) {
			show(Sigil.CRYSTAL, BOTH_LATE_TITLE, bothLateSubtitle(crystals.get(0).player(), crystals.get(1).player()), Theme.WARNING,
					Severity.WARNING);
		} else {
			show(Sigil.CRYSTAL, LATE_TITLE, lateSubtitle(player), Theme.WARNING, Severity.WARNING);
		}
	}

	private void show(Sigil sigil, String title, Subtitle subtitle, int colour, Severity severity) {
		alerts.show(sigil, title, subtitle, colour, severity, now.getAsLong());
		AlertSounds.play(settings, sound, severity);
	}

	private Subtitle lateSubtitle(String player) {
		if (player == null) return Subtitle.explaining("One is still being carried");
		return Subtitle.detail(player.equals(localPlayer.get()) ? "You are still carrying it" : player + " is still carrying it");
	}

	/** Both crystals are late, so neither is placed and both carriers are known. You come first. */
	private Subtitle bothLateSubtitle(String first, String second) {
		String you = localPlayer.get();
		if (first.equals(you)) first = "You";
		else if (second.equals(you)) {
			second = first;
			first = "You";
		}
		return Subtitle.detail(first + " and " + second + " are still carrying them");
	}

	/** Preview for the config screen ({@link AlertPreview}). The late one is the carrier on the panel above it. */
	public AlertSample alertSample(String option) {
		if (AlertPreview.shows(settings.options(), LASER_READY_KEY, option)) {
			return new AlertSample(Sigil.LASER, READY_TITLE, READY_SUBTITLE, Theme.verdict(true, prefs.colourblind()), Severity.INFO);
		}
		if (!AlertPreview.shows(settings.options(), NOT_PLACED_KEY, option)) return null;
		return new AlertSample(Sigil.CRYSTAL, LATE_TITLE, lateSubtitle(PREVIEW.get(1).player()), Theme.WARNING, Severity.WARNING);
	}

	/** Maxor's phase. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public String turn() {
		return BOSS_PHASE;
	}

	@Override
	public Panel preview() {
		boolean cb = prefs.colourblind();
		if (cb != previewColourblind) {
			previewColourblind = cb;
			previewPanel.resetWidth();
			fill(previewPanel, PREVIEW, true, 1, PREVIEW_PARTY, cb);
		}
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		if (!tracker.active()) {
			if (shown) {
				shown = false;
				livePanel.resetWidth();
			}
			return null;
		}
		livePanel.now(now.getAsLong());
		boolean cb = prefs.colourblind();
		List<PartyMember> party = roster.party();
		if (!shown || tracker.version() != shownVersion || party != shownParty || cb != shownColourblind) {
			shown = true;
			shownVersion = tracker.version();
			shownParty = party;
			shownColourblind = cb;
			fill(livePanel, tracker.crystals(), tracker.countKnown(), tracker.placed(), party, cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Crystals 1/2" (muted "—" while the count is unknown), then one row per crystal taken. As wide as the
	 * longest name in the party needs from the start, so a pickup doesn't move anything.
	 */
	private static void fill(Panel p, List<Crystal> crystals, boolean countKnown, int placed, List<PartyMember> party,
			boolean colourblind) {
		p.clearRows();
		if (!countKnown) p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
		else p.header(TITLE, COUNTS[placed],
				placed == CrystalTracker.CRYSTALS ? Theme.verdict(true, colourblind) : Theme.TEXT_PRIMARY);
		String widest = colourblind ? PLACED_CB : CARRYING;
		if (party.isEmpty()) p.reserveDotted(NOBODY, widest);
		for (PartyMember m : party) p.reserveDotted(m.name(), widest);
		for (Crystal c : crystals) {
			Panel.Row row = p.row(c.player() == null ? NOBODY : c.player(), CARRYING).reserve(widest)
					.dot(Theme.classColour(classOf(c.player(), party)));
			if (c.placed()) row.value(colourblind ? PLACED_CB : PLACED).valueColour(Theme.verdict(true, colourblind));
			else if (c.late()) row.value(LATE).valueColour(Theme.WARNING);
		}
	}

	private static DungeonClass classOf(String player, List<PartyMember> party) {
		for (PartyMember m : party) if (m.name().equals(player)) return m.dungeonClass().orElse(null);
		return null;
	}
}
