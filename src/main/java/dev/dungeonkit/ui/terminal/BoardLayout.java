package dev.dungeonkit.ui.terminal;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.ui.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where a {@link Board} goes on screen, in GUI pixels (docs/DESIGN.md "Terminal board"): a frame centred on the screen with a
 * header on top and the tiles under it. Tiles are scaled down rather than clipped when the screen is small, never overlap,
 * and {@link #tileAt} finds the one under the mouse (a gap between tiles is no tile).
 *
 * @param frame the whole board, header included
 * @param header the title strip inside the frame
 * @param grid the tiles' area
 * @param tile a tile's side
 * @param gap the space between two tiles
 * @param placed every tile with its rectangle, in the board's order
 */
public record BoardLayout(Rect frame, Rect header, Rect grid, int tile, int gap, List<Placed> placed) {
	/** The "Size" option's default: tiles 1.5 times the base. */
	public static final double DEFAULT_SIZE = 1.5;
	public static final double MIN_SIZE = 0.75, MAX_SIZE = 2.5;
	/** Smallest tile before the board would rather not shrink further: still a number on it. */
	public static final int MIN_TILE = 10;
	/** Space kept free round the board. */
	public static final int MARGIN = 6;
	/** A flat slab's header: the 16 px sigil between the frame's top edge and the 1 px hairline. */
	static final int VIGIL_HEADER = 18;

	public BoardLayout {
		placed = List.copyOf(placed);
	}

	/** A tile and where it is drawn. */
	public record Placed(Tile tile, Rect rect) {}

	/** Sizes of the board in one look at size 1: tile, gap, header, padding round the tiles. */
	public record Measures(int tile, int gap, int header, int pad) {}

	/**
	 * Per look: Cryptlight's slab has a lintel header and roomy gaps; Vigil's flat slab a slim header; a lines theme
	 * (Competitive) a plain title line and tight tiles. A pack goes by its style, its padding by {@code padX}.
	 */
	public static Measures measures(Look look) {
		int padX = look.spec().padX();
		if (look.plain()) return new Measures(18, 2, 11, Math.max(2, padX));
		if (look.flat()) return new Measures(20, 2, VIGIL_HEADER, Math.max(2, padX));
		return new Measures(20, 3, 18, padX + 2);
	}

	/**
	 * Lays {@code board} out on a {@code screenW}×{@code screenH} screen.
	 *
	 * @param size the "Size" option ({@link #MIN_SIZE}–{@link #MAX_SIZE}), clamped
	 * @param headerTextW how wide the header's text is (title and progress), so the frame is never narrower
	 */
	public static BoardLayout of(Board board, Look look, int screenW, int screenH, double size, int headerTextW) {
		Measures m = measures(look);
		double s = Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
		int tile = (int) Math.round(m.tile() * s);
		int gap = gapFor(m, tile);
		while (tile > MIN_TILE && !fits(board, m, tile, gap, screenW, screenH, headerTextW)) {
			tile--;
			gap = gapFor(m, tile);
		}
		int gridW = board.cols() * tile + (board.cols() - 1) * gap;
		int gridH = board.rows() * tile + (board.rows() - 1) * gap;
		int frameW = Math.max(gridW, headerTextW) + 2 * m.pad();
		int frameH = m.header() + gridH + 2 * m.pad();
		int fx = (screenW - frameW) / 2;
		int fy = (screenH - frameH) / 2;
		Rect frame = new Rect(fx, fy, frameW, frameH);
		Rect header = new Rect(fx, fy, frameW, m.header());
		Rect grid = new Rect(fx + (frameW - gridW) / 2, fy + m.header() + m.pad(), gridW, gridH);
		List<Placed> placed = new ArrayList<>();
		for (Tile t : board.tiles()) {
			placed.add(new Placed(t, new Rect(grid.x() + t.col() * (tile + gap), grid.y() + t.row() * (tile + gap), tile,
					tile)));
		}
		return new BoardLayout(frame, header, grid, tile, gap, placed);
	}

	/** The same layout moved by {@code dx}, {@code dy}: room kept above or below the board for something else. */
	public BoardLayout moved(int dx, int dy) {
		List<Placed> out = new ArrayList<>(placed.size());
		for (Placed p : placed) out.add(new Placed(p.tile(), shift(p.rect(), dx, dy)));
		return new BoardLayout(shift(frame, dx, dy), shift(header, dx, dy), shift(grid, dx, dy), tile, gap, out);
	}

	private static Rect shift(Rect r, int dx, int dy) {
		return new Rect(r.x() + dx, r.y() + dy, r.w(), r.h());
	}

	/** The tile under the mouse; empty over a gap, the header or outside. */
	public Optional<Tile> tileAt(double x, double y) {
		for (Placed p : placed) {
			if (p.rect().contains(x, y)) return Optional.of(p.tile());
		}
		return Optional.empty();
	}

	/** The gap keeps its share of the tile as tiles grow or shrink, at least 1 px. */
	private static int gapFor(Measures m, int tile) {
		return Math.max(1, (int) Math.round((double) m.gap() * tile / m.tile()));
	}

	private static boolean fits(Board board, Measures m, int tile, int gap, int screenW, int screenH, int headerTextW) {
		int w = Math.max(board.cols() * tile + (board.cols() - 1) * gap, headerTextW) + 2 * m.pad();
		int h = m.header() + board.rows() * tile + (board.rows() - 1) * gap + 2 * m.pad();
		return w <= screenW - 2 * MARGIN && h <= screenH - 2 * MARGIN;
	}
}
