package dev.dungeonkit.core.terminal.board;

import static dev.dungeonkit.core.terminal.board.Boards.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.BoardClicks.Outcome;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The click contract (docs/DESIGN.md "Terminal board"): one player click on a tile is at most one slot click, on that slot. */
class BoardClicksTest {
	/** Records every click the board would send. */
	private final List<int[]> sent = new ArrayList<>();
	private final PendingClicks pending = new PendingClicks();
	private final BoardClicks clicks = new BoardClicks((slot, button) -> sent.add(new int[] {slot, button}), pending);

	private static Tile first(Board b, Status status) {
		return b.tiles().stream().filter(t -> t.status() == status).findFirst().orElseThrow();
	}

	@ParameterizedTest
	@EnumSource(TerminalKind.class)
	void oneClickOnATileIsOneClickOnThatSlot(TerminalKind kind) {
		Board b = board(kind);
		Tile t = b.tiles().get(b.tiles().size() / 2);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(t), 0, false, 0));
		assertEquals(1, sent.size());
		assertArrayEquals(new int[] {t.slot(), 0}, sent.get(0));
	}

	@Test
	void theGamesMouseButtonsBecomeTheChestsClickButtons() {
		// Found in the real client (152): the game says 1 for a left click, and a left click sent as 1 is a right click.
		assertEquals(0, BoardClicks.button(1));
		assertEquals(1, BoardClicks.button(3));
		assertEquals(-1, BoardClicks.button(2));
		assertEquals(-1, BoardClicks.button(0));
		assertEquals(-1, BoardClicks.button(4));
	}

	@Test
	void theRightButtonGoesThroughAsIs() {
		Tile t = board(TerminalKind.SAME_COLOUR).tiles().get(1);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(t), 1, false, 0));
		assertArrayEquals(new int[] {t.slot(), 1}, sent.get(0));
	}

	@Test
	void aGapSendsNothing() {
		assertEquals(Outcome.GAP, clicks.press(Optional.empty(), 0, false, 0));
		assertTrue(sent.isEmpty());
	}

	@Test
	void anotherButtonSendsNothing() {
		Tile t = board(TerminalKind.PANES).tiles().get(0);
		assertEquals(Outcome.BUTTON, clicks.press(Optional.of(t), 2, false, 0));
		assertEquals(Outcome.BUTTON, clicks.press(Optional.of(t), -1, false, 0));
		assertTrue(sent.isEmpty());
	}

	@Test
	void aSecondClickOnAPendingTileWaitsForTheServer() {
		List<TerminalSlot> slots = new ArrayList<>(panes());
		Tile t = first(board(PANES, slots, Set.of()), Status.NEXT);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(t), 0, false, 0));
		assertEquals(Outcome.PENDING, clicks.press(Optional.of(t), 0, false, 50));
		assertEquals(1, sent.size());

		slots.set(t.slot(), pane(t.slot(), "lime", 1));
		pending.update(slots, 80);
		Tile now = board(PANES, slots, pending.slots(80)).tile(t.slot()).orElseThrow();
		assertFalse(now.pending());
		assertEquals(Outcome.SENT, clicks.press(Optional.of(now), 0, false, 90));
		assertEquals(2, sent.size());
	}

	@Test
	void aPendingTileCanBeClickedAgainAfterTheTimeout() {
		Tile t = first(board(TerminalKind.PANES), Status.NEXT);
		clicks.press(Optional.of(t), 0, false, 0);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(t), 0, false, PendingClicks.TIMEOUT_MS));
		assertEquals(2, sent.size());
	}

	@Test
	void otherTilesAreNotHeldUpByAPendingOne() {
		Board b = board(TerminalKind.PANES);
		clicks.press(Optional.of(b.tiles().get(1)), 0, false, 0);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(b.tiles().get(2)), 0, false, 1));
		assertEquals(2, sent.size());
	}

	@Test
	void blockWrongClicksJustDoesNotSendAWrongOne() {
		Board b = board(IN_ORDER, inOrder(3), Set.of());
		assertEquals(Outcome.BLOCKED, clicks.press(Optional.of(first(b, Status.AHEAD)), 0, true, 0));
		assertEquals(Outcome.BLOCKED, clicks.press(Optional.of(first(b, Status.TODO)), 0, true, 0));
		assertEquals(Outcome.BLOCKED, clicks.press(Optional.of(first(b, Status.DONE)), 0, true, 0));
		assertTrue(sent.isEmpty());
		Tile next = first(b, Status.NEXT);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(next), 0, true, 0));
		assertEquals(1, sent.size());
		assertEquals(next.slot(), sent.get(0)[0]);
	}

	@Test
	void blockWrongClicksKnowsTheButtonOnSameColour() {
		Board b = board(TerminalKind.SAME_COLOUR);
		Tile back = b.tiles().stream().filter(t -> t.number() < 0).findFirst().orElseThrow();
		assertEquals(Outcome.BLOCKED, clicks.press(Optional.of(back), 0, true, 0));
		assertEquals(Outcome.SENT, clicks.press(Optional.of(back), 1, true, 0));
		assertEquals(1, sent.size());
	}

	@Test
	void withBlockingOffAWrongClickIsSentLikeTheChestWould() {
		Board b = board(IN_ORDER, inOrder(3), Set.of());
		Tile todo = first(b, Status.TODO);
		assertEquals(Outcome.SENT, clicks.press(Optional.of(todo), 0, false, 0));
		assertArrayEquals(new int[] {todo.slot(), 0}, sent.get(0));
	}

	@Test
	void blockingNeverStopsAClickOnAnOnTimeLaneOrMark() {
		Tile t = board(TerminalKind.ON_TIME).tiles().get(0);
		assertEquals(Board.Face.MARK, t.face());
		assertEquals(Outcome.SENT, clicks.press(Optional.of(t), 0, true, 0));
	}
}
