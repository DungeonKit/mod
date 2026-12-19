package dev.dungeonkit.ui;

/**
 * A box outlined in the world (docs/DESIGN.md "World highlights"): a {@link #OUTLINE_WIDTH}px outline in a token colour
 * plus the same colour at {@link Theme#HIGHLIGHT_FILL_ALPHA} as fill. Coordinates are world blocks. Pure data: the
 * {@code mc} layer draws it, depth-tested (never through walls).
 *
 * <p>An outline-only box ({@code fill == 0}) is the secondary style: it marks something "not this one" (a wrong chest)
 * so the difference never rests on colour alone.
 *
 * <p>A box on something that moves carries how far it moved over the last tick ({@code dx, dy, dz}); the renderer
 * draws it {@link #lag} of that motion behind, so it glides with the mob between ticks instead of stepping 20 times a
 * second. Fixed boxes (chests, frames) have no motion.
 */
public record WorldHighlight(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int outline,
		int fill, double dx, double dy, double dz) {
	/** Outline width in pixels. */
	public static final float OUTLINE_WIDTH = 2f;

	/** A box that doesn't move. */
	public WorldHighlight(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int outline,
			int fill) {
		this(minX, minY, minZ, maxX, maxY, maxZ, outline, fill, 0, 0, 0);
	}

	/** A chest's model is inset 1/16 on each side and 14/16 tall; the box hugs it instead of the full block. */
	static final double CHEST_INSET = 1 / 16.0;
	static final double CHEST_HEIGHT = 14 / 16.0;

	/** The chest at block x, y, z in {@code colour}; {@code filled} adds the 12% fill (the primary style). */
	public static WorldHighlight chest(int x, int y, int z, int colour, boolean filled) {
		return new WorldHighlight(x + CHEST_INSET, y, z + CHEST_INSET, x + 1 - CHEST_INSET, y + CHEST_HEIGHT,
				z + 1 - CHEST_INSET, colour, filled ? Theme.argb(Theme.HIGHLIGHT_FILL_ALPHA, colour) : 0);
	}

	/** A full block's box is this much bigger on each side, so it shows in front of the block's own faces. */
	static final double BLOCK_GROW = 0.01;

	/** The full block x, y, z, outlined and filled in {@code colour}. */
	public static WorldHighlight block(int x, int y, int z, int colour) {
		return new WorldHighlight(x - BLOCK_GROW, y - BLOCK_GROW, z - BLOCK_GROW, x + 1 + BLOCK_GROW,
				y + 1 + BLOCK_GROW, z + 1 + BLOCK_GROW, colour, Theme.argb(Theme.HIGHLIGHT_FILL_ALPHA, colour));
	}

	/** An item frame is 12/16 square (2/16 margin on each side). */
	static final double FRAME_INSET = 2 / 16.0;
	/** A button stands out 2/16, a frame 1/16; the box is a little deeper, so its face is in front of either. */
	static final double FRAME_DEPTH = 2 / 16.0 + 0.01;

	/**
	 * A flat box over the item frame or button on the wall in block x, y, z, facing (dx, dz) (exactly one of them ±1): as
	 * large as a frame, against the wall. Filled in {@code colour}.
	 */
	public static WorldHighlight wallSquare(int x, int y, int z, int dx, int dz, int colour) {
		if (Math.abs(dx) + Math.abs(dz) != 1) throw new IllegalArgumentException("facing " + dx + "," + dz);
		double minX = x + FRAME_INSET, maxX = x + 1 - FRAME_INSET;
		double minZ = z + FRAME_INSET, maxZ = z + 1 - FRAME_INSET;
		// The frame sits against the face of its block opposite to where it faces.
		if (dx > 0) {
			minX = x;
			maxX = x + FRAME_DEPTH;
		} else if (dx < 0) {
			minX = x + 1 - FRAME_DEPTH;
			maxX = x + 1;
		} else if (dz > 0) {
			minZ = z;
			maxZ = z + FRAME_DEPTH;
		} else {
			minZ = z + 1 - FRAME_DEPTH;
			maxZ = z + 1;
		}
		return new WorldHighlight(minX, y + FRAME_INSET, minZ, maxX, y + 1 - FRAME_INSET, maxZ, colour,
				Theme.argb(Theme.HIGHLIGHT_FILL_ALPHA, colour));
	}

	/** A blaze's hitbox: 0.6 blocks wide, 1.8 tall. */
	public static final double BLAZE_WIDTH = 0.6;
	public static final double BLAZE_HEIGHT = 1.8;

	/**
	 * A mob's box: {@code width} wide around its feet at x, y, z and {@code height} tall, in {@code colour};
	 * {@code filled} adds the 12% fill (the primary style), otherwise outline only.
	 */
	public static WorldHighlight mob(double x, double y, double z, double width, double height, int colour,
			boolean filled) {
		return mob(x, y, z, x, y, z, width, height, colour, filled);
	}

	/**
	 * A moving mob's box: as {@link #mob(double, double, double, double, double, int, boolean)} at its feet x, y, z
	 * now, carrying the motion from where its feet were one tick earlier (px, py, pz).
	 */
	public static WorldHighlight mob(double x, double y, double z, double px, double py, double pz, double width,
			double height, int colour, boolean filled) {
		double r = width / 2;
		return new WorldHighlight(x - r, y, z - r, x + r, y + height, z + r, colour,
				filled ? Theme.argb(Theme.HIGHLIGHT_FILL_ALPHA, colour) : 0, x - px, y - py, z - pz);
	}

	/** A {@link #band()} covers this much of its box's height, centred. */
	static final double BAND_HEIGHT = 0.1;

	/**
	 * A thin belt round the middle of this box, in its colour and with its motion: drawn on top of an outline-only box
	 * it marks a third kind by shape (filled, outline only, outline + band), so kinds never differ by colour alone.
	 */
	public WorldHighlight band() {
		double middle = (minY + maxY) / 2, half = (maxY - minY) * BAND_HEIGHT / 2;
		return new WorldHighlight(minX, middle - half, minZ, maxX, middle + half, maxZ, outline, fill, dx, dy, dz);
	}

	public boolean filled() {
		return fill != 0;
	}

	/** Whether this box moved over the last tick (the renderer interpolates it). */
	public boolean moving() {
		return dx != 0 || dy != 0 || dz != 0;
	}

	/**
	 * How much of the last tick's motion the box is drawn behind at {@code partialTick} (0 = start of the tick, 1 =
	 * the tick's end): {@code 1 - partialTick}, clamped to [0, 1]. Drawn at {@code min - lag * d}: at the start of a
	 * tick the box is where the mob was, at the end where it is, matching vanilla's entity interpolation.
	 */
	public static double lag(float partialTick) {
		if (!(partialTick > 0)) return 1; // also NaN
		return partialTick >= 1 ? 0 : 1 - partialTick;
	}
}
