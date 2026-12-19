package dev.dungeonkit.core.puzzle.tictactoe;

import java.util.Arrays;

/**
 * A 3×3 Tic Tac Toe board as the player sees it on the wall. Squares are numbered 0–8 row by row from the top left
 * (0 top left, 4 centre, 8 bottom right). Immutable.
 */
public final class Board {
	public static final int SIZE = 3;
	public static final int CELLS = SIZE * SIZE;
	public static final Board EMPTY = new Board(new Mark[] {Mark.EMPTY, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY,
			Mark.EMPTY, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY});

	/** The eight winning lines. */
	static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8},
			{2, 4, 6}};

	private final Mark[] cells;

	private Board(Mark[] cells) {
		this.cells = cells;
	}

	/** A board from nine marks, row by row from the top left. */
	public static Board of(Mark... cells) {
		if (cells.length != CELLS) throw new IllegalArgumentException("need 9 cells, got " + cells.length);
		Mark[] copy = cells.clone();
		for (Mark m : copy) if (m == null) throw new IllegalArgumentException("null cell");
		return new Board(copy);
	}

	/**
	 * A board from text, row by row: {@code X}, {@code O} or {@code .} for empty; {@code /}, spaces and newlines are
	 * ignored. {@code "X.O/.X./..O"}.
	 */
	public static Board parse(String text) {
		Mark[] out = new Mark[CELLS];
		int n = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			Mark m = switch (c) {
				case 'X', 'x' -> Mark.X;
				case 'O', 'o' -> Mark.O;
				case '.', '-' -> Mark.EMPTY;
				case '/', ' ', '\n' -> null;
				default -> throw new IllegalArgumentException("bad cell '" + c + "'");
			};
			if (m == null) continue;
			if (n == CELLS) throw new IllegalArgumentException("more than 9 cells");
			out[n++] = m;
		}
		if (n != CELLS) throw new IllegalArgumentException("need 9 cells, got " + n);
		return new Board(out);
	}

	public Mark at(int cell) {
		return cells[cell];
	}

	/** A copy with {@code mark} in {@code cell}. */
	public Board with(int cell, Mark mark) {
		Mark[] copy = cells.clone();
		copy[cell] = mark;
		return new Board(copy);
	}

	public int count(Mark mark) {
		int n = 0;
		for (Mark m : cells) if (m == mark) n++;
		return n;
	}

	/** The mark with three in a line, {@link Mark#EMPTY} when nobody has one (or, on an impossible board, both do). */
	public Mark winner() {
		Mark found = Mark.EMPTY;
		for (int[] l : LINES) {
			Mark m = cells[l[0]];
			if (m == Mark.EMPTY || m != cells[l[1]] || m != cells[l[2]]) continue;
			if (found != Mark.EMPTY && found != m) return Mark.EMPTY;
			found = m;
		}
		return found;
	}

	/** Whether both players have three in a line, which a real game can't reach. */
	boolean bothWin() {
		boolean x = false, o = false;
		for (int[] l : LINES) {
			Mark m = cells[l[0]];
			if (m == Mark.EMPTY || m != cells[l[1]] || m != cells[l[2]]) continue;
			if (m == Mark.X) x = true;
			else o = true;
		}
		return x && o;
	}

	public boolean full() {
		return count(Mark.EMPTY) == 0;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Board b && Arrays.equals(cells, b.cells);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(cells);
	}

	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder(11);
		for (int i = 0; i < CELLS; i++) {
			if (i > 0 && i % SIZE == 0) sb.append('/');
			sb.append(switch (cells[i]) {
				case X -> 'X';
				case O -> 'O';
				case EMPTY -> '.';
			});
		}
		return sb.toString();
	}
}
