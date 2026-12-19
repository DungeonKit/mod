package dev.dungeonkit.core.terminal.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.terminal.SameColour;
import dev.dungeonkit.core.terminal.SameColourTarget;
import dev.dungeonkit.core.terminal.TerminalColour;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSolver;
import dev.dungeonkit.core.terminal.board.Board;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class PracticeTest {
	static List<TerminalKind> kinds() {
		return Practice.KINDS;
	}

	/** The board as the screen builds it, with the helper's solver. */
	static Board board(Practice p, SameColourTarget target) {
		List<TerminalSlot> slots = p.slots();
		boolean same = p.kind() == TerminalKind.SAME_COLOUR;
		return Board.of(p.title(), slots, same ? List.of() : TerminalSolver.solve(p.title(), slots, 3),
				same ? target.update(slots, false) : List.of(), Set.of()).orElseThrow();
	}

	/** Clicks the board's answer until it is solved; returns the clicks it took. */
	static int solve(Practice p, long start) {
		SameColourTarget target = new SameColourTarget();
		target.opened();
		int n = 0;
		while (!p.solved()) {
			Board b = board(p, target);
			Board.Tile next = b.tiles().stream().filter(t -> t.status() == Board.Status.NEXT).findFirst().orElseThrow();
			int button = next.face() == Board.Face.CLICKS && next.number() < 0 ? 1 : 0;
			assertTrue(p.click(next.slot(), button, start + 100L * ++n), p.kind() + " click " + n);
			assertTrue(n < 200, "never solved");
		}
		return n;
	}

	@ParameterizedTest
	@MethodSource("kinds")
	void everyDealIsABoardNotYetSolved(TerminalKind kind) {
		for (int seed = 0; seed < 200; seed++) {
			Practice p = Practice.deal(kind, new Random(seed));
			assertEquals(kind, p.kind());
			assertEquals(kind, p.title().kind());
			assertFalse(p.solved(), kind + " seed " + seed);
			Optional<Board> b = Board.of(p.title(), p.slots(), List.of(), List.of(), Set.of());
			assertTrue(b.isPresent(), kind + " seed " + seed + " is no board");
			assertFalse(p.started());
			assertEquals(0, p.elapsed(5_000));
		}
	}

	@Test
	void layoutsAreHypixels() {
		assertEquals(36, Practice.deal(TerminalKind.IN_ORDER, new Random(1)).slots().size());
		assertEquals(45, Practice.deal(TerminalKind.PANES, new Random(1)).slots().size());
		assertEquals(45, Practice.deal(TerminalKind.SAME_COLOUR, new Random(1)).slots().size());
		assertEquals(45, Practice.deal(TerminalKind.STARTS_WITH, new Random(1)).slots().size());
		assertEquals(54, Practice.deal(TerminalKind.SELECT_COLOUR, new Random(1)).slots().size());
		Board order = board(Practice.deal(TerminalKind.IN_ORDER, new Random(1)), new SameColourTarget());
		assertEquals(List.of(5, 2, 10), List.of(order.cols(), order.rows(), order.total()));
		assertEquals(List.of(11, 12, 13, 14, 15, 20, 21, 22, 23, 24), Practice.grid(5, 2, 2));
		Board select = board(Practice.deal(TerminalKind.SELECT_COLOUR, new Random(1)), new SameColourTarget());
		assertEquals(List.of(7, 4), List.of(select.cols(), select.rows()));
		Board same = board(Practice.deal(TerminalKind.SAME_COLOUR, new Random(1)), new SameColourTarget());
		assertEquals(List.of(3, 3), List.of(same.cols(), same.rows()));
	}

	@Test
	void orderHasEachNumberOnce() {
		Practice p = Practice.deal(TerminalKind.IN_ORDER, new Random(7));
		List<Integer> numbers = new ArrayList<>();
		for (TerminalSlot s : p.slots()) if (s.itemId().equals(Practice.RED)) numbers.add(s.count());
		numbers.sort(null);
		assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), numbers);
	}

	@ParameterizedTest
	@MethodSource("kinds")
	void theBoardsAnswersSolveIt(TerminalKind kind) {
		for (int seed = 0; seed < 50; seed++) {
			Practice p = Practice.deal(kind, new Random(seed));
			int clicks = solve(p, 1_000);
			assertTrue(p.solved());
			assertEquals(clicks, p.clicks());
			assertEquals(0, p.misses(), kind + " seed " + seed);
			assertEquals(100L * (clicks - 1), p.elapsed(99_999), "first click to the solving one");
			assertTrue(board(p, new SameColourTarget()).solved() || kind == TerminalKind.SAME_COLOUR);
		}
	}

	@Test
	void orderIgnoresAnyButTheNextNumber() {
		Practice p = Practice.deal(TerminalKind.IN_ORDER, new Random(3));
		int two = slotWithCount(p, 2), one = slotWithCount(p, 1);
		assertFalse(p.click(two, 0, 10));
		assertTrue(p.started(), "a miss starts the clock");
		assertEquals(1, p.misses());
		assertTrue(p.click(one, 0, 20));
		assertEquals(Practice.LIME, p.slots().get(one).itemId());
		assertEquals(1, p.slots().get(one).count());
		assertFalse(p.click(one, 0, 30), "done is done");
		assertTrue(p.click(two, 1, 40), "either button");
	}

	@Test
	void panesTurnBothWays() {
		Practice p = Practice.deal(TerminalKind.PANES, new Random(4));
		int red = firstWith(p, Practice.RED);
		assertTrue(p.click(red, 0, 10));
		assertEquals(Practice.LIME, p.slots().get(red).itemId());
		assertTrue(p.click(red, 0, 20));
		assertEquals(Practice.RED, p.slots().get(red).itemId());
		assertEquals(1, p.misses(), "turning a done pane back is a miss");
	}

	@Test
	void sameColourStepsForwardOnLeftAndBackOnRight() {
		Practice p = Practice.deal(TerminalKind.SAME_COLOUR, new Random(5));
		int slot = Practice.grid(3, 3, 3).get(4);
		TerminalColour before = colour(p, slot);
		int at = SameColour.CYCLE.indexOf(before);
		p.click(slot, 0, 10);
		assertEquals(SameColour.CYCLE.get((at + 1) % 5), colour(p, slot));
		p.click(slot, 1, 20);
		p.click(slot, 1, 30);
		assertEquals(SameColour.CYCLE.get(Math.floorMod(at - 1, 5)), colour(p, slot));
	}

	@Test
	void startsWithGlintsRightItemsOnly() {
		Practice p = Practice.deal(TerminalKind.STARTS_WITH, new Random(6));
		String letter = p.title().letter();
		int right = -1, wrong = -1;
		for (TerminalSlot s : p.slots()) {
			if (s.pane()) continue;
			if (s.name().startsWith(letter)) right = s.index();
			else wrong = s.index();
		}
		assertTrue(right >= 0 && wrong >= 0);
		assertFalse(p.click(wrong, 0, 10));
		assertFalse(p.slots().get(wrong).glint());
		assertTrue(p.click(right, 0, 20));
		assertTrue(p.slots().get(right).glint());
		assertFalse(p.click(right, 0, 30), "already clicked");
		assertEquals(2, p.misses());
	}

	@Test
	void selectAsksInHypixelsWords() {
		boolean silver = false;
		Random random = new Random(42);
		for (int n = 0; n < 300; n++) {
			Practice p = Practice.deal(TerminalKind.SELECT_COLOUR, random);
			assertTrue(p.rawTitle().matches("Select all the [A-Z ]+ items!"), p.rawTitle());
			silver |= p.rawTitle().contains("SILVER");
			assertTrue(p.slots().stream().anyMatch(s -> TerminalColour.ofItem(s.itemId(), "").equals(p.title().colour())
					&& !s.pane()));
		}
		assertTrue(silver, "light gray is asked as SILVER");
	}

	@Test
	void nothingChangesOutsideTheGridOrAfterSolving() {
		Practice p = Practice.deal(TerminalKind.PANES, new Random(8));
		assertFalse(p.click(0, 0, 10), "filler");
		assertFalse(p.click(400, 0, 10), "no such slot");
		assertFalse(p.click(firstWith(p, Practice.RED), 2, 10), "middle button");
		assertEquals(0, p.clicks());
		assertFalse(p.started());
		solve(p, 100);
		long t = p.elapsed(1_000_000);
		assertFalse(p.click(firstWith(p, Practice.LIME), 0, 2_000_000));
		assertEquals(t, p.elapsed(3_000_000), "the clock stopped at the solving click");
	}

	@Test
	void kindsByWord() {
		for (TerminalKind k : Practice.KINDS) assertEquals(Optional.of(k), Practice.kind(Practice.word(k)));
		assertEquals(Optional.of(TerminalKind.SELECT_COLOUR), Practice.kind(" Select "));
		assertEquals(Optional.empty(), Practice.kind("time"));
		assertEquals(Optional.empty(), Practice.kind("melody"));
		assertEquals(Optional.empty(), Practice.kind(null));
	}

	@Test
	void everyLetterHasRightAndWrongItems() {
		for (String letter : Practice.LETTERS) {
			long right = Practice.ITEMS.stream().filter(it -> it[1].startsWith(letter)).count();
			assertTrue(right >= 4, letter);
		}
		for (String[] it : Practice.ITEMS) assertTrue(Practice.LETTERS.contains(it[1].substring(0, 1)), it[1]);
	}

	private static int slotWithCount(Practice p, int count) {
		return p.slots().stream().filter(s -> s.itemId().equals(Practice.RED) && s.count() == count).findFirst()
				.orElseThrow().index();
	}

	private static int firstWith(Practice p, String id) {
		return Practice.grid(5, 3, 2).stream().filter(i -> p.slots().get(i).itemId().equals(id)).findFirst().orElseThrow();
	}

	private static TerminalColour colour(Practice p, int slot) {
		TerminalSlot s = p.slots().get(slot);
		return TerminalColour.ofItem(s.itemId(), s.name()).orElseThrow();
	}
}
