package dev.dungeonkit.core.puzzle.tictactoe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Buttons;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Frame;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Wall;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Synthetic positions; that empty squares are stone buttons is from NoammAddons (TicTacToeSolver.kt). */
class TicTacToeWallTest {
	/** Frames for {@code board} on a wall facing (dx, dz); square 0 (top left as seen) at the given block. */
	private static List<Frame> wall(String board, int dx, int dz, int x0, int y0, int z0, boolean blanks) {
		Board b = Board.parse(board);
		int rx = dz, rz = -dx; // the viewer's right
		List<Frame> out = new ArrayList<>();
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (b.at(cell) == Mark.EMPTY && !blanks) continue;
			int col = cell % 3, row = cell / 3;
			out.add(new Frame(x0 + col * rx, y0 - row, z0 + col * rz, dx, dz, b.at(cell)));
		}
		return out;
	}

	@Test
	void readsAFullWallInEveryFacing() {
		for (int[] f : FACINGS) {
			Wall w = TicTacToeWall.read(wall("XO./.X./O..", f[0], f[1], 10, 70, -20, true), Buttons.NONE).orElseThrow();
			assertEquals(Board.parse("XO./.X./O.."), w.board(), f[0] + "," + f[1]);
			assertEquals(f[0], w.dx());
			assertEquals(f[1], w.dz());
		}
	}

	@Test
	void leftAndRightAreAsTheViewerSeesThem() {
		// Wall facing north (-z): the viewer looks south, so their right is -x.
		List<Frame> frames = List.of(new Frame(5, 72, 0, 0, -1, Mark.X), new Frame(3, 70, 0, 0, -1, Mark.O),
				new Frame(4, 71, 0, 0, -1, Mark.EMPTY));
		Wall w = TicTacToeWall.read(frames, Buttons.NONE).orElseThrow();
		assertEquals(Board.parse("X../.../..O"), w.board());
		// Facing east (+x): the viewer looks west, right is -z.
		frames = List.of(new Frame(0, 72, 5, 1, 0, Mark.X), new Frame(0, 70, 3, 1, 0, Mark.O));
		assertEquals(Board.parse("X../.../..O"), TicTacToeWall.read(frames, Buttons.NONE).orElseThrow().board());
		// Facing south (+z): right is +x.
		frames = List.of(new Frame(3, 72, 0, 0, 1, Mark.X), new Frame(5, 70, 0, 0, 1, Mark.O));
		assertEquals(Board.parse("X../.../..O"), TicTacToeWall.read(frames, Buttons.NONE).orElseThrow().board());
		// Facing west (-x): right is +z.
		frames = List.of(new Frame(0, 72, 3, -1, 0, Mark.X), new Frame(0, 70, 5, -1, 0, Mark.O));
		assertEquals(Board.parse("X../.../..O"), TicTacToeWall.read(frames, Buttons.NONE).orElseThrow().board());
	}

	@Test
	void cellPositionsCoverEmptySquaresToo() {
		Wall w = TicTacToeWall.read(wall("X../.O./..X", 0, -1, 10, 70, -20, false), Buttons.NONE).orElseThrow();
		// Facing north: right is -x, so square 0 is at x 10, square 2 at x 8; rows go down from y 70.
		assertEquals(10, w.x(0));
		assertEquals(70, w.y(0));
		assertEquals(-20, w.z(0));
		assertEquals(9, w.x(1));
		assertEquals(8, w.x(2));
		assertEquals(69, w.y(5));
		assertEquals(68, w.y(7));
		assertEquals(9, w.x(7));
		assertEquals(-20, w.z(7));
		Wall e = TicTacToeWall.read(wall("X../.O./..X", -1, 0, 4, 70, 30, false), Buttons.NONE).orElseThrow();
		assertEquals(4, e.x(5));
		assertEquals(32, e.z(5)); // facing west: right is +z
	}

	@Test
	void sparseFramesThatFixTheGridAreEnough() {
		// Only the two diagonal corners: the span is 3×3, so the grid is known.
		assertTrue(TicTacToeWall.read(wall("X../.../..O", 0, 1, 0, 64, 0, false), Buttons.NONE).isPresent());
	}

	@Test
	void framesThatDontFixTheGridGiveNothing() {
		// Two marks in one row: the rows aren't known.
		assertTrue(TicTacToeWall.read(wall("XO./.../...", 0, 1, 0, 64, 0, false), Buttons.NONE).isEmpty());
		// One mark.
		assertTrue(TicTacToeWall.read(wall(".../.X./...", 0, 1, 0, 64, 0, false), Buttons.NONE).isEmpty());
		assertTrue(TicTacToeWall.read(List.of(), Buttons.NONE).isEmpty());
	}

	@Test
	void strayFramesGiveNothing() {
		List<Frame> frames = new ArrayList<>(wall("X../.O./..X", 0, -1, 10, 70, -20, true));
		frames.add(new Frame(11, 70, -20, 0, -1, Mark.X)); // a fourth column
		assertTrue(TicTacToeWall.read(frames, Buttons.NONE).isEmpty());
		frames = new ArrayList<>(wall("X../.O./..X", 0, -1, 10, 70, -20, true));
		frames.add(new Frame(10, 71, -20, 0, -1, Mark.X)); // a fourth row
		assertTrue(TicTacToeWall.read(frames, Buttons.NONE).isEmpty());
		frames = new ArrayList<>(wall("X../.O./..X", 0, -1, 10, 70, -20, true));
		frames.add(new Frame(10, 70, -20, 0, -1, Mark.O)); // two frames in one block
		assertTrue(TicTacToeWall.read(frames, Buttons.NONE).isEmpty());
	}

	@Test
	void aFrameOffTheWallOrFacingAwayIsLeftOut() {
		for (Frame other : List.of(new Frame(9, 69, -21, 0, -1, Mark.O), new Frame(9, 69, -20, 0, 1, Mark.O))) {
			List<Frame> frames = new ArrayList<>(wall("X../.O./..X", 0, -1, 10, 70, -20, false));
			frames.add(other);
			assertEquals(Board.parse("X../.O./..X"), TicTacToeWall.read(frames, Buttons.NONE).orElseThrow().board());
		}
	}

	@Test
	void floorAndCeilingFramesGiveNothing() {
		assertTrue(TicTacToeWall.read(List.of(new Frame(0, 0, 0, 0, 0, Mark.X)), Buttons.NONE).isEmpty());
		assertTrue(TicTacToeWall.read(List.of(new Frame(0, 0, 0, 1, 1, Mark.X)), Buttons.NONE).isEmpty());
	}

	@Test
	void unreadableMapGivesNothing() {
		List<Frame> frames = new ArrayList<>(wall("X../.O./..X", 0, -1, 10, 70, -20, false));
		frames.add(new Frame(9, 70, -20, 0, -1, null));
		assertTrue(TicTacToeWall.read(frames, Buttons.NONE).isEmpty());
	}

	private static final int[][] FACINGS = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};

	/** The block of {@code cell} on a wall facing (dx, dz) with square 0 at x 10, y 72, z -20; row and column may lie outside. */
	private static List<Integer> block(int col, int row, int dx, int dz) {
		return List.of(10 + col * dz, 72 - row, -20 - col * dx, dx, dz);
	}

	/** Stone buttons on every empty square of {@code board}, as NoammAddons finds them, and on the {@code extra} blocks. */
	private static Buttons buttons(String board, int dx, int dz, List<List<Integer>> extra) {
		Board b = Board.parse(board);
		Set<List<Integer>> at = new HashSet<>(extra);
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (b.at(cell) == Mark.EMPTY) at.add(block(cell % 3, cell / 3, dx, dz));
		}
		return (x, y, z, fx, fz) -> at.contains(List.of(x, y, z, fx, fz));
	}

	private static List<Frame> marks(String board, int dx, int dz) {
		return wall(board, dx, dz, 10, 72, -20, false);
	}

	@Test
	void oneMarkAndTheButtonsGiveTheGridOnEverySquareAndFacing() {
		for (int[] f : FACINGS) {
			for (int cell = 0; cell < Board.CELLS; cell++) {
				Board b = Board.EMPTY.with(cell, Mark.X);
				Wall w = TicTacToeWall.read(marks(b.toString(), f[0], f[1]), buttons(b.toString(), f[0], f[1], List.of()))
						.orElseThrow();
				assertEquals(b, w.board());
				assertEquals(List.of(w.x(0), w.y(0), w.z(0), f[0], f[1]), block(0, 0, f[0], f[1]));
				assertEquals(List.of(w.x(8), w.y(8), w.z(8), f[0], f[1]), block(2, 2, f[0], f[1]));
			}
		}
	}

	@Test
	void aSquareWithoutButtonOrFrameLeavesTheGridKnown() {
		// Just clicked: the button is gone and the frame isn't there yet.
		Wall w = TicTacToeWall.read(marks("X../.../...", 0, 1), buttons("X../.O./...", 0, 1, List.of())).orElseThrow();
		assertEquals(Board.parse("X../.../..."), w.board());
	}

	@Test
	void aButtonBesideTheBoardDoesNotMoveIt() {
		for (int[] f : FACINGS) {
			Buttons stray = buttons("X../.../...", f[0], f[1], List.of(block(-1, 0, f[0], f[1]), block(0, -1, f[0], f[1])));
			assertEquals(Board.parse("X../.../..."),
					TicTacToeWall.read(marks("X../.../...", f[0], f[1]), stray).orElseThrow().board());
		}
	}

	@Test
	void buttonsThatFitTwoGridsGiveNothing() {
		List<List<Integer>> fourth = List.of(block(3, 0, 0, 1), block(3, 1, 0, 1), block(3, 2, 0, 1));
		assertTrue(TicTacToeWall.read(marks(".X./.../...", 0, 1), buttons(".X./.../...", 0, 1, fourth)).isEmpty());
	}

	@Test
	void buttonsOnAnotherWallDoNotCount() {
		assertTrue(TicTacToeWall.read(marks("X../.../...", 0, 1), buttons("X../.../...", 0, -1, List.of())).isEmpty());
	}

	@Test
	void buttonsAloneAreNoBoard() {
		assertTrue(TicTacToeWall.read(List.of(), buttons(".../.../...", 0, 1, List.of())).isEmpty());
	}

	@Test
	void mapsOnAnotherWallDoNotHideTheBoard() {
		List<Frame> frames = new ArrayList<>();
		frames.add(new Frame(14, 71, -16, -1, 0, null)); // first in the list, and its map isn't loaded
		frames.add(new Frame(12, 71, -25, 0, 1, Mark.EMPTY)); // same way round, another plane
		frames.addAll(marks("X../.../...", 0, 1));
		assertEquals(Board.parse("X../.../..."),
				TicTacToeWall.read(frames, buttons("X../.../...", 0, 1, List.of())).orElseThrow().board());
	}

	@Test
	void twoBoardsGiveNothing() {
		List<Frame> frames = new ArrayList<>(wall("X../.O./..X", 0, 1, 0, 64, 0, false));
		frames.addAll(wall("X../.O./..X", 0, -1, 0, 64, 9, false));
		assertTrue(TicTacToeWall.read(frames, Buttons.NONE).isEmpty());
	}
}
