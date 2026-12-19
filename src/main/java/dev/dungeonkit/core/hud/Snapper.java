package dev.dungeonkit.core.hud;

import java.util.List;

/**
 * Snapping for the HUD editor (docs/DESIGN.md "Screens"): a dragged rectangle's left edge, centre or right edge snaps to the screen
 * edges, the screen's centre line, or another element's edges or centre, when within {@link #THRESHOLD} pixels. Each
 * axis snaps on its own and reports the line it snapped to, so the editor can draw an accent guide there. With no line
 * in reach and a grid on, the position rounds to the grid instead. Holding Shift skips all of this (the caller just
 * doesn't call it).
 */
public final class Snapper {
	private Snapper() {}

	/** How close (GUI px) an edge has to be to a line to snap. */
	public static final int THRESHOLD = 4;
	/** {@link Snap#guideX()} / {@link Snap#guideY()} when that axis didn't snap to a line. */
	public static final int NONE = Integer.MIN_VALUE;

	/** Snapped top-left and the guide lines it snapped to ({@link #NONE} for none). */
	public record Snap(int x, int y, int guideX, int guideY) {
		public boolean hasGuideX() {
			return guideX != NONE;
		}

		public boolean hasGuideY() {
			return guideY != NONE;
		}
	}

	/**
	 * Snaps {@code moving} against the screen and {@code others} (not including itself). {@code grid} is the grid size
	 * in pixels, or 0 for no grid. The result stays on screen.
	 */
	public static Snap snap(Rect moving, int screenW, int screenH, List<Rect> others, int grid) {
		Axis ax = axis(moving.x(), moving.w(), screenW, others, true);
		Axis ay = axis(moving.y(), moving.h(), screenH, others, false);
		int x = ax.start(), guideX = ax.guide();
		int y = ay.start(), guideY = ay.guide();
		if (guideX == NONE && grid > 0) x = roundTo(x, grid);
		if (guideY == NONE && grid > 0) y = roundTo(y, grid);
		x = Math.max(0, Math.min(x, screenW - moving.w()));
		y = Math.max(0, Math.min(y, screenH - moving.h()));
		return new Snap(x, y, guideX, guideY);
	}

	private record Axis(int start, int guide) {}

	/** Best snap along one axis. Called per mouse move while dragging, not per frame. */
	private static Axis axis(int start, int size, int screen, List<Rect> others, boolean horizontal) {
		int bestDelta = THRESHOLD + 1;
		int bestLine = NONE;
		// Screen lines first, so on a tie the screen edge/centre wins over another element.
		int[] screenLines = {0, screen, screen / 2};
		for (int line : screenLines) {
			int d = nearest(start, size, line);
			if (Math.abs(d) < Math.abs(bestDelta)) {
				bestDelta = d;
				bestLine = line;
			}
		}
		for (Rect r : others) {
			int a = horizontal ? r.x() : r.y();
			int len = horizontal ? r.w() : r.h();
			for (int line : new int[] {a, a + len, a + len / 2}) {
				int d = nearest(start, size, line);
				if (Math.abs(d) < Math.abs(bestDelta)) {
					bestDelta = d;
					bestLine = line;
				}
			}
		}
		if (bestLine == NONE) return new Axis(start, NONE);
		return new Axis(start + bestDelta, bestLine);
	}

	/** Smallest move that puts the start, centre or end of [start, start+size) on {@code line}; out of reach if none. */
	private static int nearest(int start, int size, int line) {
		int best = THRESHOLD + 1;
		for (int point : new int[] {start, start + size / 2, start + size}) {
			int d = line - point;
			if (Math.abs(d) <= THRESHOLD && Math.abs(d) < Math.abs(best)) best = d;
		}
		return best;
	}

	private static int roundTo(int v, int grid) {
		return Math.floorDiv(v + grid / 2, grid) * grid;
	}
}
