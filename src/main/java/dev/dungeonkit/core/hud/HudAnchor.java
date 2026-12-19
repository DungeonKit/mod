package dev.dungeonkit.core.hud;

/**
 * The corner, edge midpoint or centre a HUD element's position is measured from (docs/DESIGN.md "Screens"). Storing the offset from
 * the nearest of these, instead of from the top-left, keeps a layout in place when the window size or GUI scale
 * changes: a panel near the right edge stays near the right edge.
 */
public enum HudAnchor {
	TOP_LEFT(0, 0), TOP(1, 0), TOP_RIGHT(2, 0),
	LEFT(0, 1), CENTRE(1, 1), RIGHT(2, 1),
	BOTTOM_LEFT(0, 2), BOTTOM(1, 2), BOTTOM_RIGHT(2, 2);

	/** 0 = measured from the left edge, 1 = from the centre line, 2 = from the right edge. */
	private final int column;
	/** 0 = from the top edge, 1 = from the middle line, 2 = from the bottom edge. */
	private final int row;

	HudAnchor(int column, int row) {
		this.column = column;
		this.row = row;
	}

	public int column() {
		return column;
	}

	public int row() {
		return row;
	}

	public static HudAnchor of(int column, int row) {
		for (HudAnchor a : values()) {
			if (a.column == column && a.row == row) return a;
		}
		throw new IllegalArgumentException("No anchor at " + column + "," + row);
	}

	/**
	 * Which third of the screen a point falls in along one axis: 0, 1 or 2. Used to pick the nearest anchor for an
	 * element's centre.
	 */
	static int third(int centre, int size) {
		if (size <= 0) return 0;
		if (centre * 3 < size) return 0;
		if (centre * 3 >= size * 2) return 2;
		return 1;
	}
}
