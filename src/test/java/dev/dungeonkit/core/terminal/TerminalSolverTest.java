package dev.dungeonkit.core.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.TerminalSolver.Mark;
import dev.dungeonkit.core.terminal.board.Boards;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TerminalSolverTest {
	private static TerminalSlot pane(int index, String colour, int count) {
		return new TerminalSlot(index, "minecraft:" + colour + "_stained_glass_pane", "", count, false);
	}

	private static TerminalSlot item(int index, String id, String name, boolean glint) {
		return new TerminalSlot(index, "minecraft:" + id, name, 1, glint);
	}

	private static TerminalTitle title(String raw) {
		return TerminalTitle.parse(raw).orElseThrow();
	}

	@Test
	void inOrderMarksTheLowestOpenPanesInOrder() {
		List<TerminalSlot> slots = List.of(pane(10, "red", 4), pane(11, "lime", 1), pane(12, "red", 2),
				pane(13, "black", 1), pane(14, "red", 3), pane(15, "lime", 5), pane(16, "red", 6));
		assertEquals(List.of(new Mark(12, 0), new Mark(14, 1), new Mark(10, 2)),
				TerminalSolver.solve(title("Click in order!"), slots, 3));
		assertEquals(List.of(new Mark(12, 0)), TerminalSolver.solve(title("Click in order!"), slots, 1));
	}

	@Test
	void inOrderAheadIsClampedAndEmptyWhenDone() {
		List<TerminalSlot> slots = List.of(pane(10, "red", 1), pane(11, "red", 2), pane(12, "red", 3),
				pane(13, "red", 4));
		assertEquals(3, TerminalSolver.solve(title("Click in order!"), slots, 9).size());
		assertEquals(1, TerminalSolver.solve(title("Click in order!"), slots, 0).size());
		assertTrue(TerminalSolver.solve(title("Click in order!"), List.of(pane(10, "lime", 1)), 3).isEmpty());
	}

	@Test
	void inOrderTiesGoToTheLowerSlot() {
		List<TerminalSlot> slots = List.of(pane(20, "red", 2), pane(19, "red", 2));
		assertEquals(List.of(new Mark(19, 0), new Mark(20, 1)), TerminalSolver.solve(title("Click in order!"), slots, 3));
	}

	@Test
	void startsWithSkipsClickedFillerAndEmpty() {
		List<TerminalSlot> slots = List.of(item(10, "apple", "Apple", false), item(11, "arrow", "Arrow", true),
				item(12, "bone", "Bone", false), pane(13, "black", 1), item(14, "anvil", " anvil", false),
				new TerminalSlot(15, "", "", 0, false), new TerminalSlot(16, "minecraft:air", "Air", 1, false));
		assertEquals(List.of(new Mark(10, 0), new Mark(14, 0)),
				TerminalSolver.solve(title("What starts with: 'A'?"), slots, 3));
	}

	@Test
	void selectColourMatchesIdsNamesAndAliases() {
		List<TerminalSlot> slots = List.of(item(10, "light_blue_wool", "Light Blue Wool", false),
				item(11, "blue_wool", "Blue Wool", false), item(12, "lapis_lazuli", "Lapis Lazuli", false),
				item(13, "blue_concrete", "Blue Concrete", true), pane(14, "black", 1),
				item(15, "blue_dye", "Blue Dye", false));
		assertEquals(List.of(new Mark(11, 0), new Mark(12, 0), new Mark(15, 0)),
				TerminalSolver.solve(title("Select all the BLUE items!"), slots, 3));
		assertEquals(List.of(new Mark(10, 0)),
				TerminalSolver.solve(title("Select all the LIGHT BLUE items!"), slots, 3));
	}

	/** NoammAddons' solver skips only black panes, so a coloured one can be an answer. */
	@Test
	void onlyBlackPanesAreFiller() {
		List<TerminalSlot> slots = List.of(pane(0, "black", 1), pane(10, "red", 1),
				new TerminalSlot(11, "minecraft:red_stained_glass_pane", "Red Stained Glass Pane", 1, false),
				new TerminalSlot(12, "minecraft:red_stained_glass_pane", "Red Stained Glass Pane", 1, true));
		assertEquals(List.of(new Mark(10, 0), new Mark(11, 0)),
				TerminalSolver.solve(title("Select all the RED items!"), slots, 3));
		assertEquals(List.of(new Mark(11, 0)), TerminalSolver.solve(title("What starts with: 'R'?"), slots, 3));
		assertTrue(TerminalSolver.solve(title("Select all the BLACK items!"), slots, 3).isEmpty());
	}

	@Test
	void selectSilverMeansLightGray() {
		List<TerminalSlot> slots = List.of(item(10, "light_gray_wool", "Light Gray Wool", false),
				item(11, "gray_wool", "Gray Wool", false));
		assertEquals(List.of(new Mark(10, 0)), TerminalSolver.solve(title("Select all the SILVER items!"), slots, 3));
	}

	@Test
	void panesMarksEveryRedPane() {
		List<TerminalSlot> slots = new ArrayList<>();
		slots.add(pane(11, "red", 1));
		slots.add(pane(12, "lime", 1));
		slots.add(pane(13, "red", 1));
		slots.add(pane(0, "black", 1));
		assertEquals(List.of(new Mark(11, 0), new Mark(13, 0)),
				TerminalSolver.solve(title("Correct all the panes!"), slots, 3));
	}

	@Test
	void kindsSolvedElsewhereOrNotYetMarkNothing() {
		List<TerminalSlot> slots = List.of(pane(10, "red", 1));
		assertTrue(TerminalSolver.solve(title("Change all to same color!"), slots, 3).isEmpty());
		assertTrue(TerminalSolver.solve(title("Click the button on time!"), slots, 3).isEmpty());
	}

	@Test
	void chestLayoutCentresLikeVanilla() {
		assertEquals(222, ChestLayout.height(6));
		assertEquals((480 - 176) / 2, ChestLayout.left(480));
		assertEquals((270 - 222) / 2, ChestLayout.top(270, 6));
		assertEquals((270 - 168) / 2, ChestLayout.top(270, 3));
	}

	@Test
	void aShineMeansClickedOnlyWhereItIsNotNormal() {
		assertFalse(TerminalSlot.clicked(false, false, false));
		assertTrue(TerminalSlot.clicked(false, true, false), "a glint the server added");
		assertFalse(TerminalSlot.clicked(false, true, true), "a nether star always shines");
		assertTrue(TerminalSlot.clicked(true, true, true), "enchanted on top of that");
	}

	@Test
	void onTimeMarksTheLiveButtonOnlyAtTheMoment() {
		TerminalTitle t = TerminalTitle.parse(Boards.ON_TIME).orElseThrow();
		assertEquals(List.of(), TerminalSolver.solve(t, Boards.onTime(1, 3, 2), 3), "the pane isn't there yet");
		assertEquals(List.of(new Mark(16, 0)), TerminalSolver.solve(t, Boards.onTime(1, 2, 2), 3));
		assertEquals(List.of(new Mark(34, 0)), TerminalSolver.solve(t, Boards.onTime(3, 5, 5), 3));
		assertEquals(List.of(), TerminalSolver.solve(t, Boards.onTime(0, 2, 2), 3), "no live lane");
	}

	@Test
	void onTimeLaneReadsRowTargetAndRunner() {
		OnTimeLane lane = OnTimeLane.of(Boards.onTime(2, 4, 1));
		assertEquals(new OnTimeLane(2, 1, 4), lane);
		assertFalse(lane.now());
		assertEquals(25, lane.button());
		assertEquals(-1, OnTimeLane.NONE.button());
	}
}
