package dev.dungeonkit.ui;

/**
 * Pill / badge metrics (docs/DESIGN.md "Components"): a short label in full colour on the same colour at 20%. Class tags, "PB", "S+".
 */
public final class Pill {
	private Pill() {}

	/** Height of a pill: one text line. */
	public static final int HEIGHT = Theme.LINE_HEIGHT;

	/** Text top inside a pill: the 8px glyphs sit centred in the {@link #HEIGHT} plate. */
	public static final int TEXT_Y = 1;

	/** Width of a pill whose text is {@code textWidth} pixels wide. */
	public static int width(int textWidth) {
		return Math.max(0, textWidth) + Theme.PILL_PAD_X * 2;
	}

	/** Background colour of a pill drawn in {@code colour}. */
	public static int background(int colour) {
		return Theme.tint(colour);
	}
}
