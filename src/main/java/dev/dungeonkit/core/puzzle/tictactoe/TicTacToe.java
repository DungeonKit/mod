package dev.dungeonkit.core.puzzle.tictactoe;

import java.util.Optional;

/**
 * Tic Tac Toe solver: who is to move and the best square for them (minimax).
 *
 * <p>On Hypixel the player plays against a bot that moves first, so on the player's turn the bot has exactly one mark
 * more than the player: the player's mark is the one with fewer squares. Equal counts mean it is the bot's turn (or
 * the board was read halfway through an update) and there is no move to show. Counts two or more apart, both players
 * with a line, a finished game (a line or a full board) → no move. It never guesses.
 *
 * <p>Best move: a win beats a draw beats a loss; among wins the fastest, among losses the slowest. Equal squares are
 * broken in a fixed order: centre, then the corners, then the edges (each top-left first).
 */
public final class TicTacToe {
	private TicTacToe() {}

	/** Tie-break order: centre, corners, edges. */
	static final int[] ORDER = {4, 0, 2, 6, 8, 1, 3, 5, 7};

	/** What the best move leads to with perfect play from both sides. */
	public enum Outcome {
		WIN, DRAW, LOSS
	}

	/** The square to play ({@link Board} numbering), the player's mark and where it leads. */
	public record Move(int cell, Mark player, Outcome outcome) {}

	/** The mark of the player to move, or empty when it isn't the player's turn or the board can't be read as a game. */
	public static Optional<Mark> playerToMove(Board b) {
		if (b.bothWin() || b.winner() != Mark.EMPTY || b.full()) return Optional.empty();
		int x = b.count(Mark.X), o = b.count(Mark.O);
		if (x == o + 1) return Optional.of(Mark.O);
		if (o == x + 1) return Optional.of(Mark.X);
		return Optional.empty();
	}

	/** The best square for the player to move, or empty when there is none (see the class notes). */
	public static Optional<Move> bestMove(Board b) {
		Optional<Mark> me = playerToMove(b);
		if (me.isEmpty()) return Optional.empty();
		Mark player = me.get();
		int bestCell = -1;
		int best = Integer.MIN_VALUE;
		for (int cell : ORDER) {
			if (b.at(cell) != Mark.EMPTY) continue;
			int v = -value(b.with(cell, player), player.other());
			if (v > best) {
				best = v;
				bestCell = cell;
			}
		}
		Outcome outcome = best > 0 ? Outcome.WIN : best < 0 ? Outcome.LOSS : Outcome.DRAW;
		return Optional.of(new Move(bestCell, player, outcome));
	}

	/**
	 * Negamax value for {@code toMove}: positive = they win, the faster the larger (empty squares left + 1); 0 = draw.
	 */
	private static int value(Board b, Mark toMove) {
		Mark w = b.winner();
		int empty = b.count(Mark.EMPTY);
		if (w != Mark.EMPTY) return w == toMove ? empty + 1 : -(empty + 1);
		if (empty == 0) return 0;
		int best = Integer.MIN_VALUE;
		for (int cell : ORDER) {
			if (b.at(cell) != Mark.EMPTY) continue;
			int v = -value(b.with(cell, toMove), toMove.other());
			if (v > best) best = v;
		}
		return best;
	}

	/** The square in words, as the player faces the wall: "Top left", "Left", "Centre". */
	public static String squareName(int cell) {
		return NAMES[cell];
	}

	private static final String[] NAMES = {"Top left", "Top", "Top right", "Left", "Centre", "Right", "Bottom left",
			"Bottom", "Bottom right"};
}
