package dev.dungeonkit.ui;

/**
 * The brand on a screen's lintel (docs/DESIGN.md "Identity"): the mark, then the wordmark at {@link Theme#DISPLAY_SCALE} in two
 * colours. Offsets are from the slab's corner, the same on every screen.
 */
public final class Brand {
	private Brand() {}

	public static final String DUNGEON = "Dungeon";
	public static final String KIT = "Kit";
	/** Height of a lintel that carries the brand. */
	public static final int HEIGHT = 28;
	public static final int MARK_X = 7, MARK_Y = 7;
	public static final int TEXT_X = 28, TEXT_Y = 8;
}
