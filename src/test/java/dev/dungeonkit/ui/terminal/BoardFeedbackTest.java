package dev.dungeonkit.ui.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalTitle;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.BoardAnimation;
import dev.dungeonkit.core.terminal.board.BoardClicks.Outcome;
import dev.dungeonkit.core.terminal.board.Boards;
import dev.dungeonkit.ui.Look;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BoardFeedbackTest {
	private static Tile first(Board b, Status status) {
		return b.tiles().stream().filter(t -> t.status() == status).findFirst().orElseThrow();
	}

	/** A "Correct all the panes!" board of two panes, red or lime. */
	private static Board panes(boolean firstLime, boolean secondLime) {
		TerminalTitle title = TerminalTitle.parse("Correct all the panes!").orElseThrow();
		List<TerminalSlot> slots = List.of(pane(11, firstLime), pane(12, secondLime));
		return Board.of(title, slots, List.of(), List.of(), java.util.Set.of()).orElseThrow();
	}

	private static TerminalSlot pane(int slot, boolean lime) {
		return new TerminalSlot(slot, "minecraft:" + (lime ? "lime" : "red") + "_stained_glass_pane", "", 1, false);
	}

	@Test
	void aTileThatTurnsDoneEasesOutOverTheEaseTime() {
		BoardFeedback f = new BoardFeedback();
		f.seen(panes(false, false), 0, true);
		assertEquals(1f, f.done(11, 0));
		f.seen(panes(true, false), 1000, true);
		assertEquals(0f, f.done(11, 1000));
		float half = f.done(11, 1000 + BoardFeedback.EASE_MS / 2);
		assertTrue(half > 0.5f && half < 1f, "eased out: past half way at half the time, " + half);
		assertEquals(1f, f.done(11, 1000 + BoardFeedback.EASE_MS));
		assertEquals(Optional.of(Status.NEXT), f.from(11));
		assertEquals(1f, f.done(12, 1000), "the other pane didn't change");
	}

	@Test
	void theFirstBoardAndNoAnimationEaseNothing() {
		BoardFeedback f = new BoardFeedback();
		f.seen(panes(true, false), 0, true);
		assertEquals(1f, f.done(11, 0), "done from the start: nothing to ease");
		f.seen(panes(true, true), 10, false);
		assertEquals(1f, f.done(12, 10));
	}

	@Test
	void resetForgetsWhatWasSeen() {
		BoardFeedback f = new BoardFeedback();
		f.seen(panes(false, false), 0, true);
		f.clicked(Optional.of(first(Boards.board(TerminalKind.IN_ORDER), Status.TODO)), 0, Outcome.SENT, 0);
		f.reset();
		f.seen(panes(true, false), 10, true);
		assertEquals(1f, f.done(11, 10), "a new deal is a first board");
		for (int slot = 0; slot < BoardFeedback.SLOTS; slot++) assertFalse(f.flashing(slot, 10));
	}

	@Test
	void aWrongClickFlashesSentOrBlockedForTheFlashTime() {
		Board order = Boards.board(TerminalKind.IN_ORDER);
		Tile later = first(order, Status.TODO);
		for (Outcome o : List.of(Outcome.SENT, Outcome.BLOCKED)) {
			BoardFeedback f = new BoardFeedback();
			f.clicked(Optional.of(later), 0, o, 500);
			assertTrue(f.flashing(later.slot(), 500), o.name());
			assertTrue(f.flashing(later.slot(), 500 + BoardFeedback.FLASH_MS - 1));
			assertFalse(f.flashing(later.slot(), 500 + BoardFeedback.FLASH_MS));
			assertFalse(f.flashing(later.slot(), 499), "not before the click");
		}
	}

	@Test
	void aRightClickOrOneThatWentNowhereDoesNotFlash() {
		Board order = Boards.board(TerminalKind.IN_ORDER);
		Tile next = first(order, Status.NEXT), later = first(order, Status.TODO);
		BoardFeedback f = new BoardFeedback();
		assertTrue(f.clicked(Optional.of(next), 0, Outcome.SENT, 0), "a sent click wants its tick");
		assertFalse(f.flashing(next.slot(), 0));
		for (Outcome o : List.of(Outcome.PENDING, Outcome.BUTTON, Outcome.GAP)) {
			assertFalse(f.clicked(Optional.of(later), 0, o, 0), o + " sent nothing, so no tick");
			assertFalse(f.flashing(later.slot(), 0), o.name());
		}
		assertFalse(f.clicked(Optional.empty(), 0, Outcome.GAP, 0));
		assertFalse(f.clicked(Optional.of(later), 0, Outcome.BLOCKED, 0), "blocked: no tick");
		assertTrue(f.flashing(later.slot(), 0), "but the flash");
	}

	@Test
	void slotsOutsideAChestAreIgnored() {
		BoardFeedback f = new BoardFeedback();
		assertFalse(f.flashing(-1, 0));
		assertFalse(f.flashing(BoardFeedback.SLOTS, 0));
		assertEquals(1f, f.done(BoardFeedback.SLOTS + 3, 0));
		assertEquals(Optional.empty(), f.from(-1));
	}

	@Test
	void animationFollowsTheThemeUnlessChosenAndNeverWithReduceMotion() {
		assertTrue(BoardFeedback.animates(BoardAnimation.THEME, Look.CRYPTLIGHT, false));
		assertTrue(BoardFeedback.animates(BoardAnimation.THEME, Look.VIGIL, false));
		assertFalse(BoardFeedback.animates(BoardAnimation.THEME, Look.COMPETITIVE, false));
		assertTrue(BoardFeedback.animates(BoardAnimation.ON, Look.COMPETITIVE, false));
		assertFalse(BoardFeedback.animates(BoardAnimation.OFF, Look.CRYPTLIGHT, false));
		for (BoardAnimation a : BoardAnimation.values()) {
			assertFalse(BoardFeedback.animates(a, Look.CRYPTLIGHT, true), a.name());
		}
	}
}
