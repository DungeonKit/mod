package dev.dungeonkit.feature.weirdos;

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
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.puzzle.weirdos.ThreeWeirdos;
import dev.dungeonkit.core.puzzle.weirdos.ThreeWeirdos.Weirdo;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.NamedEntity;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.Spot;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Three Weirdos": tells you whose chest to open. Reads the NPCs' lines ({@link ThreeWeirdos}), shows a small panel
 * while the puzzle is open (header: the name to pick, rows: each NPC heard, "Correct" or "Wrong") and, when the answer
 * is first known, a centred title "Open Hope's chest" with the info sound. In the world, the right chest gets a
 * {@link WorldHighlight} in the success colour ({@link WeirdoChests} finds it next to the NPC), optionally the wrong
 * chests an outline-only one in the danger colour.
 *
 * <p>Display only: it never clicks a chest or talks to an NPC. Lines count only inside an active run; the puzzle resets
 * on leaving the dungeon and on {@link RunBoundary#newRun}, and ends when Hypixel says it was solved or failed (chat or
 * the tab list's puzzle row).
 */
public final class ThreeWeirdosFeature implements HudElement {
	static final String ALERT_KEY = "alert";
	static final String HIGHLIGHT_KEY = "chest_highlight";
	static final String MARK_WRONG_KEY = "mark_wrong";
	public static final FeatureSpec SPEC = new FeatureSpec("three_weirdos", "Three Weirdos",
			"Shows which NPC's chest has the reward as soon as the right one speaks.", Category.PUZZLES, true,
			List.of(OptionSpec.bool(HIGHLIGHT_KEY, "Chest highlight",
							"Highlights the chest to open in the world once the answer is known.", true),
					OptionSpec.bool(MARK_WRONG_KEY, "Mark wrong chests",
							"Outlines the other NPCs' chests as well, in red (orange in colourblind mode) and without fill.", false),
					OptionSpec.bool(ALERT_KEY, "Answer alert",
							"Alerts when the answer is known, with the chest to open.", true),
					AlertSounds.soundOption("the answer alert"), AlertSounds.volumeOption()));

	/** In the default top-left column ({@link HudStack}); hidden outside the puzzle, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** The tab list's puzzle name. */
	static final String PUZZLE_NAME = "Three Weirdos";
	static final String TITLE = "Weirdos";
	static final String CORRECT = "Correct";
	static final String WRONG = "Wrong";
	static final Subtitle ALERT_SUBTITLE = Subtitle.explaining("The reward is inside");
	/** Nothing runs out while the chests stand there, so it has the soft sound. */
	static final Severity ALERT_SEVERITY = Severity.INFO;
	static final String PREVIEW_ANSWER = "Hope";
	private static final String CORRECT_CB = Theme.verdictPrefix(true, true) + CORRECT;
	private static final String WRONG_CB = Theme.verdictPrefix(false, true) + WRONG;

	/** Sample room for the HUD editor and config screen: Hope has the reward. */
	static final List<Weirdo> PREVIEW = List.of(new Weirdo("Baxter", false), new Weirdo(PREVIEW_ANSWER, true),
			new Weirdo("Ardis", false));

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final Alerts alerts;
	private final SoundOut sound;
	private final LongSupplier now;
	private final UiPrefs prefs;
	private final ThreeWeirdos solver = new ThreeWeirdos();
	private final WeirdoChests chests = new WeirdoChests();
	/** NPCs whose chest the world scan looks for; rebuilt when the solver or "Mark wrong chests" changes. */
	private final List<String> wanted = new ArrayList<>(ThreeWeirdos.MAX);
	private int wantedVersion = -1;
	private boolean wantedMarkWrong;
	/** World highlights as last built; the same list instance until something changes. */
	private List<WorldHighlight> highlights = List.of();
	private int highlightSolverVersion = -1;
	private int highlightChestsVersion = -1;
	private boolean highlightColourblind;
	private boolean highlightMarkWrong;
	private final Panel livePanel;
	private final Panel previewPanel;
	private DungeonState fed;
	private int shownVersion = -1;
	private boolean shownColourblind;
	private boolean previewColourblind;

	/** @param sound where the alert sound goes; {@code null} for silent (tests) */
	public ThreeWeirdosFeature(Config config, Supplier<DungeonState> state, Alerts alerts, SoundOut sound,
			LongSupplier now, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.alerts = alerts;
		this.sound = sound;
		this.now = now;
		this.prefs = prefs;
		this.livePanel = new Panel(textWidth).sigil(Sigil.WEIRDOS).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.WEIRDOS);
		previewColourblind = prefs.colourblind();
		fill(previewPanel, PREVIEW, PREVIEW_ANSWER, previewColourblind);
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

	/**
	 * Every state the tracker publishes: resets between runs and in the boss (no way back), ends the puzzle when the tab list
	 * says it's done.
	 */
	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			solver.reset();
			chests.clear();
			fed = null;
			return;
		}
		if (fed != null && RunBoundary.newRun(fed, s) || s.phase() == RunPhase.BOSS || s.phase() == RunPhase.END) {
			solver.reset();
			chests.clear();
		}
		fed = s;
		for (Puzzle p : s.puzzles()) {
			if (p.name().equals(PUZZLE_NAME) && p.state() != Puzzle.State.PENDING) solver.finish();
		}
	}

	/** Every chat line (plain text); posted after the tracker has seen it, so {@link #state} is current. */
	public void onChatLine(String plain) {
		if (!settings.enabled()) return;
		DungeonState s = state.get();
		if (s == null || !s.inDungeon() || !s.runActive()) return;
		solver.onLine(plain).ifPresent(this::announce);
	}

	private void announce(String name) {
		if (!settings.options().bool(ALERT_KEY)) return;
		alerts.show(Sigil.WEIRDOS, alertTitle(name), ALERT_SUBTITLE, Theme.verdict(true, prefs.colourblind()), ALERT_SEVERITY,
				now.getAsLong());
		AlertSounds.play(settings, sound, ALERT_SEVERITY);
	}

	/** Preview for the config screen: the answer alert for the sample room (Hope), {@code null} while it is off. */
	public AlertSample alertSample() {
		if (!settings.options().bool(ALERT_KEY)) return null;
		return new AlertSample(Sigil.WEIRDOS, alertTitle(PREVIEW_ANSWER), ALERT_SUBTITLE, Theme.verdict(true, prefs.colourblind()),
				ALERT_SEVERITY);
	}

	/** "Open Hope's chest": what to do is the part to read at a glance; the sigil says which puzzle. */
	static String alertTitle(String name) {
		return "Open " + name + "'s chest";
	}

	/** Whether the chest highlight should show now: on, in the dungeon, the puzzle open and its answer known. */
	private boolean highlightLive() {
		if (!settings.enabled() || !settings.options().bool(HIGHLIGHT_KEY)) return false;
		DungeonState s = state.get();
		return s != null && s.inDungeon() && solver.active() && solver.answer().isPresent();
	}

	/** The NPCs to find chests for: the answer, plus every other NPC heard when "Mark wrong chests" is on. */
	private List<String> wanted() {
		boolean markWrong = settings.options().bool(MARK_WRONG_KEY);
		if (solver.version() != wantedVersion || markWrong != wantedMarkWrong) {
			wantedVersion = solver.version();
			wantedMarkWrong = markWrong;
			wanted.clear();
			for (Weirdo w : solver.weirdos()) if (w.correct() || markWrong) wanted.add(w.name());
		}
		return wanted;
	}

	/**
	 * Every client tick: whether the world should be scanned for chests now (the highlight is live and a wanted chest
	 * is still missing, at most once every {@link WeirdoChests#RESCAN_TICKS}). Cheap: no allocation when false.
	 */
	public boolean scanDue(long tick) {
		return highlightLive() && chests.due(tick, wanted());
	}

	/** The result of a scan: named entities near the player and the world's chests. */
	public void scan(long tick, List<NamedEntity> nearby, WeirdoChests.ChestTest world) {
		chests.scan(tick, solver.answer().orElse(null), wanted(), nearby, world);
	}

	/**
	 * Boxes to draw in the world this frame: the right chest filled in the success colour, wrong chests (option)
	 * outline-only in the danger colour. Empty while the highlight isn't live. The same list instance comes back until
	 * something changes, so the renderer can cache what it builds from it.
	 */
	public List<WorldHighlight> highlights() {
		if (!highlightLive()) {
			if (!highlights.isEmpty()) highlights = List.of();
			highlightSolverVersion = -1;
			return highlights;
		}
		boolean cb = prefs.colourblind();
		boolean markWrong = settings.options().bool(MARK_WRONG_KEY);
		if (solver.version() != highlightSolverVersion || chests.version() != highlightChestsVersion
				|| cb != highlightColourblind || markWrong != highlightMarkWrong) {
			highlightSolverVersion = solver.version();
			highlightChestsVersion = chests.version();
			highlightColourblind = cb;
			highlightMarkWrong = markWrong;
			highlights = build(cb, markWrong);
		}
		return highlights;
	}

	private List<WorldHighlight> build(boolean colourblind, boolean markWrong) {
		List<WorldHighlight> out = new ArrayList<>(ThreeWeirdos.MAX);
		for (Weirdo w : solver.weirdos()) {
			if (!w.correct() && !markWrong) continue;
			Optional<Spot> at = chests.spot(w.name());
			if (at.isEmpty()) continue;
			Spot s = at.get();
			out.add(WorldHighlight.chest(s.x(), s.y(), s.z(), Theme.verdict(w.correct(), colourblind), w.correct()));
		}
		return List.copyOf(out);
	}

	/** In its room, and there is no way back to that from the boss. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public String turn() {
		return PUZZLE_ROOM;
	}

	@Override
	public Panel preview() {
		boolean cb = prefs.colourblind();
		if (cb != previewColourblind) {
			previewColourblind = cb;
			previewPanel.resetWidth();
			fill(previewPanel, PREVIEW, PREVIEW_ANSWER, cb);
		}
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		DungeonState s = state.get();
		if (s == null || !s.inDungeon() || !solver.active()) {
			if (shownVersion != -1) {
				shownVersion = -1;
				livePanel.resetWidth(); // the next room starts narrow again
			}
			return null;
		}
		livePanel.now(now.getAsLong());
		boolean cb = prefs.colourblind();
		if (solver.version() != shownVersion || cb != shownColourblind) {
			shownVersion = solver.version();
			shownColourblind = cb;
			fill(livePanel, solver.weirdos(), solver.answer().orElse(null), cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Weirdos" + the answer's name in the success colour (muted "—" until known); one row per NPC heard. Once
	 * the answer is known every other NPC is wrong, so their names dim.
	 */
	static void fill(Panel p, List<Weirdo> weirdos, String answer, boolean colourblind) {
		p.clearRows();
		if (answer == null) p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
		else p.header(TITLE, answer, Theme.verdict(true, colourblind));
		for (Weirdo w : weirdos) {
			Panel.Row row = p.row(w.name(), null);
			if (w.correct()) {
				row.value(colourblind ? CORRECT_CB : CORRECT).valueColour(Theme.verdict(true, colourblind));
			} else {
				row.value(colourblind ? WRONG_CB : WRONG).valueColour(Theme.verdict(false, colourblind))
						.labelColour(Theme.TEXT_MUTED);
			}
		}
	}
}
