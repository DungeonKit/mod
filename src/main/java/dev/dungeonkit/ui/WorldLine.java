package dev.dungeonkit.ui;

/**
 * A straight line between two points in the world (a puzzle beam), {@link #WIDTH}px wide in a token colour. Pure data:
 * the {@code mc} layer draws it, depth-tested like {@link WorldHighlight}.
 */
public record WorldLine(double x1, double y1, double z1, double x2, double y2, double z2, int colour) {
	/** Same weight as a highlight's outline. */
	public static final float WIDTH = WorldHighlight.OUTLINE_WIDTH;
}
