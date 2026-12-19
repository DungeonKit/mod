package dev.dungeonkit.feature.terminal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.BoardClicks.Outcome;
import dev.dungeonkit.core.terminal.board.Boards;
import dev.dungeonkit.core.terminal.board.PendingClicks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The board's session: when a terminal opens as a board, and that a player's click reaches the container at most once. */
class TerminalBoardSessionTest {
	private final Config config = new Config();
	private final TerminalHelperFeature feature = new TerminalHelperFeature(config);
	/** Every container click sent, as "slot:button". */
	private final List<String> sent = new ArrayList<>();

	private TerminalBoardSession open(TerminalKind kind) {
		return feature.boardFor(Boards.raw(kind), (slot, button) -> sent.add(slot + ":" + button)).orElseThrow();
	}

	private static Tile next(Board b) {
		return b.tiles().stream().filter(t -> t.status() == Status.NEXT).findFirst().orElseThrow();
	}

	private static Tile wrong(Board b) {
		return b.tiles().stream().filter(t -> t.wrong(0)).findFirst().orElseThrow();
	}

	@Test
	void theBoardIsOnByDefaultAndBlockingWrongClicksIsOff() {
		assertTrue(feature.board());
		assertFalse(feature.blockWrong());
	}

	@ParameterizedTest
	@EnumSource(TerminalKind.class)
	void everyKindOpensAsABoard(TerminalKind kind) {
		TerminalBoardSession s = open(kind);
		assertEquals(kind, s.title().kind());
		assertTrue(s.update(Boards.slots(kind), false, 0).isPresent());
	}

	@Test
	void otherContainersStayTheChest() {
		assertTrue(feature.boardFor(Boards.ON_TIME, (s, b) -> {}).isPresent());
		assertTrue(feature.boardFor("Large Chest", (s, b) -> {}).isEmpty());
		assertTrue(feature.boardFor("§aClick in order!", (s, b) -> {}).isPresent());
	}

	@Test
	void theOptionOffOrTheFeatureOffGivesTheChest() {
		config.feature("terminal_helper").orElseThrow().options().set("custom_gui", false);
		assertFalse(feature.board());
		assertTrue(feature.boardFor(Boards.IN_ORDER, (s, b) -> {}).isEmpty());
		config.feature("terminal_helper").orElseThrow().options().set("custom_gui", true);
		config.feature("terminal_helper").orElseThrow().setEnabled(false);
		assertTrue(feature.boardFor(Boards.IN_ORDER, (s, b) -> {}).isEmpty());
	}

	@Test
	void oneClickOnATileIsOneContainerClickOnItsSlot() {
		TerminalBoardSession s = open(TerminalKind.IN_ORDER);
		Board b = s.update(Boards.inOrder(3), false, 0).orElseThrow();
		Tile t = next(b);
		assertEquals(4, t.number());
		assertEquals(Outcome.SENT, s.press(Optional.of(t), 0, 10));
		assertEquals(List.of(t.slot() + ":0"), sent);
	}

	@Test
	void aClickedTileWaitsForTheServerBeforeItSendsAgain() {
		TerminalBoardSession s = open(TerminalKind.IN_ORDER);
		Tile t = next(s.update(Boards.inOrder(3), false, 0).orElseThrow());
		s.press(Optional.of(t), 0, 10);
		Board shown = s.update(Boards.inOrder(3), false, 20).orElseThrow();
		assertTrue(shown.tile(t.slot()).orElseThrow().pending());
		assertTrue(s.waiting(20));
		assertEquals(Outcome.PENDING, s.press(shown.tile(t.slot()), 0, 30));
		assertEquals(1, sent.size());
		// The server answers: the pane turned lime, nothing waits.
		Board answered = s.update(Boards.inOrder(4), false, 40).orElseThrow();
		assertFalse(answered.tile(t.slot()).orElseThrow().pending());
		assertFalse(s.waiting(40));
		// No answer at all: free again after the timeout.
		Tile n = next(answered);
		s.press(Optional.of(n), 0, 50);
		assertFalse(s.waiting(50 + PendingClicks.TIMEOUT_MS));
	}

	@Test
	void aGapSendsNothing() {
		TerminalBoardSession s = open(TerminalKind.PANES);
		s.update(Boards.panes(), false, 0);
		assertEquals(Outcome.GAP, s.press(Optional.empty(), 0, 0));
		assertTrue(sent.isEmpty());
	}

	@Test
	void aWrongClickIsSentUnlessTheOptionBlocksIt() {
		TerminalBoardSession s = open(TerminalKind.STARTS_WITH);
		Board b = s.update(Boards.starts(), false, 0).orElseThrow();
		Tile w = wrong(b);
		assertEquals(Outcome.SENT, s.press(Optional.of(w), 0, 0));
		assertEquals(1, sent.size());

		config.feature("terminal_helper").orElseThrow().options().set("block_wrong", true);
		TerminalBoardSession again = open(TerminalKind.STARTS_WITH);
		Board b2 = again.update(Boards.starts(), false, 0).orElseThrow();
		assertEquals(Outcome.BLOCKED, again.press(Optional.of(wrong(b2)), 0, 0));
		assertEquals(Outcome.SENT, again.press(Optional.of(next(b2)), 0, 0));
		assertEquals(2, sent.size());
	}

	@Test
	void sameColourCountsComeWithTheBoard() {
		TerminalBoardSession s = open(TerminalKind.SAME_COLOUR);
		Board b = s.update(Boards.same(), false, 0).orElseThrow();
		assertTrue(b.tiles().stream().anyMatch(t -> t.number() != 0));
		assertEquals(b.total(), b.tiles().size());
	}

	@Test
	void aNewContainerStartsWithNothingPending() {
		TerminalBoardSession s = open(TerminalKind.IN_ORDER);
		Tile t = next(s.update(Boards.inOrder(3), false, 0).orElseThrow());
		s.press(Optional.of(t), 0, 0);
		TerminalBoardSession reopened = open(TerminalKind.IN_ORDER);
		Board b = reopened.update(Boards.inOrder(3), false, 1).orElseThrow();
		assertFalse(b.tile(t.slot()).orElseThrow().pending());
		assertEquals(Outcome.SENT, reopened.press(b.tile(t.slot()), 0, 2));
	}

	@Test
	void anItemTheKindNeverHoldsGivesNoBoard() {
		TerminalBoardSession s = open(TerminalKind.IN_ORDER);
		List<TerminalSlot> slots = new ArrayList<>(Boards.inOrder(0));
		slots.set(0, Boards.item(0, "diamond", "Diamond", false));
		assertTrue(s.update(slots, false, 0).isEmpty());
		assertTrue(s.board().isEmpty());
	}
}
