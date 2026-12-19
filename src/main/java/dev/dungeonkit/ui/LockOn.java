package dev.dungeonkit.ui;

import dev.dungeonkit.ui.draw.DrawGeometry;

/**
 * The lock-on brackets (docs/DESIGN.md "World highlights"): four corner brackets a few pixels outside a target's box as
 * seen on screen. Pure geometry in whole pixels; the {@code mc} layer works out the box on screen and draws the rectangles.
 *
 * <p>The brackets stay square to the screen, so every line is a whole pixel wide (the reticle that inspired them turns and
 * glows; ours only breathes, by one pixel, slowly: docs/DESIGN.md "Motion"). With motion off (Reduce motion, a theme
 * without motion) they stand still at {@link #GAP}.
 *
 * <p>Coordinates are pixels with y down; a box is {@code [x0, x1) × [y0, y1)}.
 */
public final class LockOn {
	private LockOn() {}

	/** Pixels between the box and the brackets' inner edge, at most (a box near enough to be large on screen). */
	public static final int GAP = 3;
	/** The gap at least: a far mob's box is a few pixels wide, and a full gap would set the brackets a body's width off it. */
	public static final int MIN_GAP = 1;
	/** How far the brackets breathe out at most; never more than {@link Theme#MOTION_SLIDE}. */
	public static final int BREATH = 1;
	/** One breath, out and back, in milliseconds: slow enough to read as still at a glance. */
	public static final int BREATH_MS = 2400;
	/** Line width in pixels. */
	public static final int LINE = 1;
	/** An arm is a quarter of the shorter side of the brackets' square, within these bounds. */
	public static final int MIN_ARM = 3;
	public static final int MAX_ARM = 10;

	/** The smallest pixel box that holds {@code [minX, maxX] × [minY, maxY]}: edges rounded outwards. */
	public static int[] enclose(double minX, double minY, double maxX, double maxY) {
		return new int[] {(int) Math.floor(minX), (int) Math.floor(minY), (int) Math.ceil(maxX), (int) Math.ceil(maxY)};
	}

	/** How far out the brackets breathe at {@code nowMs}: 0 or {@link #BREATH}, in whole pixels; always 0 without motion. */
	public static int breath(long nowMs, boolean motion) {
		if (!motion) return 0;
		long phase = Math.floorMod(nowMs, BREATH_MS);
		// Half the breath out, half back: a whole-pixel step twice per breath, never a sub-pixel shimmer.
		return phase < BREATH_MS / 2 ? 0 : BREATH;
	}

	/**
	 * The gap round a box {@code w × h} pixels: a sixth of its shorter side within {@link #MIN_GAP}..{@link #GAP}. At 20 blocks a
	 * mob is about 6 GUI px wide at GUI scale 4 and gets 1 px, so the brackets hug it instead of standing out by its own width
	 * (and into its name tag); from about 18 px across it is the full {@link #GAP}.
	 */
	public static int gap(int w, int h) {
		return Math.clamp(Math.round(Math.min(w, h) / 6f), MIN_GAP, GAP);
	}

	/** An arm's length for brackets {@code w × h} pixels across (outer size). */
	public static int arm(int w, int h) {
		int quarter = Math.round(Math.min(w, h) / 4f);
		return Math.clamp(quarter, MIN_ARM, Math.max(MIN_ARM, Math.min(MAX_ARM, Math.min(w, h) / 2)));
	}

	/**
	 * The four brackets round the box {@code [x0, x1) × [y0, y1)} as eight rectangles (an arm across and an arm down per
	 * corner, the corner pixel in the one across), in {@code argb}. Nothing for an empty box.
	 */
	public static void brackets(DrawGeometry.FillSink out, int x0, int y0, int x1, int y1, long nowMs, boolean motion,
			int argb) {
		if (x1 <= x0 || y1 <= y0) return;
		int g = gap(x1 - x0, y1 - y0) + breath(nowMs, motion);
		int l = x0 - g - LINE, t = y0 - g - LINE, r = x1 + g + LINE, b = y1 + g + LINE;
		int a = arm(r - l, b - t);
		// Top left, top right, bottom left, bottom right: across (with the corner), then down.
		out.fill(l, t, l + a, t + LINE, argb);
		out.fill(l, t + LINE, l + LINE, t + a, argb);
		out.fill(r - a, t, r, t + LINE, argb);
		out.fill(r - LINE, t + LINE, r, t + a, argb);
		out.fill(l, b - LINE, l + a, b, argb);
		out.fill(l, b - a, l + LINE, b - LINE, argb);
		out.fill(r - a, b - LINE, r, b, argb);
		out.fill(r - LINE, b - a, r, b - LINE, argb);
	}
}
