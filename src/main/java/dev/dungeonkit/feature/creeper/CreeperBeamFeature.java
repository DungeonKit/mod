package dev.dungeonkit.feature.creeper;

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
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Pair;
import dev.dungeonkit.core.puzzle.creeper.CreeperRoom;
import dev.dungeonkit.core.puzzle.creeper.CreeperRoom.Numbered;
import dev.dungeonkit.core.puzzle.creeper.CreeperRoom.Spot;
import dev.dungeonkit.core.puzzle.creeper.LanternScan;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLabel;
import dev.dungeonkit.ui.WorldLine;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Creeper Beams": shows which lanterns belong together. The {@code mc} layer finds the creeper and the lanterns
 * around it; {@link CreeperRoom} pairs them ({@link CreeperBeam}: the beam between two lanterns passes through the
 * creeper) and numbers each pair for the whole room. Each open pair gets both lanterns outlined in its series colour, a
 * line between them, and its number on both lanterns, so a pair never rests on colour alone. A small panel counts
 * pairs done and names the pair closest to the player.
 *
 * <p>Display only: it never aims or clicks. Shown only in a dungeon while the tab list lists the puzzle as open and
 * the creeper is in range ({@link CreeperBeam#SEARCH_RADIUS}): the tab row is pending from the moment the room is found
 * until it is solved, and a panel of dashes all over the dungeon would say nothing.
 */
public final class CreeperBeamFeature implements HudElement {
	static final String LINES_KEY = "pair_lines";
	static final String NUMBERS_KEY = "pair_numbers";
	public static final FeatureSpec SPEC = new FeatureSpec("creeper_beams", "Creeper Beams",
			"Outlines the lanterns that belong together, one colour and number per pair.", Category.PUZZLES, true,
			List.of(OptionSpec.bool(LINES_KEY, "Beam lines", "Draws a line between the two lanterns of each pair.",
					true),
					OptionSpec.bool(NUMBERS_KEY, "Pair numbers",
							"Shows each pair's number on its lanterns. Always on in colourblind mode.", true)));

	/** In the default top-left column ({@link HudStack}); hidden outside the puzzle, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** The tab list's puzzle name (other dungeon mods). */
	static final String PUZZLE_NAME = "Creeper Beams";
	static final String TITLE = "Creeper";
	static final String NEAREST = "Nearest";
	static final String LEFT = "Left";
	static final String NONE_LEFT = "None";
	/**
	 * Labels sit on the beam, this far from the lantern's centre along the axis the beam leaves the block by: always 0.4
	 * in front of that face, however slanted the beam.
	 */
	static final double LABEL_OUT = 0.9;

	private static final String[] PAIR_NAMES = new String[17];
	private static final String[] NUMBER_TEXT = new String[17];

	static {
		for (int i = 1; i < PAIR_NAMES.length; i++) {
			PAIR_NAMES[i] = "Pair " + i;
			NUMBER_TEXT[i] = Integer.toString(i);
		}
	}

	static String pairName(int n) {
		return n > 0 && n < PAIR_NAMES.length ? PAIR_NAMES[n] : "Pair " + n;
	}

	static String number(int n) {
		return n > 0 && n < NUMBER_TEXT.length ? NUMBER_TEXT[n] : Integer.toString(n);
	}

	/** Preview: four pairs, two done, pair 3 nearest. */
	static final int PREVIEW_TOTAL = 4;
	static final int PREVIEW_SOLVED = 2;
	static final int PREVIEW_NEAREST = 3;

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final UiPrefs prefs;
	private final LongSupplier now;
	private final Panel livePanel;
	private final Panel previewPanel;
	private final CreeperRoom room = new CreeperRoom();
	private final LanternScan lanternScan = new LanternScan();

	private boolean puzzleOpen;
	private int nearest; // number of the nearest open pair, 0 = none
	private int version;
	private long lastScan = Long.MIN_VALUE;
	private int shownVersion = -1;
	private List<WorldHighlight> highlights = List.of();
	private int highlightVersion = -1;
	private List<WorldLine> lines = List.of();
	private int lineVersion = -1;
	private List<WorldLabel> labels = List.of();
	private int labelVersion = -1;

	public CreeperBeamFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs) {
		this(config, state, textWidth, prefs, null);
	}

	/** @param now frame clock in milliseconds: the header's pairs-done count counts (docs/DESIGN.md "Motion"); null = jump */
	public CreeperBeamFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs, LongSupplier now) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.prefs = prefs;
		this.now = now;
		this.livePanel = new Panel(textWidth).sigil(Sigil.CREEPER);
		if (now != null) livePanel.motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.CREEPER);
		fill(previewPanel, true, PREVIEW_SOLVED, PREVIEW_TOTAL, PREVIEW_NEAREST);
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
	 * Every state the tracker publishes: open while the tab row is pending. Solving or failing the puzzle, the boss (no way
	 * back, though the row stays pending) and leaving the dungeon forget the room; a row that is merely missing (a tab list
	 * read halfway through an update) hides it.
	 */
	public void onState(DungeonState s) {
		boolean open = false, over = true;
		if (s != null && s.inDungeon() && s.phase() != RunPhase.BOSS && s.phase() != RunPhase.END) {
			over = false;
			for (Puzzle p : s.puzzles()) {
				if (!p.name().equals(PUZZLE_NAME)) continue;
				open = p.state() == Puzzle.State.PENDING;
				over = !open;
			}
		}
		if (over) {
			room.reset();
			lanternScan.forget();
			nearest = 0;
			lastScan = Long.MIN_VALUE;
			if (puzzleOpen) version++;
		}
		puzzleOpen = open;
	}

	/** Whether to scan now: on, puzzle open, at most every {@link CreeperBeam#RESCAN_TICKS}. */
	public boolean scanDue(long tick) {
		return settings.enabled() && puzzleOpen && inDungeon()
				&& (lastScan == Long.MIN_VALUE || tick - lastScan >= CreeperBeam.RESCAN_TICKS || tick < lastScan);
	}

	/**
	 * A scan's result: the player at px, py, pz; the creeper's feet at cx, cy, cz when {@code creeper} (else ignored)
	 * and the lantern blocks around it.
	 */
	public void scan(long tick, double px, double py, double pz, boolean creeper, double cx, double cy, double cz,
			Collection<Lantern> lanterns) {
		lastScan = tick;
		if (!creeper) lanternScan.forget(); // blocks may have changed by the time it is back in range
		boolean changed = room.update(lanterns, creeper, cx, cy, cz);
		OptionalInt i = room.nearest(px, py, pz);
		int n = i.isPresent() ? room.open().get(i.getAsInt()).number() : 0;
		if (changed || n != nearest) {
			nearest = n;
			version++;
		}
	}

	/** The creeper to scan around, null when there is none ({@link CreeperRoom#choose}). */
	public Spot choose(List<Spot> creepers, double px, double py, double pz) {
		return room.choose(creepers, px, py, pz);
	}

	/** What the next scan has to read. */
	public LanternScan lanternScan() {
		return lanternScan;
	}

	private boolean inDungeon() {
		DungeonState s = state.get();
		return s != null && s.inDungeon();
	}

	private boolean showing() {
		return settings.enabled() && puzzleOpen && room.known() && inDungeon();
	}

	/** Both lanterns of every open pair, outlined and filled in the pair's colour. Same list until it changes. */
	public List<WorldHighlight> highlights() {
		if (!showing()) {
			highlightVersion = -1;
			if (!highlights.isEmpty()) highlights = List.of();
			return highlights;
		}
		if (version != highlightVersion) {
			highlightVersion = version;
			highlights = highlights(room.open());
		}
		return highlights;
	}

	static List<WorldHighlight> highlights(List<Numbered> open) {
		List<WorldHighlight> out = new ArrayList<>(open.size() * 2);
		for (Numbered n : open) {
			int c = Theme.series(n.number());
			Lantern a = n.pair().a(), b = n.pair().b();
			out.add(WorldHighlight.block(a.x(), a.y(), a.z(), c));
			out.add(WorldHighlight.block(b.x(), b.y(), b.z(), c));
		}
		return List.copyOf(out);
	}

	/** A line between the lanterns of each open pair ("Beam lines" option). Same list until it changes. */
	public List<WorldLine> lines() {
		if (!showing() || !settings.options().bool(LINES_KEY)) {
			lineVersion = -1;
			if (!lines.isEmpty()) lines = List.of();
			return lines;
		}
		if (version != lineVersion) {
			lineVersion = version;
			List<WorldLine> out = new ArrayList<>();
			for (Numbered n : room.open()) {
				Pair p = n.pair();
				out.add(new WorldLine(p.a().cx(), p.a().cy(), p.a().cz(), p.b().cx(), p.b().cy(), p.b().cz(),
						Theme.series(n.number())));
			}
			lines = List.copyOf(out);
		}
		return lines;
	}

	/**
	 * The pair's number in front of both its lanterns: "Pair numbers" option, always in colourblind mode (with lines off
	 * too, only the colour would be left). Same list until it changes.
	 */
	public List<WorldLabel> labels() {
		if (!showing() || !(settings.options().bool(NUMBERS_KEY) || prefs.colourblind())) {
			labelVersion = -1;
			if (!labels.isEmpty()) labels = List.of();
			return labels;
		}
		if (version != labelVersion) {
			labelVersion = version;
			labels = labels(room.open());
		}
		return labels;
	}

	static List<WorldLabel> labels(List<Numbered> open) {
		List<WorldLabel> out = new ArrayList<>(open.size() * 2);
		for (Numbered n : open) {
			out.add(label(n.pair().a(), n.pair().b(), n.number()));
			out.add(label(n.pair().b(), n.pair().a(), n.number()));
		}
		return List.copyOf(out);
	}

	/**
	 * Number {@code n} just in front of lantern {@code at}, on the side facing {@code other}. A label grows up from its
	 * anchor, so under a ceiling lantern it starts a line lower, or it would reach into the block.
	 */
	static WorldLabel label(Lantern at, Lantern other, int n) {
		double dx = other.cx() - at.cx(), dy = other.cy() - at.cy(), dz = other.cz() - at.cz();
		double side = Math.max(Math.abs(dx), Math.abs(dz));
		double k = LABEL_OUT / Math.max(side, Math.abs(dy));
		double drop = -dy > side ? WorldLabel.MAX_HEIGHT : 0;
		return new WorldLabel(number(n), at.cx() + dx * k, at.cy() + dy * k - drop, at.cz() + dz * k, Theme.series(n));
	}

	/** While the puzzle is open, and there is no way back to it from the boss. */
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
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		if (!showing()) {
			if (shownVersion != -1) {
				shownVersion = -1;
				livePanel.resetWidth(); // the next room starts narrow again
			}
			return null;
		}
		if (now != null) livePanel.now(now.getAsLong());
		if (version != shownVersion) {
			shownVersion = version;
			fill(livePanel, room.known(), room.solved(), room.total(), nearest);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Creeper" + pairs done ("2/4", the headline number, counting; muted "—" while the creeper is there but
	 * no pair is found yet); rows "Nearest" (the closest open pair, with its colour as the dot) and "Left" (open pairs).
	 */
	static void fill(Panel p, boolean known, int solved, int total, int nearest) {
		p.clearRows();
		if (!known || total == 0) {
			p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
			p.row(NEAREST, null);
			p.row(LEFT, null);
			return;
		}
		p.headerCount(TITLE, solved, "", "/" + total, Theme.TEXT_PRIMARY);
		Panel.Row r = p.row(NEAREST, nearest > 0 ? pairName(nearest) : NONE_LEFT);
		if (nearest > 0) {
			r.dot(Theme.series(nearest));
		} else {
			r.valueColour(Theme.TEXT_MUTED);
		}
		p.row(LEFT, null).count(total - solved, "", "");
	}
}
