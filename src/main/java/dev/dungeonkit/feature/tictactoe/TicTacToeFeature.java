package dev.dungeonkit.feature.tictactoe;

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
import dev.dungeonkit.core.puzzle.tictactoe.Board;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToe;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToe.Move;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Buttons;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Frame;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Wall;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Tic Tac Toe": shows the best square to play against the bot. The {@code mc} layer reads the item frames and
 * buttons on the puzzle wall ({@link TicTacToeWall}, maps read by {@code MapMarks}); {@link TicTacToe} picks the square (minimax:
 * win, else draw, fastest win first). A small panel names the square ("Centre"), which mark you play and where best
 * play leads; the square itself gets a filled {@link WorldHighlight} on the wall.
 *
 * <p>Display only: it never clicks a frame. Shown only in a dungeon while the tab list lists the puzzle as open and a
 * wall has been read; on the bot's turn (or a board that can't be a game) the square is "—", never a guess.
 */
public final class TicTacToeFeature implements HudElement {
	static final String HIGHLIGHT_KEY = "square_highlight";
	public static final FeatureSpec SPEC = new FeatureSpec("tic_tac_toe", "Tic Tac Toe",
			"Shows the best square to play against the bot: a win if there is one, else a draw.", Category.PUZZLES, true,
			List.of(OptionSpec.bool(HIGHLIGHT_KEY, "Square highlight",
					"Highlights the best square on the wall when it's your turn.", true)));

	/** In the default top-left column ({@link HudStack}); hidden outside the puzzle, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** The tab list's puzzle name (other dungeon mods). */
	static final String PUZZLE_NAME = "Tic Tac Toe";
	static final String TITLE = "Board";
	static final String PLAY = "Play";
	static final String YOUR_MARK = "Your mark";
	static final String WIN = "Win";
	static final String DRAW = "Draw";
	static final String LOSS = "Loss";
	private static final String WIN_CB = Theme.verdictPrefix(true, true) + WIN;
	private static final String LOSS_CB = Theme.verdictPrefix(false, true) + LOSS;

	/** Sample board for the HUD editor and config screen: the bot opened in a corner, the answer is the centre. */
	static final Board PREVIEW_BOARD = Board.parse("X../.../...");

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final UiPrefs prefs;
	private final Panel livePanel;
	private final Panel previewPanel;
	private final Move previewMove = TicTacToe.bestMove(PREVIEW_BOARD).orElseThrow();
	private boolean previewColourblind;

	/** Whether the tab list lists the puzzle as open (pending) in the current dungeon. */
	private boolean puzzleOpen;
	private Wall wall;
	private Move move;
	private int version;
	private long lastScan = Long.MIN_VALUE;
	private int shownVersion = -1;
	private boolean shownColourblind;
	private List<WorldHighlight> highlights = List.of();
	private int highlightVersion = -1;
	private boolean highlightColourblind;

	public TicTacToeFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.prefs = prefs;
		this.livePanel = new Panel(textWidth).sigil(Sigil.TICTACTOE);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.TICTACTOE);
		previewColourblind = prefs.colourblind();
		fill(previewPanel, previewMove, previewColourblind);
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
	 * Every state the tracker publishes: the puzzle is open while its tab row is pending. Solving or failing it, the boss
	 * (no way back, though the row stays pending) and leaving forget the wall.
	 */
	public void onState(DungeonState s) {
		boolean open = false;
		if (s != null && s.inDungeon() && s.phase() != RunPhase.BOSS && s.phase() != RunPhase.END) {
			for (Puzzle p : s.puzzles()) {
				if (p.name().equals(PUZZLE_NAME) && p.state() == Puzzle.State.PENDING) open = true;
			}
		}
		puzzleOpen = open;
		if (!open) setWall(null);
	}

	/** Whether the wall should be read now: on, puzzle open, at most every {@link TicTacToeWall#RESCAN_TICKS}. */
	public boolean scanDue(long tick) {
		return settings.enabled() && puzzleOpen && inDungeon()
				&& (lastScan == Long.MIN_VALUE || tick - lastScan >= TicTacToeWall.RESCAN_TICKS || tick < lastScan);
	}

	/** The result of a read: the item frames holding maps near the player (an empty list when there are none), and where the buttons are. */
	public void scan(long tick, List<Frame> frames, Buttons buttons) {
		lastScan = tick;
		setWall(TicTacToeWall.read(frames, buttons).orElse(null));
	}

	private void setWall(Wall w) {
		if (sameWall(wall, w)) return;
		wall = w;
		move = w == null ? null : TicTacToe.bestMove(w.board()).orElse(null);
		version++;
		if (w == null) lastScan = Long.MIN_VALUE;
	}

	private static boolean sameWall(Wall a, Wall b) {
		if (a == null || b == null) return a == b;
		return a.board().equals(b.board()) && a.dx() == b.dx() && a.dz() == b.dz() && a.x(0) == b.x(0)
				&& a.y(0) == b.y(0) && a.z(0) == b.z(0);
	}

	private boolean inDungeon() {
		DungeonState s = state.get();
		return s != null && s.inDungeon();
	}

	private boolean showing() {
		return puzzleOpen && wall != null && inDungeon();
	}

	/**
	 * Boxes to draw in the world: the best square, filled in the success colour, only on the player's turn. The same
	 * list instance comes back until something changes.
	 */
	public List<WorldHighlight> highlights() {
		if (!settings.enabled() || !settings.options().bool(HIGHLIGHT_KEY) || !showing() || move == null) {
			if (!highlights.isEmpty()) highlights = List.of();
			highlightVersion = -1;
			return highlights;
		}
		boolean cb = prefs.colourblind();
		if (version != highlightVersion || cb != highlightColourblind) {
			highlightVersion = version;
			highlightColourblind = cb;
			int c = move.cell();
			highlights = List.of(WorldHighlight.wallSquare(wall.x(c), wall.y(c), wall.z(c), wall.dx(), wall.dz(),
					Theme.verdict(true, cb)));
		}
		return highlights;
	}

	/** While its wall is in reach. */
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
			fill(previewPanel, previewMove, cb);
		}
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
		boolean cb = prefs.colourblind();
		if (version != shownVersion || cb != shownColourblind) {
			shownVersion = version;
			shownColourblind = cb;
			fill(livePanel, move, cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Board" + where best play leads (Win / Draw / Loss); rows "Play", the square in words in the success colour,
	 * and "Your mark" (X or O). All "—" while it isn't your turn. As wide for every square as for the longest.
	 */
	static void fill(Panel p, Move m, boolean colourblind) {
		p.clearRows();
		for (int cell = 0; cell < Board.CELLS; cell++) p.reserve(PLAY, null, TicTacToe.squareName(cell));
		if (m == null) {
			p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
			p.row(PLAY, null); // null shows a muted "—"
			p.row(YOUR_MARK, null);
			return;
		}
		switch (m.outcome()) {
			case WIN -> p.header(TITLE, colourblind ? WIN_CB : WIN, Theme.verdict(true, colourblind));
			case LOSS -> p.header(TITLE, colourblind ? LOSS_CB : LOSS, Theme.verdict(false, colourblind));
			case DRAW -> p.header(TITLE, DRAW, Theme.TEXT_PRIMARY);
		}
		p.row(PLAY, TicTacToe.squareName(m.cell())).valueColour(Theme.verdict(true, colourblind));
		p.row(YOUR_MARK, m.player().name());
	}
}
