package dev.dungeonkit.feature.blaze;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.puzzle.blaze.BlazeName;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Blaze;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Order;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLabel;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Higher or Lower": the blazes must die in health order. The {@code mc} layer reads each blaze's name tag
 * ({@link BlazeName}); {@link HigherOrLower} learns the order from the first kill and names the next blaze and the one
 * after. A panel shows the order, kills so far and both blazes' health; in the room the next blaze gets a filled box
 * and the one after an outline. Until the order is known, both ends (lowest, highest) are outlined in the neutral
 * colour: a choice the player makes, never a guess.
 *
 * <p>Display only: it never aims at or attacks a blaze. Shown only in a dungeon while the tab list lists the puzzle as
 * open and blazes are in sight. Each blaze is labelled with its place in the order ({@link #labels()}).
 */
public final class HigherOrLowerFeature implements HudElement {
	static final String HIGHLIGHT_KEY = "blaze_highlight";
	static final String NUMBERS_KEY = "blaze_numbers";
	public static final FeatureSpec SPEC = new FeatureSpec("higher_or_lower", "Higher or Lower",
			"Shows which blaze to kill next and the one after, learning the order from the first kill.",
			Category.PUZZLES, true,
			List.of(OptionSpec.bool(HIGHLIGHT_KEY, "Blaze highlight",
					"Highlights the next blaze and outlines the one after it.", true),
					OptionSpec.bool(NUMBERS_KEY, "Numbers over blazes",
							"Labels every blaze with its place in the kill order; Lowest and Highest until the order is known.",
							true)));

	/** In the default top-left column ({@link HudStack}); hidden outside the room, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** The tab list's puzzle name (other dungeon mods); compared ignoring case. */
	static final String PUZZLE_NAME = "Higher Or Lower";
	static final String TITLE = "Blaze";
	static final String ORDER = "Order";
	/** Short enough that the panel fits the middle of the default layout at GUI scale 4, also in colourblind mode. */
	static final String LOWEST_FIRST = "Low first";
	static final String HIGHEST_FIRST = "High first";
	static final String OUT_OF_ORDER = "Broken";
	static final String NEXT = "Next";
	static final String THEN = "Then";
	static final String LOWEST = "Lowest";
	static final String HIGHEST = "Highest";
	private static final String OUT_OF_ORDER_CB = Theme.verdictPrefix(false, true) + OUT_OF_ORDER;
	/** The widest health the panel keeps room for from the start; a longer one widens it. */
	private static final String WIDE_HEALTH = "99,999";

	/** Preview room: ten blazes, the three lowest already killed. */
	static final long[] PREVIEW_HEALTH = {1_840, 320, 2_560, 760, 1_100, 2_210, 540, 1_470, 2_900, 980};
	static final int PREVIEW_KILLS = 3;

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final UiPrefs prefs;
	private final HigherOrLower tracker = new HigherOrLower();
	private final Panel livePanel;
	private final Panel previewPanel;
	private final HigherOrLower previewTracker = previewRoom();
	private boolean previewColourblind;

	private boolean puzzleOpen;
	private long lastScan = Long.MIN_VALUE;
	private int shownVersion = -1;
	private boolean shownColourblind;
	private List<WorldHighlight> highlights = List.of();
	private int highlightVersion = -1;
	private boolean highlightColourblind;
	private List<WorldLabel> labels = List.of();
	private int labelVersion = -1;
	private boolean labelColourblind;

	public HigherOrLowerFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.prefs = prefs;
		this.livePanel = new Panel(textWidth).sigil(Sigil.BLAZE);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.BLAZE);
		previewColourblind = prefs.colourblind();
		fill(previewPanel, previewTracker, previewColourblind);
	}

	/** The preview's room, played through the real tracker: all ten seen, then the three lowest die. */
	static HigherOrLower previewRoom() {
		HigherOrLower h = new HigherOrLower();
		List<Blaze> room = new ArrayList<>();
		for (int i = 0; i < PREVIEW_HEALTH.length; i++) room.add(new Blaze(i + 1, PREVIEW_HEALTH[i], i, 0, 0));
		h.scan(0, 0, 0, room);
		room.sort((a, b) -> Long.compare(a.health(), b.health()));
		h.scan(0, 0, 0, room.subList(PREVIEW_KILLS, room.size()));
		return h;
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
	 * Every state the tracker publishes: the puzzle is open while its tab row is pending and the run is clearing (an
	 * unsolved puzzle stays pending all through the boss); leaving forgets the room.
	 */
	public void onState(DungeonState s) {
		boolean open = false;
		if (s != null && s.inDungeon() && s.phase() != RunPhase.BOSS && s.phase() != RunPhase.END) {
			for (Puzzle p : s.puzzles()) {
				if (p.name().equalsIgnoreCase(PUZZLE_NAME) && p.state() == Puzzle.State.PENDING) open = true;
			}
		}
		puzzleOpen = open;
		if (!open) {
			tracker.reset();
			lastScan = Long.MIN_VALUE;
		}
	}

	/** Whether to look for blazes now: on, puzzle open, at most every {@link HigherOrLower#RESCAN_TICKS}. */
	public boolean scanDue(long tick) {
		return settings.enabled() && puzzleOpen && inDungeon()
				&& (lastScan == Long.MIN_VALUE || tick - lastScan >= HigherOrLower.RESCAN_TICKS || tick < lastScan);
	}

	/** The result of a look: the player's position and every blaze in sight (an empty list when there are none). */
	public void scan(long tick, double px, double py, double pz, List<Blaze> blazes) {
		lastScan = tick;
		tracker.scan(px, py, pz, blazes);
	}

	private boolean inDungeon() {
		DungeonState s = state.get();
		return s != null && s.inDungeon();
	}

	private boolean showing() {
		return puzzleOpen && tracker.present() > 0 && inDungeon();
	}

	/**
	 * Boxes to draw: the next blaze filled and the one after outlined, in the success colour; while the order is
	 * unknown, the lowest and highest outlined in {@link Theme#INFO}. The same list comes back until something changes.
	 */
	public List<WorldHighlight> highlights() {
		if (!settings.enabled() || !settings.options().bool(HIGHLIGHT_KEY) || !showing()) {
			if (!highlights.isEmpty()) highlights = List.of();
			highlightVersion = -1;
			return highlights;
		}
		boolean cb = prefs.colourblind();
		if (tracker.version() != highlightVersion || cb != highlightColourblind) {
			highlightVersion = tracker.version();
			highlightColourblind = cb;
			highlights = boxes(tracker, cb);
		}
		return highlights;
	}

	static List<WorldHighlight> boxes(HigherOrLower h, boolean colourblind) {
		List<WorldHighlight> out = new ArrayList<>(2);
		if (h.order().isPresent()) {
			int colour = Theme.verdict(true, colourblind);
			if (h.next() != null) out.add(box(h.next(), colour, true));
			if (h.then() != null) out.add(box(h.then(), colour, false));
		} else {
			if (h.lowest() != null) out.add(box(h.lowest(), Theme.INFO, false));
			if (h.highest() != null && h.highest() != h.lowest()) out.add(box(h.highest(), Theme.INFO, false));
		}
		return List.copyOf(out);
	}

	/**
	 * Labels over the blazes: once the order is known, every living blaze gets its place ("1" over the next one, in
	 * the success colour; the rest in {@link Theme#TEXT_PRIMARY}). Until then only the two ends, "Lowest" and
	 * "Highest" in {@link Theme#INFO}, matching the panel rows and the outlined boxes: numbering a guessed order
	 * would invite the wrong kill. The same list comes back until something changes.
	 */
	public List<WorldLabel> labels() {
		if (!settings.enabled() || !settings.options().bool(NUMBERS_KEY) || !showing()) {
			if (!labels.isEmpty()) labels = List.of();
			labelVersion = -1;
			return labels;
		}
		boolean cb = prefs.colourblind();
		if (tracker.version() != labelVersion || cb != labelColourblind) {
			labelVersion = tracker.version();
			labelColourblind = cb;
			labels = labels(tracker, cb);
		}
		return labels;
	}

	/** Place numbers "1".."10" are reused; a room has at most a handful of blazes. */
	private static final String[] PLACES = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10"};

	static String place(int i) {
		return i < PLACES.length ? PLACES[i] : Integer.toString(i + 1);
	}

	static List<WorldLabel> labels(HigherOrLower h, boolean colourblind) {
		List<WorldLabel> out = new ArrayList<>();
		if (h.order().isPresent()) {
			List<Blaze> order = h.inOrder();
			for (int i = 0; i < order.size(); i++) {
				out.add(label(order.get(i), place(i), i == 0 ? Theme.verdict(true, colourblind) : Theme.TEXT_PRIMARY));
			}
		} else {
			if (h.lowest() != null) out.add(label(h.lowest(), LOWEST, Theme.INFO));
			if (h.highest() != null && h.highest() != h.lowest()) out.add(label(h.highest(), HIGHEST, Theme.INFO));
		}
		return List.copyOf(out);
	}

	private static WorldLabel label(Blaze b, String text, int colour) {
		return WorldLabel.overMob(text, b.x(), b.y(), b.z(), WorldHighlight.BLAZE_HEIGHT, colour);
	}

	private static WorldHighlight box(Blaze b, int colour, boolean filled) {
		return WorldHighlight.mob(b.x(), b.y(), b.z(), WorldHighlight.BLAZE_WIDTH, WorldHighlight.BLAZE_HEIGHT, colour,
				filled);
	}

	/** While blazes are in sight. */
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
			fill(previewPanel, previewTracker, cb);
		}
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		if (!settings.enabled() || !showing()) {
			if (shownVersion != -1) {
				shownVersion = -1;
				livePanel.resetWidth(); // the next room starts narrow again
			}
			return null;
		}
		boolean cb = prefs.colourblind();
		if (tracker.version() != shownVersion || cb != shownColourblind) {
			shownVersion = tracker.version();
			shownColourblind = cb;
			fill(livePanel, tracker, cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Blaze" + kills "3/10"; row "Order" (Low first / High first, muted "—" until the first kill, "Broken" in
	 * danger after a wrong kill); then "Next" (success) and "Then" with their health, or, while the order is unknown,
	 * "Lowest" and "Highest". Room for the widest of these is kept from the start, so the panel never widens in a room.
	 */
	static void fill(Panel p, HigherOrLower h, boolean colourblind) {
		p.clearRows();
		p.reserve(ORDER, null, LOWEST_FIRST).reserve(ORDER, null, HIGHEST_FIRST)
				.reserve(ORDER, null, colourblind ? OUT_OF_ORDER_CB : OUT_OF_ORDER)
				.reserve(NEXT, null, Theme.verdictPrefix(true, colourblind) + WIDE_HEALTH)
				.reserve(THEN, null, WIDE_HEALTH).reserve(LOWEST, null, WIDE_HEALTH).reserve(HIGHEST, null, WIDE_HEALTH);
		p.header(TITLE, h.killed() + "/" + h.total(), Theme.TEXT_PRIMARY);
		Panel.Row order = p.row(ORDER, null);
		if (h.outOfOrder()) {
			order.value(colourblind ? OUT_OF_ORDER_CB : OUT_OF_ORDER).valueColour(Theme.verdict(false, colourblind));
		} else if (h.order().isPresent()) {
			order.value(h.order().get() == Order.LOWEST_FIRST ? LOWEST_FIRST : HIGHEST_FIRST);
		}
		if (h.order().isPresent()) {
			Blaze next = h.next();
			Panel.Row r = p.row(NEXT, null);
			if (next != null) {
				r.value(Theme.verdictPrefix(true, colourblind) + BlazeName.format(next.health()))
						.valueColour(Theme.verdict(true, colourblind));
			}
			p.row(THEN, health(h.then()));
		} else {
			p.row(LOWEST, health(h.lowest()));
			p.row(HIGHEST, health(h.highest()));
		}
	}

	private static String health(Blaze b) {
		return b == null ? null : BlazeName.format(b.health());
	}
}
