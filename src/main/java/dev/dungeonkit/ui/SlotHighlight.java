package dev.dungeonkit.ui;

/**
 * A marked slot in a container GUI (docs/DESIGN.md "Slot highlight"): a 1px outline around the slot's 18px cell, plus a
 * light fill over the item for the primary style. Like {@link WorldHighlight}, outline only ({@code fill == 0}) is the
 * secondary style, so "click now" and "coming up" never differ by colour alone. Pure data; the {@code mc} layer knows
 * where the slot is on screen.
 *
 * @param slot index of the slot in the container
 * @param label short text in the item's top-left corner, on a small plate (vanilla keeps the bottom right for the stack
 *     count); {@code null} for none
 */
public record SlotHighlight(int slot, int outline, int fill, String label) {
	/** The whole cell, frame included: the item's 16px plus 1px on each side. Neighbouring cells touch, never overlap. */
	public static final int CELL = 18;
	/** How far the cell starts outside the item's top-left corner. */
	public static final int FRAME = 1;

	/** The item's own area inside the cell. */
	public static final int ITEM = CELL - 2 * FRAME;

	/**
	 * Where vanilla draws the stack count: from here to the item's bottom-right corner (two digits are 12px wide). The dark
	 * line leaves it free.
	 */
	public static final int COUNT_LEFT = 4, COUNT_TOP = 9;

	/** The label's plate, from the item's top-left corner: a digit's 7px plus 1px above and below. */
	public static final int LABEL_PLATE_HEIGHT = 9;
	/** Space between the plate's edge and its text. */
	public static final int LABEL_PAD = 1;

	public SlotHighlight(int slot, int outline, int fill) {
		this(slot, outline, fill, null);
	}

	/**
	 * A slot that takes more than one kind of click, labelled with what it still needs: "2" is two left clicks, "-1" one
	 * right click. All are due now, so all have the primary look; the sign carries the direction, not a colour.
	 */
	public static SlotHighlight counted(int slot, int clicks, int colour) {
		return new SlotHighlight(slot, colour, Theme.tint(colour), Integer.toString(clicks));
	}

	/** Plate width for a label measured by the font, whose width already ends in 1px of space. */
	public static int labelPlateWidth(int textWidth) {
		return LABEL_PAD + textWidth;
	}

	private static final float NEXT_ALPHA = 0.7f;
	private static final float LATER_ALPHA = 0.4f;

	/**
	 * The slot {@code rank} places from now in {@code colour}: 0 = now (outline and {@link Theme#TINT_ALPHA} fill),
	 * 1 = next (outline only), 2 and up = later (fainter outline).
	 */
	public static SlotHighlight ranked(int slot, int rank, int colour) {
		if (rank <= 0) return new SlotHighlight(slot, colour, Theme.tint(colour));
		return new SlotHighlight(slot, Theme.fade(colour, rank == 1 ? NEXT_ALPHA : LATER_ALPHA), 0);
	}

	public boolean filled() {
		return fill != 0;
	}

	/**
	 * Colour of the dark line just inside the outline. Glass panes are about as bright as {@link Theme#INFO} (contrast 1.1
	 * to 2.0), so the outline alone hardly shows on them. The line is as faint as its outline, which keeps now, next and
	 * later apart.
	 */
	public int line() {
		return Theme.fade(Theme.BG_PANEL, (outline >>> 24) / 255f);
	}
}
