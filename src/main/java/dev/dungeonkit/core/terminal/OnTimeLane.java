package dev.dungeonkit.core.terminal;

import java.util.List;

/**
 * Where "Click the button on time!" stands, read from the server's slots alone (never from a clock): the live lane is the
 * row of the lime button (the last one, if a quick click left an earlier one lime too), the target column is the magenta
 * pane's, the runner the lime pane in the live lane.
 *
 * <p>Facts: NoammAddons {@code floor7/terminals/impl/MelodyTerminal.kt} (CC0): magenta panes in row 0 and under the last lane, lanes in rows 1 to 3 (4 before an update) over columns 1 to 5, a
 * lime pane moving one column every 10 ticks, the buttons in column 7 (lime "Lock In Slot" for the live lane, red "Row Not
 * Active" for the others); a click on the live button while the lime pane is off the magenta column is wrong and holds the
 * pane for a moment.
 *
 * @param row container row of the live lane, -1 when none is live
 * @param target container column of the magenta pane, -1 when there is none
 * @param runner container column of the lime pane in the live lane, -1 when there is none
 */
public record OnTimeLane(int row, int target, int runner) {
	public static final OnTimeLane NONE = new OnTimeLane(-1, -1, -1);
	public static final String MAGENTA_PANE = "magenta_stained_glass_pane";
	static final String LIME_PANE = "lime_stained_glass_pane";
	static final String LIME_BUTTON = "lime_terracotta";
	/** The button's column. */
	public static final int BUTTON_COLUMN = 7;

	public static OnTimeLane of(List<TerminalSlot> slots) {
		int row = -1, target = -1, runner = -1;
		for (TerminalSlot s : slots) {
			if (s.path().equals(LIME_BUTTON) && s.index() % 9 == BUTTON_COLUMN) row = s.index() / 9;
			if (target < 0 && s.path().equals(MAGENTA_PANE)) target = s.index() % 9;
		}
		for (TerminalSlot s : slots) {
			if (s.index() / 9 == row && s.path().equals(LIME_PANE)) runner = s.index() % 9;
		}
		return new OnTimeLane(row, target, runner);
	}

	/** The runner stands in the target column: the moment to click the button. */
	public boolean now() {
		return runner >= 0 && runner == target;
	}

	/** The live lane's button slot, -1 when no lane is live. */
	public int button() {
		return row < 0 ? -1 : row * 9 + BUTTON_COLUMN;
	}
}
