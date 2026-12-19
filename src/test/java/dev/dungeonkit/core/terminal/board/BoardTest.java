package dev.dungeonkit.core.terminal.board;

import static dev.dungeonkit.core.terminal.board.Boards.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.TerminalColour;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.board.Board.Face;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BoardTest {
	private static Tile at(Board b, int slot) {
		return b.tile(slot).orElseThrow();
	}

	private static Map<Status, Long> statuses(Board b) {
		return b.tiles().stream().collect(Collectors.groupingBy(Tile::status, Collectors.counting()));
	}

	@ParameterizedTest
	@EnumSource(TerminalKind.class)
	void everyKindIsCutToItsSlotsWithoutFillerAndNothingOverlaps(TerminalKind kind) {
		Board b = board(kind);
		Set<String> cells = new HashSet<>();
		for (Tile t : b.tiles()) {
			assertFalse(t.item().path().equals("black_stained_glass_pane"), kind + ": filler is never a tile");
			assertTrue(t.col() >= 0 && t.col() < b.cols() && t.row() >= 0 && t.row() < b.rows(), kind + ": " + t);
			assertTrue(cells.add(t.col() + "," + t.row()), kind + ": two tiles in one cell");
		}
		assertTrue(b.tiles().stream().anyMatch(t -> t.col() == 0), kind + ": the grid starts at the first column used");
		assertTrue(b.tiles().stream().anyMatch(t -> t.row() == 0), kind + ": and the first row used");
	}

	@Test
	void gridSizesPerKind() {
		assertEquals(List.of(7, 2), size(board(TerminalKind.IN_ORDER)));
		assertEquals(List.of(5, 3), size(board(TerminalKind.PANES)));
		assertEquals(List.of(3, 3), size(board(TerminalKind.SAME_COLOUR)));
		assertEquals(List.of(7, 3), size(board(TerminalKind.STARTS_WITH)));
		assertEquals(List.of(7, 4), size(board(TerminalKind.SELECT_COLOUR)));
		assertEquals(List.of(7, 5), size(board(TerminalKind.ON_TIME)));
	}

	private static List<Integer> size(Board b) {
		return List.of(b.cols(), b.rows());
	}

	@Test
	void inOrderShowsEveryNumberTheNextThreeAndWhatIsDone() {
		Board b = board(IN_ORDER, inOrder(3), Set.of());
		assertEquals(14, b.tiles().size());
		assertTrue(b.tiles().stream().allMatch(t -> t.face() == Face.NUMBER));
		Tile four = b.tiles().stream().filter(t -> t.number() == 4).findFirst().orElseThrow();
		assertEquals(Status.NEXT, four.status());
		assertEquals(Status.AHEAD, b.tiles().stream().filter(t -> t.number() == 5).findFirst().orElseThrow().status());
		assertEquals(1, b.tiles().stream().filter(t -> t.number() == 5).findFirst().orElseThrow().rank());
		assertEquals(2, b.tiles().stream().filter(t -> t.number() == 6).findFirst().orElseThrow().rank());
		assertEquals(Map.of(Status.DONE, 3L, Status.NEXT, 1L, Status.AHEAD, 2L, Status.TODO, 8L), statuses(b));
		assertEquals("Click in order", b.heading());
		assertEquals("3/14", b.progress());
		assertFalse(b.solved());
		assertTrue(board(IN_ORDER, inOrder(14), Set.of()).solved());
	}

	@Test
	void theGridIsCompactedToTheFirstSlotUsed() {
		Board b = board(IN_ORDER, inOrder(0), Set.of());
		assertEquals(0, at(b, 10).col());
		assertEquals(0, at(b, 10).row());
		assertEquals(6, at(b, 25).col());
		assertEquals(1, at(b, 25).row());
		assertTrue(b.tile(0).isEmpty());
	}

	@Test
	void aSlotTheKindNeverHasGivesTheVanillaScreen() {
		List<TerminalSlot> slots = new ArrayList<>(inOrder(0));
		slots.set(10, item(10, "diamond", "Diamond", false));
		assertTrue(Board.of(title(IN_ORDER), slots, List.of(), List.of(), Set.of()).isEmpty());
		List<TerminalSlot> same = new ArrayList<>(same());
		same.set(12, pane(12, "purple", 1));
		assertTrue(Board.of(title(SAME), same, List.of(), List.of(), Set.of()).isEmpty());
	}

	@Test
	void aContainerWhoseItemsHaveNotArrivedHasNoBoard() {
		List<TerminalSlot> slots = new ArrayList<>();
		for (int i = 0; i < 36; i++) slots.add(i % 2 == 0 ? pane(i, "black", 1) : new TerminalSlot(i, "", "", 0, false));
		assertEquals(Optional.empty(), Board.of(title(IN_ORDER), slots, List.of(), List.of(), Set.of()));
	}

	@Test
	void panesRedToClickLimeDone() {
		Board b = board(TerminalKind.PANES);
		assertEquals(Map.of(Status.DONE, 5L, Status.NEXT, 10L), statuses(b));
		assertTrue(b.tiles().stream().allMatch(t -> t.face() == Face.PLAIN));
		assertEquals("5/15", b.progress());
		assertEquals("Correct the panes", b.heading());
	}

	@Test
	void startsWithShowsTheLetterAndCountsOnlyRightClickedItems() {
		Board b = board(TerminalKind.STARTS_WITH);
		List<Integer> grid = grid(7, 3);
		assertEquals("A", at(b, grid.get(0)).letter());
		assertEquals(Face.LETTER, at(b, grid.get(0)).face());
		assertEquals(Status.NEXT, at(b, grid.get(0)).status());
		assertEquals(Status.DONE, at(b, grid.get(2)).status(), "an arrow with the glint is done");
		assertEquals(Status.WRONG, at(b, grid.get(8)).status(), "a bone with the glint was a mistake, not progress");
		assertEquals(Status.WRONG, at(b, grid.get(1)).status());
		// Apples at 0, 7, 14; arrows at 2, 9, 16 (2 clicked); anvils at 4, 11, 18: nine, one done.
		assertEquals("1/9", b.progress());
		assertEquals("Starts with 'A'", b.heading());
	}

	@Test
	void selectShowsTheColourAndNamesItInTheHeading() {
		Board b = board(TerminalKind.SELECT_COLOUR);
		List<Integer> grid = grid(7, 4);
		Tile first = at(b, grid.get(0));
		assertEquals(Face.COLOUR, first.face());
		assertEquals(Optional.of(TerminalColour.LIGHT_BLUE), first.colour());
		assertEquals(Status.DONE, first.status());
		assertEquals(Status.NEXT, at(b, grid.get(3)).status());
		assertEquals(Status.WRONG, at(b, grid.get(1)).status());
		assertEquals("Select all light blue", b.heading());
		// Light blue at i % 7 in {0, 3, 5} over 28 slots: 12, one of them clicked.
		assertEquals("1/12", b.progress());
	}

	@Test
	void sameColourShowsSignedClicksAndKnowsTheRightButton() {
		Board b = board(TerminalKind.SAME_COLOUR);
		List<Integer> grid = grid(3, 3);
		assertEquals(Face.CLICKS, at(b, grid.get(1)).face());
		assertEquals(-1, at(b, grid.get(1)).number(), "orange to red: one right click");
		assertEquals(-2, at(b, grid.get(2)).number());
		assertEquals(2, at(b, grid.get(3)).number(), "green to red: two left clicks round the cycle");
		assertEquals(1, at(b, grid.get(4)).number());
		assertEquals(Status.DONE, at(b, grid.get(0)).status());
		assertEquals("4/9", b.progress());
		assertTrue(at(b, grid.get(1)).wrong(0));
		assertFalse(at(b, grid.get(1)).wrong(1));
		assertFalse(at(b, grid.get(3)).wrong(0));
		assertTrue(at(b, grid.get(3)).wrong(1));
		assertTrue(at(b, grid.get(0)).wrong(0), "a pane at the target is done: any click on it is wrong");
	}

	private static Board onTimeBoard(int live, int runner, int target) {
		return board(ON_TIME, onTime(live, runner, target), Set.of());
	}

	@Test
	void onTimeIsTheTrackTheMarksAndTheButtons() {
		Board b = onTimeBoard(1, 3, 2);
		assertEquals("Click on time", b.heading());
		assertEquals("0/3", b.progress());
		assertEquals(Face.MARK, at(b, 2).face());
		assertEquals(Face.MARK, at(b, 38).face(), "the magenta pane under the last lane");
		for (int r = 1; r <= 3; r++) {
			for (int c = 1; c <= 5; c++) assertEquals(Face.LANE, at(b, r * 9 + c).face());
			assertEquals(Face.BUTTON, at(b, r * 9 + 7).face());
		}
		assertTrue(b.tile(9 + 6).isEmpty(), "the column between track and buttons is filler");
	}

	@Test
	void onTimeKnowsTheMomentFromTheSlotsAlone() {
		Board waiting = onTimeBoard(1, 3, 2);
		assertEquals(Status.AHEAD, at(waiting, 9 + 3).status(), "the runner, not at the target yet");
		assertEquals(1, at(waiting, 9 + 2).number(), "the live lane's cell in the target column");
		assertEquals(Status.TODO, at(waiting, 9 + 2).status());
		assertEquals(Status.AHEAD, at(waiting, 16).status(), "the live button waits");
		assertTrue(at(waiting, 16).wrong(0), "a click now is early: Hypixel holds the pane");

		Board now = onTimeBoard(1, 2, 2);
		assertEquals(Status.NEXT, at(now, 9 + 2).status(), "the runner on the target");
		assertEquals(0, at(now, 9 + 2).number(), "the runner covers the target cell");
		assertEquals(Status.NEXT, at(now, 16).status(), "the button to click now");
		assertFalse(at(now, 16).wrong(0));
		assertFalse(at(now, 16).wrong(1));
	}

	@Test
	void onTimeLanesBeforeAreDoneAndAfterAreIdle() {
		Board b = onTimeBoard(2, 5, 4);
		assertEquals("1/3", b.progress());
		assertEquals(Status.DONE, at(b, 16).status());
		assertTrue(at(b, 16).wrong(0), "a done lane's button is not the one");
		assertEquals(Status.AHEAD, at(b, 25).status());
		assertEquals(Status.TODO, at(b, 34).status());
		assertTrue(at(b, 34).wrong(0), "clicking ahead is wrong on Hypixel");
		for (int c = 1; c <= 5; c++) {
			assertEquals(Status.DONE, at(b, 9 + c).status());
			assertEquals(Status.IDLE, at(b, 27 + c).status());
		}
		assertEquals(Status.AHEAD, at(b, 18 + 5).status());
		assertEquals(1, at(b, 18 + 4).number());
	}

	@Test
	void onTimeLanesAndMarksAreNeverWrong() {
		for (Tile t : onTimeBoard(2, 1, 4).tiles()) {
			if (t.face() == Face.BUTTON) continue;
			assertFalse(t.wrong(0), t.toString());
			assertFalse(t.wrong(1), t.toString());
		}
	}

	@Test
	void onTimeWithNoLiveLaneHasNothingToClick() {
		Board b = onTimeBoard(0, 1, 3);
		assertTrue(b.tiles().stream().allMatch(t -> t.status() == Status.IDLE), b.toString());
		assertEquals("0/3", b.progress());
	}

	@Test
	void onTimeQuickClickLeavingTwoLimeButtonsTakesTheLastAsLive() {
		List<TerminalSlot> slots = new ArrayList<>(onTime(2, 3, 3));
		slots.set(16, item(16, "lime_terracotta", "Lock In Slot", false));
		Board b = board(ON_TIME, slots, Set.of());
		assertEquals(Status.NEXT, at(b, 25).status());
	}

	@Test
	void onTimeWithAForeignItemIsTheChest() {
		List<TerminalSlot> slots = new ArrayList<>(onTime());
		slots.set(53, item(53, "diamond", "Diamond", false));
		assertTrue(Board.of(title(ON_TIME), slots, List.of(), List.of(), Set.of()).isEmpty());
	}

	@Test
	void fourLanesFromBeforeTheUpdateWork() {
		List<TerminalSlot> slots = new ArrayList<>(onTime(3, 2, 2));
		slots.set(38, pane(38, "white", 1));
		for (int c = 1; c <= 5; c++) slots.set(36 + c, pane(36 + c, "white", 1));
		slots.set(43, item(43, "red_terracotta", "Row Not Active", false));
		slots.set(45 + 2, pane(47, "magenta", 1));
		Board b = board(ON_TIME, slots, Set.of());
		assertEquals("2/4", b.progress());
		assertEquals(Status.NEXT, at(b, 34).status());
		assertEquals(Status.TODO, at(b, 43).status());
	}

	@Test
	void wrongIsAnythingButTheTileToClickNow() {
		Board b = board(IN_ORDER, inOrder(3), Set.of());
		for (Tile t : b.tiles()) {
			assertEquals(t.status() != Status.NEXT, t.wrong(0), t.toString());
			assertEquals(t.status() != Status.NEXT, t.wrong(1), t.toString());
		}
	}

	@Test
	void pendingSlotsAreMarked() {
		Board b = board(PANES, panes(), Set.of(12));
		assertTrue(at(b, 12).pending());
		assertEquals(1, b.tiles().stream().filter(Tile::pending).count());
	}
}
