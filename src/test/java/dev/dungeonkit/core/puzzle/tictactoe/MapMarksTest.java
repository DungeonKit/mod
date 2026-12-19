package dev.dungeonkit.core.puzzle.tictactoe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Synthetic drawings: the real maps have not been seen in a client. */
class MapMarksTest {
	private static final int N = MapMarks.SIZE;
	private static final byte BG = 34, INK = 119;

	private static byte[] blank() {
		byte[] c = new byte[N * N];
		Arrays.fill(c, BG);
		return c;
	}

	private static void dot(byte[] c, int x, int y, int r) {
		for (int dy = -r; dy <= r; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				int px = x + dx, py = y + dy;
				if (px >= 0 && py >= 0 && px < N && py < N) c[py * N + px] = INK;
			}
		}
	}

	private static byte[] x() {
		byte[] c = blank();
		for (int i = 16; i < N - 16; i++) {
			dot(c, i, i, 3);
			dot(c, i, N - 1 - i, 3);
		}
		return c;
	}

	private static byte[] o() {
		byte[] c = blank();
		for (int a = 0; a < 360; a++) {
			double t = Math.toRadians(a);
			dot(c, (int) Math.round(64 + 40 * Math.cos(t)), (int) Math.round(64 + 40 * Math.sin(t)), 3);
		}
		return c;
	}

	@Test
	void readsAnX() {
		assertEquals(Optional.of(Mark.X), MapMarks.read(x()));
	}

	@Test
	void readsAnO() {
		assertEquals(Optional.of(Mark.O), MapMarks.read(o()));
	}

	@Test
	void blankMapIsAnEmptySquare() {
		assertEquals(Optional.of(Mark.EMPTY), MapMarks.read(blank()));
	}

	@Test
	void backgroundColourDoesNotMatter() {
		byte[] c = x();
		for (int i = 0; i < c.length; i++) c[i] = c[i] == BG ? (byte) 5 : c[i];
		assertEquals(Optional.of(Mark.X), MapMarks.read(c));
	}

	/** The centre pixel's colour alone tells the marks apart (NoammAddons TicTacToeSolver.kt). */
	@Test
	void hypixelsCentreColoursDecide() {
		byte[] x = blank(), o = blank();
		x[MapMarks.SIZE / 2 * N + N / 2] = 114;
		o[MapMarks.SIZE / 2 * N + N / 2] = 33;
		assertEquals(Optional.of(Mark.X), MapMarks.read(x));
		assertEquals(Optional.of(Mark.O), MapMarks.read(o));
	}

	@Test
	void openShapeIsUnreadable() {
		byte[] c = blank();
		dot(c, 30, 64, 3); // ink only on the left of the ring
		assertEquals(Optional.empty(), MapMarks.read(c));
	}

	@Test
	void wrongSizeIsUnreadable() {
		assertEquals(Optional.empty(), MapMarks.read(new byte[10]));
		assertEquals(Optional.empty(), MapMarks.read(null));
	}
}
