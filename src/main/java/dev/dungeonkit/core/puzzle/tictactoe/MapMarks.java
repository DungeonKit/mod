package dev.dungeonkit.core.puzzle.tictactoe;

import java.util.Optional;

/**
 * Reads X or O off a map's pixels. A map is {@link #SIZE}×{@link #SIZE} colour bytes, row by row. The background is
 * the colour in the top-left corner; every other colour is ink.
 *
 * <p>The centre pixel's colour tells Hypixel's marks apart (NoammAddons, features/impl/dungeon/solvers/puzzles/
 * TicTacToeSolver.kt). For any other colour there the shape decides: an X has ink through the centre; an O
 * has a clear centre with ink on the ring around it, left, right, above and below. A map with no ink is blank (an
 * empty square). Anything else is unreadable → empty result, never a guess.
 */
public final class MapMarks {
	private MapMarks() {}

	public static final int SIZE = 128;
	/** Half-size of the centre patch an X must cross and an O must leave clear. */
	static final int CENTRE = 4;
	/** The ring an O must touch: from this far from the centre ... */
	static final int RING_MIN = 16;
	/** ... out to this far. */
	static final int RING_MAX = 60;

	/** Centre pixel of the bot's X and of the player's O. */
	public static final byte X_COLOUR = 114, O_COLOUR = 33;

	/** The mark the map shows ({@link Mark#EMPTY} for a blank map), or empty when it can't be read. */
	public static Optional<Mark> read(byte[] colours) {
		if (colours == null || colours.length != SIZE * SIZE) return Optional.empty();
		byte centre = colours[SIZE / 2 * SIZE + SIZE / 2];
		if (centre == X_COLOUR) return Optional.of(Mark.X);
		if (centre == O_COLOUR) return Optional.of(Mark.O);
		byte bg = colours[0];
		boolean any = false;
		for (byte c : colours) {
			if (c != bg) {
				any = true;
				break;
			}
		}
		if (!any) return Optional.of(Mark.EMPTY);
		int mid = SIZE / 2;
		int centreInk = 0;
		for (int y = mid - CENTRE; y < mid + CENTRE; y++) {
			for (int x = mid - CENTRE; x < mid + CENTRE; x++) if (colours[y * SIZE + x] != bg) centreInk++;
		}
		if (centreInk > 0) return Optional.of(Mark.X);
		boolean left = false, right = false, up = false, down = false;
		for (int d = RING_MIN; d <= RING_MAX; d++) {
			left |= colours[mid * SIZE + mid - d] != bg;
			right |= colours[mid * SIZE + mid + d] != bg;
			up |= colours[(mid - d) * SIZE + mid] != bg;
			down |= colours[(mid + d) * SIZE + mid] != bg;
		}
		return left && right && up && down ? Optional.of(Mark.O) : Optional.empty();
	}
}
