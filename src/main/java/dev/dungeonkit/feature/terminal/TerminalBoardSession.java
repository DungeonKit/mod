package dev.dungeonkit.feature.terminal;

import dev.dungeonkit.core.terminal.SameColour;
import dev.dungeonkit.core.terminal.SameColourTarget;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSolver;
import dev.dungeonkit.core.terminal.TerminalTitle;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.BoardClicks;
import dev.dungeonkit.core.terminal.board.PendingClicks;
import dev.dungeonkit.core.terminal.board.SlotClicks;
import java.util.List;
import java.util.Optional;

/**
 * One terminal container shown as our board (docs/DESIGN.md "Terminal board"): its solver state, the clicks waiting for the
 * server, and the one way a player's click reaches the container ({@link #press}, through {@link BoardClicks}). A new
 * container is a new session, so nothing pending or targeted carries over.
 */
public final class TerminalBoardSession {
	private final TerminalHelperFeature feature;
	private final TerminalTitle title;
	private final SameColourTarget sameColour = new SameColourTarget();
	private final PendingClicks pending = new PendingClicks();
	private final BoardClicks clicks;
	private Optional<Board> board = Optional.empty();

	TerminalBoardSession(TerminalHelperFeature feature, TerminalTitle title, SlotClicks out) {
		this.feature = feature;
		this.title = title;
		this.clicks = new BoardClicks(out, pending);
	}

	public TerminalTitle title() {
		return title;
	}

	/**
	 * The board for the container's slots now (call when they changed, and now and then while a tile is pending, so it
	 * comes free after {@link PendingClicks#TIMEOUT_MS}). Empty: nothing has arrived yet, or the layout isn't known.
	 *
	 * @param carrying whether an item hangs on the cursor
	 */
	public Optional<Board> update(List<TerminalSlot> slots, boolean carrying, long now) {
		pending.update(slots, now);
		boolean same = title.kind() == TerminalKind.SAME_COLOUR;
		List<TerminalSolver.Mark> marks = same ? List.of() : TerminalSolver.solve(title, slots, feature.ahead());
		List<SameColour.Clicks> counts = same ? sameColour.update(slots, carrying) : List.of();
		board = Board.of(title, slots, marks, counts, pending.slots(now));
		return board;
	}

	/** The board of the last {@link #update}. */
	public Optional<Board> board() {
		return board;
	}

	/** Whether a tile waits for the server, so the board needs another {@link #update} once it times out. */
	public boolean waiting(long now) {
		return !pending.slots(now).isEmpty();
	}

	/**
	 * The player pressed {@code button} over {@code tile} (empty: not on a tile). At most one container click, on that
	 * tile's slot; see {@link BoardClicks#press}.
	 */
	public BoardClicks.Outcome press(Optional<Tile> tile, int button, long now) {
		return clicks.press(tile, button, feature.blockWrong(), now);
	}
}
