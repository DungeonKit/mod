package dev.dungeonkit.core.puzzle.tictactoe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Maps the item frames and buttons on the puzzle wall to a {@link Board}. Pure Java: the caller lists the frames near
 * the player that hold a map, with the block they hang in, the direction they face and what the map shows, and answers
 * where there are stone buttons.
 *
 * <p>On Hypixel only a played square has a frame; an empty one has a stone button in the same block (NoammAddons,
 * features/impl/dungeon/solvers/puzzles/TicTacToeSolver.kt). So the bot's first mark and eight buttons fix the grid.
 * Without buttons the frames have to span three columns and three rows. Left and right are as seen by a player facing
 * the wall. Whatever fits no grid, or more than one, gives no board: it never guesses. A frame with a blank map counts
 * towards the grid as an empty square; one whose map can't be read yet makes its whole wall wait.
 */
public final class TicTacToeWall {
	private TicTacToeWall() {}

	/** Item frames are looked for within this many blocks of the player. */
	public static final int SEARCH_RADIUS = 12;
	/** Ticks between two reads of the wall while the puzzle is open (a quarter of a second). */
	public static final int RESCAN_TICKS = 5;

	/**
	 * One item frame: the block it hangs in, the direction it faces as x/z steps (exactly one of {@code dx}, {@code dz}
	 * is ±1, the other 0; frames on floors or ceilings don't count) and the mark its map shows.
	 */
	public record Frame(int x, int y, int z, int dx, int dz, Mark mark) {}

	/** Where the stone buttons are: one on the wall in block x, y, z, facing (dx, dz) like a {@link Frame}. */
	@FunctionalInterface
	public interface Buttons {
		Buttons NONE = (x, y, z, dx, dz) -> false;

		boolean at(int x, int y, int z, int dx, int dz);
	}

	/** A read wall: the board, plus where each square's frame block is and which way the wall faces. */
	public record Wall(Board board, int dx, int dz, int[] xs, int[] ys, int[] zs) {
		/** Block x/y/z of {@code cell}'s frame (for an empty square its button). */
		public int x(int cell) {
			return xs[cell];
		}

		public int y(int cell) {
			return ys[cell];
		}

		public int z(int cell) {
			return zs[cell];
		}
	}

	/**
	 * The board, or empty when the frames and buttons don't make exactly one. Frames on another wall nearby are no
	 * hindrance, whatever they show.
	 */
	public static Optional<Wall> read(List<Frame> frames, Buttons buttons) {
		List<List<Frame>> walls = new ArrayList<>();
		for (Frame f : frames) {
			List<Frame> same = null;
			for (List<Frame> w : walls) if (sameWall(w.get(0), f)) same = w;
			if (same == null) walls.add(same = new ArrayList<>());
			same.add(f);
		}
		Wall found = null;
		for (List<Frame> w : walls) {
			Optional<Wall> read = readOne(w, buttons);
			if (read.isEmpty()) continue;
			if (found != null) return Optional.empty();
			found = read.get();
		}
		return Optional.ofNullable(found);
	}

	private static boolean sameWall(Frame a, Frame b) {
		return a.dx() == b.dx() && a.dz() == b.dz() && (a.dx() != 0 ? a.x() == b.x() : a.z() == b.z());
	}

	/** How far right a frame is for a player looking at the wall (facing -dx, -dz), whose right is (dz, -dx). */
	private static int right(Frame f) {
		return f.x() * f.dz() - f.z() * f.dx();
	}

	private static Optional<Wall> readOne(List<Frame> frames, Buttons buttons) {
		int minU = Integer.MAX_VALUE, maxU = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		for (Frame f : frames) {
			if (f.mark() == null) return Optional.empty();
			minU = Math.min(minU, right(f));
			maxU = Math.max(maxU, right(f));
			minY = Math.min(minY, f.y());
			maxY = Math.max(maxY, f.y());
		}
		// Frames further apart fit no grid: neither this loop nor the span below takes them.
		// First choice: the one grid around the frames in which every square is a frame or a button.
		Wall full = null;
		for (int left = maxU - Board.SIZE + 1; left <= minU; left++) {
			for (int top = minY + Board.SIZE - 1; top >= maxY; top--) {
				Wall w = grid(frames, left, top);
				if (w == null) return Optional.empty(); // two frames in one block
				if (!full(w, buttons)) continue;
				if (full != null) return Optional.empty();
				full = w;
			}
		}
		if (full != null) return Optional.of(full);
		// A square can be bare for a moment after a click: then frames and buttons together have to span three by three.
		Frame first = frames.get(0);
		int u0 = minU, u1 = maxU, y0 = minY, y1 = maxY;
		for (int u = maxU - Board.SIZE + 1; u < minU + Board.SIZE; u++) {
			for (int y = maxY - Board.SIZE + 1; y < minY + Board.SIZE; y++) {
				if (!buttons.at(x(first, u), y, z(first, u), first.dx(), first.dz())) continue;
				u0 = Math.min(u0, u);
				u1 = Math.max(u1, u);
				y0 = Math.min(y0, y);
				y1 = Math.max(y1, y);
			}
		}
		if (u1 - u0 != Board.SIZE - 1 || y1 - y0 != Board.SIZE - 1) return Optional.empty();
		return Optional.of(grid(frames, u0, y1));
	}

	/** Block x of the wall of {@code f}, {@code u} to the right ({@link #right}). */
	private static int x(Frame f, int u) {
		return f.dz() != 0 ? u * f.dz() : f.x();
	}

	private static int z(Frame f, int u) {
		return f.dx() != 0 ? -u * f.dx() : f.z();
	}

	/** The frames, all inside, on the grid with this top left square; {@code null} when two share a block. */
	private static Wall grid(List<Frame> frames, int left, int top) {
		Mark[] cells = new Mark[Board.CELLS];
		for (Frame f : frames) {
			int cell = (top - f.y()) * Board.SIZE + right(f) - left;
			if (cells[cell] != null) return null;
			cells[cell] = f.mark();
		}
		Frame first = frames.get(0);
		int[] xs = new int[Board.CELLS], ys = new int[Board.CELLS], zs = new int[Board.CELLS];
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (cells[cell] == null) cells[cell] = Mark.EMPTY;
			int u = left + cell % Board.SIZE;
			xs[cell] = x(first, u);
			ys[cell] = top - cell / Board.SIZE;
			zs[cell] = z(first, u);
		}
		return new Wall(Board.of(cells), first.dx(), first.dz(), xs, ys, zs);
	}

	/** Whether every square without a mark has its button (a blank map counts as bare). */
	private static boolean full(Wall w, Buttons buttons) {
		for (int cell = 0; cell < Board.CELLS; cell++) {
			if (w.board().at(cell) == Mark.EMPTY && !buttons.at(w.x(cell), w.y(cell), w.z(cell), w.dx(), w.dz())) return false;
		}
		return true;
	}
}
