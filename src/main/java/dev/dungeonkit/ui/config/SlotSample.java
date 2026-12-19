package dev.dungeonkit.ui.config;

import dev.dungeonkit.ui.SlotHighlight;
import java.util.List;

/**
 * Preview data for a feature that marks slots in a container GUI (docs/DESIGN.md "Preview"): a small piece of such a GUI,
 * {@code columns} wide, with the marks the feature would draw on it. A mark's slot is an index into {@code cells}. Pure
 * data: the {@code mc} layer turns item ids into items.
 *
 * @param caption which GUI this is a piece of, shown above it
 * @param board instead of slots, a terminal board drawn as the custom GUI draws it ({@code cells} and {@code marks} empty);
 *     {@code null} for a piece of a chest
 */
public record SlotSample(String caption, int columns, List<Cell> cells, List<SlotHighlight> marks, BoardSample board) {
	/**
	 * One slot.
	 *
	 * @param itemId registry id of the item in it
	 * @param count its stack count as drawn on the item, or {@code null} for none (vanilla draws no 1)
	 */
	public record Cell(String itemId, String count) {
		public static Cell of(String itemId, int count) {
			return new Cell(itemId, count == 1 ? null : Integer.toString(count));
		}
	}

	public SlotSample {
		if (columns < 1) throw new IllegalArgumentException("columns " + columns);
		cells = List.copyOf(cells);
		marks = List.copyOf(marks);
		for (SlotHighlight m : marks) {
			if (m.slot() < 0 || m.slot() >= cells.size()) throw new IllegalArgumentException("mark on slot " + m.slot());
		}
	}

	public SlotSample(String caption, int columns, List<Cell> cells, List<SlotHighlight> marks) {
		this(caption, columns, cells, marks, null);
	}

	/** A board instead of a piece of a chest. */
	public static SlotSample board(String caption, BoardSample board) {
		return new SlotSample(caption, 1, List.of(), List.of(), board);
	}

	public int rows() {
		return (cells.size() + columns - 1) / columns;
	}
}
