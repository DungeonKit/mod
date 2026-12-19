package dev.dungeonkit.core.terminal.board;

import dev.dungeonkit.core.terminal.SameColourTarget;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSolver;
import dev.dungeonkit.core.terminal.TerminalTitle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Whole terminal containers for tests, one per kind, laid out as Hypixel does (grids as in NoammAddons
 * features/impl/floor7/terminals: order 7×2 in a 4-row chest, panes 5×3 and same colour 3×3 in 5 rows, starts-with 7×3 in 5
 * rows, colours 7×4 in 6 rows; the on-time layout is synthetic). Everything else is the black filler.
 */
public final class Boards {
	private Boards() {}

	public static final String IN_ORDER = "Click in order!";
	public static final String PANES = "Correct all the panes!";
	public static final String SAME = "Change all to same color!";
	public static final String STARTS = "What starts with: 'A'?";
	public static final String SELECT = "Select all the LIGHT BLUE items!";
	public static final String ON_TIME = "Click the button on time!";

	public static TerminalSlot pane(int index, String colour, int count) {
		return new TerminalSlot(index, "minecraft:" + colour + "_stained_glass_pane", "", count, false);
	}

	public static TerminalSlot item(int index, String id, String name, boolean glint) {
		return new TerminalSlot(index, "minecraft:" + id, name, 1, glint);
	}

	public static TerminalTitle title(String raw) {
		return TerminalTitle.parse(raw).orElseThrow();
	}

	/** {@code rows} rows of filler with {@code grid} slots (from 0, row-major in the given grid) replaced. */
	static List<TerminalSlot> filler(int rows) {
		List<TerminalSlot> out = new ArrayList<>();
		for (int i = 0; i < rows * 9; i++) out.add(pane(i, "black", 1));
		return out;
	}

	/** Slots of a {@code w}×{@code h} grid centred in the chest from row 1, like NoammAddons' simulator. */
	public static List<Integer> grid(int w, int h) {
		List<Integer> out = new ArrayList<>();
		int start = (9 - w) / 2;
		for (int r = 0; r < h; r++) {
			for (int c = 0; c < w; c++) out.add((r + 1) * 9 + start + c);
		}
		return out;
	}

	/** "Click in order!" with the first {@code done} numbers lime; number n sits in grid slot (n * 5) % 14. */
	public static List<TerminalSlot> inOrder(int done) {
		List<TerminalSlot> slots = filler(4);
		List<Integer> grid = grid(7, 2);
		for (int n = 1; n <= 14; n++) {
			int slot = grid.get(n * 5 % 14);
			slots.set(slot, pane(slot, n <= done ? "lime" : "red", n));
		}
		return slots;
	}

	/** "Correct all the panes!": every third grid slot lime, the rest red. */
	public static List<TerminalSlot> panes() {
		List<TerminalSlot> slots = filler(5);
		List<Integer> grid = grid(5, 3);
		for (int i = 0; i < grid.size(); i++) slots.set(grid.get(i), pane(grid.get(i), i % 3 == 0 ? "lime" : "red", 1));
		return slots;
	}

	/** "Change all to same color!": the 3×3 in the five cycle colours. */
	public static List<TerminalSlot> same() {
		String[] colours = {"red", "orange", "yellow", "green", "blue", "red", "red", "green", "red"};
		List<TerminalSlot> slots = filler(5);
		List<Integer> grid = grid(3, 3);
		for (int i = 0; i < grid.size(); i++) slots.set(grid.get(i), pane(grid.get(i), colours[i], 1));
		return slots;
	}

	/** "What starts with: 'A'?": apples and arrows among others, one arrow already clicked, one bone clicked by mistake. */
	public static List<TerminalSlot> starts() {
		String[][] items = {{"apple", "Apple"}, {"bone", "Bone"}, {"arrow", "Arrow"}, {"cake", "Cake"},
				{"anvil", "Anvil"}, {"dirt", "Dirt"}, {"egg", "Egg"}};
		List<TerminalSlot> slots = filler(5);
		List<Integer> grid = grid(7, 3);
		for (int i = 0; i < grid.size(); i++) {
			String[] it = items[i % items.length];
			boolean glint = i == 2 || i == 8;
			slots.set(grid.get(i), item(grid.get(i), it[0], it[1], glint));
		}
		return slots;
	}

	/** "Select all the LIGHT BLUE items!": a mix of colours, one light blue already clicked. */
	public static List<TerminalSlot> select() {
		String[] ids = {"light_blue_wool", "blue_wool", "red_dye", "light_blue_stained_glass", "lime_concrete",
				"light_blue_dye", "white_wool"};
		List<TerminalSlot> slots = filler(6);
		List<Integer> grid = grid(7, 4);
		for (int i = 0; i < grid.size(); i++) {
			slots.set(grid.get(i), item(grid.get(i), ids[i % ids.length], "", i == 0));
		}
		return slots;
	}

	/** "Click the button on time!" (synthetic): a magenta lane, one lime pane, buttons in the right column. */
	public static List<TerminalSlot> onTime() {
		return onTime(1, 3, 2);
	}

	/**
	 * "Click the button on time!" with three lanes, lane {@code live} (1 to 3, 0 for none) live, its lime pane in column
	 * {@code runner} and the magenta panes in column {@code target} (both 1 to 5). # source: NoammAddons
	 * floor7/terminals/impl/MelodyTerminal.kt and sim/MelodySim.kt (CC0). Three lanes since an update,
	 * magenta under the last one, the window still 6 rows.
	 */
	public static List<TerminalSlot> onTime(int live, int runner, int target) {
		List<TerminalSlot> slots = filler(6);
		slots.set(target, pane(target, "magenta", 1));
		slots.set(36 + target, pane(36 + target, "magenta", 1));
		for (int r = 1; r <= 3; r++) {
			for (int c = 1; c <= 5; c++) {
				String colour = r != live ? "white" : c == runner ? "lime" : "red";
				slots.set(r * 9 + c, pane(r * 9 + c, colour, 1));
			}
			slots.set(r * 9 + 7, r == live ? item(r * 9 + 7, "lime_terracotta", "Lock In Slot", false)
					: item(r * 9 + 7, "red_terracotta", "Row Not Active", false));
		}
		return slots;
	}

	/** The container for {@code kind}, as above. */
	public static List<TerminalSlot> slots(TerminalKind kind) {
		return switch (kind) {
			case IN_ORDER -> inOrder(3);
			case PANES -> panes();
			case SAME_COLOUR -> same();
			case STARTS_WITH -> starts();
			case SELECT_COLOUR -> select();
			case ON_TIME -> onTime();
		};
	}

	public static String raw(TerminalKind kind) {
		return switch (kind) {
			case IN_ORDER -> IN_ORDER;
			case PANES -> PANES;
			case SAME_COLOUR -> SAME;
			case STARTS_WITH -> STARTS;
			case SELECT_COLOUR -> SELECT;
			case ON_TIME -> ON_TIME;
		};
	}

	/** The board for {@code slots} under {@code raw}, solved as the helper solves it. */
	public static Board board(String raw, List<TerminalSlot> slots, Set<Integer> pending) {
		TerminalTitle t = title(raw);
		SameColourTarget target = new SameColourTarget();
		target.opened();
		return Board.of(t, slots, TerminalSolver.solve(t, slots, TerminalSolver.MAX_AHEAD),
				t.kind() == TerminalKind.SAME_COLOUR ? target.update(slots, false) : List.of(), pending).orElseThrow();
	}

	public static Board board(TerminalKind kind) {
		return board(raw(kind), slots(kind), Set.of());
	}
}
