package dev.dungeonkit.feature.terminal;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.terminal.SameColour.Clicks;
import dev.dungeonkit.core.terminal.SameColourTarget;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSlots;
import dev.dungeonkit.core.terminal.TerminalSolver;
import dev.dungeonkit.core.terminal.TerminalSolver.Mark;
import dev.dungeonkit.core.terminal.TerminalTitle;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.BoardAnimation;
import dev.dungeonkit.core.terminal.board.SlotClicks;
import dev.dungeonkit.core.text.Text;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.BoardSample;
import dev.dungeonkit.ui.config.SlotSample;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * F7/M7 terminals: marks the slots still to click inside the terminal's own GUI. Display only: it never clicks, and
 * never blocks or changes a click.
 *
 * <p>Shown for any container whose title is exactly a terminal's, wherever the player is. The titles are distinctive,
 * and tying it to the boss phase would hide it whenever the phase (read from chat) is missed, e.g. after a reconnect.
 *
 * <p>Marks are {@link Theme#INFO}, not success/danger: the panes themselves are red (open) and lime (done), so a green
 * mark on a red pane would read as "done". INFO is also the same in colourblind mode.
 */
public final class TerminalHelperFeature {
	static final String AHEAD_KEY = "panes_ahead";
	static final String BOARD_KEY = "custom_gui";
	public static final String BLOCK_WRONG_KEY = "block_wrong";
	static final String SIZE_KEY = "size";
	static final String MARKS_KEY = "marks";
	static final String HOVER_KEY = "hover";
	static final String SOUND_KEY = "click_sound";
	static final String ANIMATION_KEY = "animation";
	public static final FeatureSpec SPEC = FeatureSpec.of("terminal_helper", "Terminal helper",
			"Marks the slots left to click in F7 and M7 terminals. On a pane, 2 means two left clicks, -1 one right click.", Category.BOSS, true,
			OptionSpec.range(AHEAD_KEY, "Panes marked in order",
					"Sets how many panes \"Click in order\" marks: the one to click now, then the next ones fainter.",
					TerminalSolver.MAX_AHEAD, 1, TerminalSolver.MAX_AHEAD),
			OptionSpec.bool(BOARD_KEY, "Custom terminal GUI",
					"Shows a terminal as a board of its own instead of the chest. Off keeps the chest with the marks.", true),
			OptionSpec.bool(BLOCK_WRONG_KEY, "Block wrong clicks",
					"Ignores your click on a tile of the board that isn't one to click now.", false),
			OptionSpec.range(SIZE_KEY, "Board size", "Sets how big the board's tiles are, in percent of the usual size.",
					(int) Math.round(BoardLayout.DEFAULT_SIZE * 100), (int) Math.round(BoardLayout.MIN_SIZE * 100),
					(int) Math.round(BoardLayout.MAX_SIZE * 100), "%"),
			OptionSpec.bool(MARKS_KEY, "Solution marks",
					"Shows on the board what to click now; off leaves only what the chest itself shows.", true),
			OptionSpec.bool(HOVER_KEY, "Hover highlight", "Lights the edge of the tile under the mouse.", true),
			OptionSpec.bool(SOUND_KEY, "Click sound", "Plays a soft tick for each click the board sends.", true),
			OptionSpec.choice(ANIMATION_KEY, "Animation",
					"Sets whether a done tile fades out: as the theme does, always, or never.", BoardAnimation.THEME));

	private static final String OPEN_PANE = "minecraft:red_stained_glass_pane";
	private static final String DONE_PANE = "minecraft:lime_stained_glass_pane";
	/** Preview: a 3×3 piece of "Click in order" by pane number, with the first four already clicked. */
	static final int PREVIEW_COLUMNS = 3;
	private static final int[] PREVIEW_PANES = {8, 3, 5, 1, 6, 9, 4, 7, 2};
	private static final int PREVIEW_DONE = 4;
	private static final TerminalTitle PREVIEW_TITLE = new TerminalTitle(TerminalKind.IN_ORDER, "", Optional.empty());
	private static final List<TerminalSlot> PREVIEW_SLOTS = previewSlots();
	/** Preview of "Change all to same color!": red is the cheapest target, and every click count from -2 to 2 is on it. */
	/**
	 * Preview of the board: "Click in order" as Hypixel lays it out (5×2 from column 2, rows 1 and 2), panes by number in
	 * reading order, the first three clicked. Six rows like the chest; everything else the filler.
	 */
	private static final int[] BOARD_PANES = {7, 2, 9, 4, 6, 1, 10, 5, 3, 8};
	private static final int BOARD_DONE = 3;
	static final String BOARD_CAPTION = "Terminal board";
	private static final List<TerminalSlot> BOARD_SLOTS = boardSlots();
	private static final SlotSample SAME_COLOUR_SAMPLE = sameColourSample("red", "orange", "red", "green", "red", "blue",
			"yellow", "red", "orange");

	private final FeatureSettings settings;
	private final SameColourTarget sameColour = new SameColourTarget();
	/** The last terminal's menu. Weak: a menu leads to the player and the world, which must not outlive a disconnect. */
	private WeakReference<Object> lastMenu = new WeakReference<>(null);

	public TerminalHelperFeature(Config config) {
		this.settings = config.register(SPEC);
	}

	public boolean enabled() {
		return settings.enabled();
	}

	/** Whether a recognised terminal opens as our board (docs/DESIGN.md "Terminal board") rather than the chest. */
	public boolean board() {
		return settings.enabled() && settings.options().bool(BOARD_KEY);
	}

	/** The "Block wrong clicks" option. */
	boolean blockWrong() {
		return settings.options().bool(BLOCK_WRONG_KEY);
	}

	/** The "Board size" option as a factor for {@link BoardLayout#of}: 1.5 is the usual. */
	public double size() {
		return settings.options().integer(SIZE_KEY) / 100.0;
	}

	/** The "Solution marks" option. */
	public boolean marks() {
		return settings.options().bool(MARKS_KEY);
	}

	/** The "Hover highlight" option. */
	public boolean hover() {
		return settings.options().bool(HOVER_KEY);
	}

	/** The "Click sound" option. */
	public boolean clickSound() {
		return settings.options().bool(SOUND_KEY);
	}

	/** The "Animation" option. */
	public BoardAnimation animation() {
		return settings.options().choice(ANIMATION_KEY, BoardAnimation.class);
	}

	/** Whether a done tile eases out now: the "Animation" option in {@code look}, never with Reduce motion. */
	public boolean animates(Look look, UiPrefs prefs) {
		return BoardFeedback.animates(animation(), look, prefs.reduceMotion());
	}

	/** How the board is drawn this frame: the options, the feedback at {@code now}, a wrong click's edge in danger. */
	public BoardView view(Look look, UiPrefs prefs, BoardFeedback feedback, long now) {
		return new BoardView(marks(), hover(), feedback, now, look.paint(Theme.danger(prefs.colourblind())));
	}

	/** "Panes marked in order". */
	int ahead() {
		return settings.options().integer(AHEAD_KEY);
	}

	/**
	 * The board for a container titled {@code rawTitle}, if it is a terminal the board knows (all six)
	 * and the board is on. Each call is a new container.
	 *
	 * @param out where the board's clicks go: the vanilla container click in the game
	 */
	public Optional<TerminalBoardSession> boardFor(String rawTitle, SlotClicks out) {
		if (!board()) return Optional.empty();
		return TerminalTitle.parse(Text.cleanLine(rawTitle)).filter(t -> t.kind().solved())
				.map(t -> new TerminalBoardSession(this, t, out));
	}

	/**
	 * A practice terminal's board ({@code /dk practice}): the same session as a real terminal's, solved by the same solver and
	 * with the same click rules, but {@code out} is the practice's local container and no server is involved. It is there
	 * whether the helper is on or not: practice is asked for by its own command.
	 */
	public TerminalBoardSession practice(TerminalTitle title, SlotClicks out) {
		return new TerminalBoardSession(this, title, out);
	}

	/**
	 * A container is on screen. Empty unless its title is that of a terminal whose slots get marked.
	 *
	 * @param menu the game's menu object: the same one again means the window was resized, not another terminal opened
	 */
	public Optional<OpenTerminal> open(Object menu, String rawTitle, TerminalSlots slots) {
		Optional<TerminalTitle> title = TerminalTitle.parse(Text.cleanLine(rawTitle)).filter(t -> t.kind().solved());
		if (title.isEmpty()) return Optional.empty();
		if (lastMenu.get() != menu) sameColour.opened();
		lastMenu = new WeakReference<>(menu);
		return Optional.of(new OpenTerminal(this, title.get(), slots));
	}

	/**
	 * Marks for the terminal's own slots (not the player's inventory). Called when they changed, not per frame.
	 *
	 * @param carrying whether an item hangs on the cursor, see {@link TerminalSlots#carrying}
	 */
	List<SlotHighlight> highlights(TerminalTitle title, List<TerminalSlot> slots, boolean carrying) {
		if (title.kind() == TerminalKind.SAME_COLOUR) {
			return counted(sameColour.update(slots, carrying));
		}
		return marks(title, slots);
	}

	private static List<SlotHighlight> counted(List<Clicks> clicks) {
		return clicks.stream().map(c -> SlotHighlight.counted(c.index(), c.clicks(), Theme.INFO)).toList();
	}

	private List<SlotHighlight> marks(TerminalTitle title, List<TerminalSlot> slots) {
		List<Mark> marks = TerminalSolver.solve(title, slots, settings.options().integer(AHEAD_KEY));
		List<SlotHighlight> out = new ArrayList<>(marks.size());
		for (Mark m : marks) out.add(SlotHighlight.ranked(m.index(), m.rank(), Theme.INFO));
		return out;
	}

	/**
	 * Previews for the config screen: a piece of "Click in order" with the marks the current options give, and one of
	 * "Change all to same color!" with its click counts. Marked while the feature is off too, like every other preview
	 * (the screen dims them).
	 */
	public List<SlotSample> slotSamples() {
		return List.of(sample("Click in order", PREVIEW_SLOTS, marks(PREVIEW_TITLE, PREVIEW_SLOTS)), SAME_COLOUR_SAMPLE,
				SlotSample.board(BOARD_CAPTION, boardSample()));
	}

	/** The board the custom GUI would show for a "Click in order" three panes in, with the current options. */
	public BoardSample boardSample() {
		List<Mark> marks = TerminalSolver.solve(PREVIEW_TITLE, BOARD_SLOTS, settings.options().integer(AHEAD_KEY));
		Board board = Board.of(PREVIEW_TITLE, BOARD_SLOTS, marks, List.of(), Set.of()).orElseThrow();
		return new BoardSample(board, marks(), size());
	}

	private static List<TerminalSlot> boardSlots() {
		List<TerminalSlot> out = new ArrayList<>(54);
		for (int i = 0; i < 54; i++) out.add(new TerminalSlot(i, "minecraft:black_stained_glass_pane", "", 1, false));
		for (int k = 0; k < BOARD_PANES.length; k++) {
			int slot = (1 + k / 5) * 9 + 2 + k % 5, n = BOARD_PANES[k];
			out.set(slot, new TerminalSlot(slot, n <= BOARD_DONE ? DONE_PANE : OPEN_PANE, "", n, false));
		}
		return List.copyOf(out);
	}

	private static SlotSample sameColourSample(String... colours) {
		List<TerminalSlot> slots = new ArrayList<>(colours.length);
		for (int i = 0; i < colours.length; i++) {
			slots.add(new TerminalSlot(i, "minecraft:" + colours[i] + "_stained_glass_pane", "", 1, false));
		}
		return sample("Same colour", slots, counted(new SameColourTarget().update(slots, false)));
	}

	private static SlotSample sample(String caption, List<TerminalSlot> slots, List<SlotHighlight> marks) {
		List<SlotSample.Cell> cells = new ArrayList<>(slots.size());
		for (TerminalSlot s : slots) cells.add(SlotSample.Cell.of(s.itemId(), s.count()));
		return new SlotSample(caption, PREVIEW_COLUMNS, cells, marks);
	}

	private static List<TerminalSlot> previewSlots() {
		List<TerminalSlot> out = new ArrayList<>(PREVIEW_PANES.length);
		for (int i = 0; i < PREVIEW_PANES.length; i++) {
			int n = PREVIEW_PANES[i];
			out.add(new TerminalSlot(i, n <= PREVIEW_DONE ? DONE_PANE : OPEN_PANE, "", n, false));
		}
		return List.copyOf(out);
	}
}
