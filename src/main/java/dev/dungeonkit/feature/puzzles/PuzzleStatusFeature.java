package dev.dungeonkit.feature.puzzles;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.puzzle.PuzzleStatus;
import dev.dungeonkit.core.sample.SampleRun;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import dev.dungeonkit.ui.hud.PreviewPanels;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Puzzle status": one row per puzzle of the run with the tab list's own symbol for how it stands ({@link PuzzleStatus}).
 * The header counts the solved ones, or says what the failed ones cost once there are any.
 *
 * <p>Off by default: it is up all through clearing, and at GUI scale 4 the default column has room for one panel besides
 * the run info ones, which the puzzle solvers, Room secrets and Mobs take in turn.
 */
public final class PuzzleStatusFeature implements HudElement {
	public static final FeatureSpec SPEC = FeatureSpec.of("puzzle_status", "Puzzle status",
			"Shows which puzzles of the run are open, done or failed, and the points lost.", Category.PUZZLES, false);

	/**
	 * In the default top-left column ({@link HudStack}). Registered before the panels that come and go from room to room,
	 * so that they don't move it.
	 */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	static final String TITLE = "Puzzles";
	static final String SOLVED = "✔";
	static final String FAILED = "✖";
	static final String OPEN = "✦";
	static final String NOT_FOUND = " not found";
	static final String NOT_LISTED = " not listed";

	/** Sample for the config screen and the editor's view of all panels: one of each, with the longest name there is. */
	static final PuzzleStatus PREVIEW = new PuzzleStatus(List.of(new Puzzle("Three Weirdos", Puzzle.State.SOLVED),
			new Puzzle("Quiz", Puzzle.State.FAILED), new Puzzle("Higher Or Lower", Puzzle.State.PENDING)), 1, 0, 1, 10);

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final UiPrefs prefs;
	private final LongSupplier now;
	private final Panel livePanel;
	private final Panel previewPanel;
	/** The sample run's puzzles, for the scene: beside Score, which counts them, a failed one would be wrong. */
	private final PreviewPanels scenePreviews;
	private boolean previewColourblind;
	/** The state {@link #status} was read from: it changes every second, the puzzles rarely. */
	private DungeonState read;
	/** {@code null} while there is nothing to show. */
	private PuzzleStatus status;
	/** What the live panel says now. */
	private PuzzleStatus shown;
	private boolean shownColourblind;

	public PuzzleStatusFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs, LongSupplier now) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.prefs = prefs;
		this.now = now;
		this.livePanel = new Panel(textWidth).sigil(Sigil.CHECKLIST).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.CHECKLIST);
		previewColourblind = prefs.colourblind();
		fill(previewPanel, PREVIEW, previewColourblind);
		this.scenePreviews = new PreviewPanels(() -> new Panel(textWidth).sigil(Sigil.CHECKLIST), () -> prefs.colourblind() ? 1 : 0,
				(p, at) -> PuzzleStatus.of(SampleRun.state(at)).ifPresent(s -> fill(p, s, prefs.colourblind())));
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

	/** {@link PuzzleStatus#of} is empty in every other phase. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public Panel preview() {
		boolean cb = prefs.colourblind();
		if (cb != previewColourblind) {
			previewColourblind = cb;
			fill(previewPanel, PREVIEW, cb);
		}
		return previewPanel.layout();
	}

	@Override
	public Panel preview(HudScene scene) {
		return scene == HudScene.CLEARING ? scenePreviews.at(scene.moment()) : preview();
	}

	@Override
	public Panel live() {
		DungeonState s = state.get();
		if (s != read) {
			read = s;
			status = PuzzleStatus.of(s).orElse(null);
		}
		if (status == null) {
			if (shown != null) {
				shown = null;
				livePanel.resetWidth(); // the next run starts narrow again
			}
			return null;
		}
		livePanel.now(now.getAsLong());
		boolean cb = prefs.colourblind();
		if (!status.equals(shown) || cb != shownColourblind) {
			shown = status;
			shownColourblind = cb;
			fill(livePanel, status, cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Puzzles" with "1/3" solved, or "-10" in danger once one has failed; muted "—" and no rows while nothing is
	 * known. Solved rows dim, so the open ones stand out. The symbols differ in shape, so colourblind mode changes only
	 * their colours.
	 */
	private static void fill(Panel p, PuzzleStatus s, boolean colourblind) {
		p.clearRows();
		if (!s.known()) {
			p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
			return;
		}
		if (s.cost() > 0) p.header(TITLE, "-" + s.cost(), Theme.verdict(false, colourblind));
		else p.header(TITLE, s.solved() + "/" + s.total(), Theme.TEXT_PRIMARY);
		for (Puzzle puzzle : s.named()) {
			switch (puzzle.state()) {
				case SOLVED -> p.row(puzzle.name(), SOLVED).valueColour(Theme.verdict(true, colourblind))
						.labelColour(Theme.TEXT_MUTED);
				case FAILED -> p.row(puzzle.name(), FAILED).valueColour(Theme.verdict(false, colourblind));
				case PENDING -> p.row(puzzle.name(), OPEN);
			}
		}
		if (s.notFound() > 0) p.row(s.notFound() + NOT_FOUND, OPEN);
		if (s.notListed() > 0) p.row(s.notListed() + NOT_LISTED, null);
	}
}
