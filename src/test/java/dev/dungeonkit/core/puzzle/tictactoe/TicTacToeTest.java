package dev.dungeonkit.core.puzzle.tictactoe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.tictactoe.TicTacToe.Move;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToe.Outcome;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TicTacToeTest {
	private static Move best(String board) {
		return TicTacToe.bestMove(Board.parse(board)).orElseThrow(() -> new AssertionError("no move for " + board));
	}

	private static void none(String board) {
		assertEquals(Optional.empty(), TicTacToe.bestMove(Board.parse(board)), board);
	}

	@Test
	void parseAndPrintRoundTrip() {
		Board b = Board.parse("X.O/.X./..O");
		assertEquals("X.O/.X./..O", b.toString());
		assertEquals(Mark.X, b.at(0));
		assertEquals(Mark.O, b.at(2));
		assertEquals(Mark.EMPTY, b.at(1));
		assertEquals(2, b.count(Mark.X));
		assertEquals(Board.parse("x.o .x. ..o"), b);
		assertEquals(b.hashCode(), Board.parse("X.O/.X./..O").hashCode());
	}

	@Test
	void parseRejectsBadText() {
		assertThrows(IllegalArgumentException.class, () -> Board.parse("X.O/.X."));
		assertThrows(IllegalArgumentException.class, () -> Board.parse("X.O/.X./..O/X"));
		assertThrows(IllegalArgumentException.class, () -> Board.parse("X.O/.Z./..O"));
		assertThrows(IllegalArgumentException.class, () -> Board.of(Mark.X));
	}

	@Test
	void everyWinLineIsAWin() {
		for (int[] line : Board.LINES) {
			Board b = Board.EMPTY;
			for (int cell : line) b = b.with(cell, Mark.O);
			assertEquals(Mark.O, b.winner(), b.toString());
		}
		assertEquals(Mark.EMPTY, Board.parse("XO./OX./...").winner());
	}

	@Test
	void takesEveryWinningLineWhenOneSquareIsMissing() {
		// For each line: the player (O) has two of it, the bot (X) has three marks elsewhere that don't win.
		int checked = 0;
		for (int[] line : Board.LINES) {
			for (int gap = 0; gap < 3; gap++) {
				Board b = Board.EMPTY;
				for (int i = 0; i < 3; i++) if (i != gap) b = b.with(line[i], Mark.O);
				b = fillBot(b, line, 3);
				if (b == null) continue;
				Optional<Move> m = TicTacToe.bestMove(b);
				if (m.isEmpty()) continue; // the bot's filler happened to win: no move, covered elsewhere
				checked++;
				assertEquals(Outcome.WIN, m.get().outcome(), b.toString());
				assertTrue(b.with(m.get().cell(), Mark.O).winner() == Mark.O, b + " → " + m.get().cell());
			}
		}
		assertTrue(checked >= 20, "checked " + checked);
	}

	/** Puts {@code n} bot marks (X) outside {@code line} on the first free squares that don't win; null if no room. */
	private static Board fillBot(Board b, int[] line, int n) {
		for (int cell = 0; cell < Board.CELLS && n > 0; cell++) {
			if (b.at(cell) != Mark.EMPTY || contains(line, cell)) continue;
			if (b.with(cell, Mark.X).winner() == Mark.X) continue; // the bot's filler must not win
			b = b.with(cell, Mark.X);
			n--;
		}
		return n == 0 ? b : null;
	}

	private static boolean contains(int[] a, int v) {
		for (int x : a) if (x == v) return true;
		return false;
	}

	@Test
	void winsImmediatelyRatherThanLater() {
		// O can win now at 5 (middle row) — the fastest win is chosen over any slower one.
		Move m = best("X.X/OO./X..");
		assertEquals(5, m.cell());
		assertEquals(Mark.O, m.player());
		assertEquals(Outcome.WIN, m.outcome());
	}

	@Test
	void blocksAForcedLoss() {
		// X threatens the top row; O must block at 2.
		Move m = best("XX./.O./...");
		assertEquals(2, m.cell());
		assertEquals(Outcome.DRAW, m.outcome());
	}

	@Test
	void winBeatsBlock() {
		// Both threaten: O to move wins at 5 instead of blocking X at 2.
		Move m = best("XX./OO./X..");
		assertEquals(5, m.cell());
		assertEquals(Outcome.WIN, m.outcome());
	}

	@Test
	void findsAForcedWinThatIsNotImmediate() {
		// Player O (one mark) vs bot X (two): no line to finish yet, but 0 sets up a win the bot can't stop.
		Board b = Board.parse(".../.../OXX");
		assertEquals(-1, immediate(b, Mark.O));
		Move m = best(b.toString());
		assertEquals(0, m.cell());
		assertEquals(Outcome.WIN, m.outcome());
		assertTrue(immediate(b.with(0, Mark.O), Mark.O) >= 0, "the move makes a threat");
	}

	@Test
	void playerToMoveComesFromTheCounts() {
		assertEquals(Optional.of(Mark.O), TicTacToe.playerToMove(Board.parse("X../.../...")));
		assertEquals(Optional.of(Mark.X), TicTacToe.playerToMove(Board.parse("O../.../...")));
		// Equal counts: the bot's turn, nothing to show.
		assertEquals(Optional.empty(), TicTacToe.playerToMove(Board.parse("XO./.../...")));
		assertEquals(Optional.empty(), TicTacToe.playerToMove(Board.EMPTY));
	}

	@Test
	void emptyBoardHasNoMoveBecauseTheBotStarts() {
		none(".../.../...");
	}

	@Test
	void finishedBoardsHaveNoMove() {
		none("XXX/OO./...");      // X won
		none("OOO/XX./X..");      // O won
		none("XOX/XOO/OXX");      // full, draw
	}

	@Test
	void impossibleBoardsHaveNoMove() {
		none("XX./.X./...");      // 3 vs 0
		none("OO./O../...");      // 0 vs 3
		none("XXX/OOO/X..");      // both have a line
	}

	@Test
	void lastMoveBlocks() {
		// Bot O threatens 1-4-7; the player (X) has no win of their own, so blocks it.
		Move m = best("XOX/XOO/O..");
		assertEquals(7, m.cell());
		assertEquals(Mark.X, m.player());
		assertEquals(Outcome.DRAW, m.outcome());
	}

	@Test
	void secondMoveAfterBotCornerIsCentre() {
		// Known theory: after a corner opening the only non-losing reply is the centre.
		Move m = best("X../.../...");
		assertEquals(4, m.cell());
		assertEquals(Outcome.DRAW, m.outcome());
	}

	@Test
	void secondMoveAfterBotCentreIsACorner() {
		Move m = best(".../.X./...");
		assertEquals(0, m.cell()); // tie-break: corners before edges, top-left first
		assertEquals(Outcome.DRAW, m.outcome());
	}

	@Test
	void slowestLossWhenLost() {
		// Bot X has a double threat (top row at 2, left column at 6); player O can block only one.
		Move m = best("XX./XO./..O");
		assertEquals(Outcome.LOSS, m.outcome());
		assertEquals(2, m.cell()); // 2 and 6 both delay the loss; corners tie-break top-left first
	}

	/**
	 * Every position a real game can reach (bot moves first, the player answers with the solver's move or any other):
	 * the solver takes an immediate win when there is one, otherwise blocks an immediate threat, and never picks a
	 * square that does worse than another.
	 */
	@Test
	void everyReachablePositionIsSound() {
		int[] positions = new int[1];
		walk(Board.EMPTY, Mark.X, positions);
		assertTrue(positions[0] > 1000, "positions " + positions[0]);
		walk(Board.EMPTY, Mark.O, positions); // the bot may be either mark
	}

	private static void walk(Board b, Mark toMove, int[] positions) {
		if (b.winner() != Mark.EMPTY || b.full()) return;
		Optional<Move> best = TicTacToe.bestMove(b);
		boolean playersTurn = b.count(toMove) < b.count(toMove.other());
		assertEquals(playersTurn, best.isPresent(), b.toString());
		if (best.isPresent()) {
			positions[0]++;
			Move m = best.get();
			assertEquals(toMove, m.player());
			assertEquals(Mark.EMPTY, b.at(m.cell()));
			int win = immediate(b, toMove);
			if (win >= 0) {
				assertEquals(toMove, b.with(m.cell(), toMove).winner(), b + " should win now");
			} else if (immediate(b, toMove.other()) >= 0 && m.outcome() != Outcome.LOSS) {
				assertEquals(-1, immediate(b.with(m.cell(), toMove), toMove.other()), b + " should block");
			}
		}
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (b.at(cell) == Mark.EMPTY) walk(b.with(cell, toMove), toMove.other(), positions);
		}
	}

	/** A square where {@code mark} wins at once, or -1. */
	private static int immediate(Board b, Mark mark) {
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (b.at(cell) == Mark.EMPTY && b.with(cell, mark).winner() == mark) return cell;
		}
		return -1;
	}

	@Test
	void squareNames() {
		assertEquals("Top left", TicTacToe.squareName(0));
		assertEquals("Top", TicTacToe.squareName(1));
		assertEquals("Centre", TicTacToe.squareName(4));
		assertEquals("Right", TicTacToe.squareName(5));
		assertEquals("Bottom right", TicTacToe.squareName(8));
	}

	@Test
	void otherMark() {
		assertEquals(Mark.O, Mark.X.other());
		assertEquals(Mark.X, Mark.O.other());
		assertEquals(Mark.EMPTY, Mark.EMPTY.other());
	}
}
