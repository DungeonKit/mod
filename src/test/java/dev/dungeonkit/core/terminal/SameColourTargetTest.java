package dev.dungeonkit.core.terminal;

import static dev.dungeonkit.core.terminal.SameColourTest.board;
import static dev.dungeonkit.core.terminal.TerminalColour.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.SameColour.Clicks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SameColourTargetTest {
	private final SameColourTarget target = new SameColourTarget();

	@BeforeEach
	void open() {
		target.opened();
	}

	@Test
	void givesTheClicksTowardTheCheapestColour() {
		assertEquals(List.of(new Clicks(12, -1)), target.update(board(RED, RED, ORANGE), false));
		assertEquals(Optional.of(RED), target.target());
	}

	@Test
	void keepsTheTargetWhenClicksMakeAnotherColourCheaper() {
		target.update(board(RED, RED, ORANGE), false);
		assertEquals(List.of(new Clicks(10, -1), new Clicks(11, -1), new Clicks(12, -1)),
				target.update(board(ORANGE, ORANGE, ORANGE), false));
	}

	@Test
	void picksAgainWhileTheBoardIsStillFillingUp() {
		target.update(List.of(), false);
		target.update(board(BLUE), false);
		assertEquals(Optional.of(BLUE), target.target());
		target.update(board(BLUE, YELLOW, YELLOW, YELLOW), false);
		assertEquals(Optional.of(YELLOW), target.target());
	}

	@Test
	void aPaneThatGoesMissingForAMomentChangesNothing() {
		target.update(board(RED, RED, ORANGE), false);
		target.update(board(RED), false);
		target.update(board(ORANGE, RED, ORANGE), false);
		assertEquals(Optional.of(RED), target.target());
	}

	@Test
	void theSameTerminalReopenedAfterAClickKeepsTheTarget() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(ORANGE, RED, ORANGE), false);
		assertEquals(Optional.of(RED), target.target(), "one pane changed: the same terminal, sent again");
	}

	@Test
	void theSameTerminalReopenedPaneByPaneKeepsTheTarget() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(ORANGE), false);
		target.update(board(ORANGE, RED), false);
		target.update(board(ORANGE, RED, ORANGE), false);
		assertEquals(Optional.of(RED), target.target());
	}

	@Test
	void anotherTerminalPicksItsOwnTarget() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(GREEN, GREEN, ORANGE), false);
		assertEquals(Optional.of(GREEN), target.target());
	}

	@Test
	void anotherTerminalThatStartsAlikePicksAgainOnceItDiffers() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(RED), false);
		target.update(board(RED, GREEN, GREEN), false);
		assertEquals(Optional.of(GREEN), target.target());
	}

	@Test
	void afterTheReopenedBoardIsWholeTheTargetIsFixedAgain() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(RED, RED, ORANGE), false);
		target.update(board(ORANGE, ORANGE, ORANGE), false);
		assertEquals(Optional.of(RED), target.target());
	}

	@Test
	void noPuzzlePanesNoClicks() {
		assertEquals(List.of(), target.update(board(BLACK, BLACK), false));
		assertEquals(Optional.empty(), target.target());
	}

	/** {@code slots} plus a pane dropped where there was none: what the game shows when a click lands on the filler. */
	private static List<TerminalSlot> dropped(List<TerminalSlot> slots, int index, TerminalColour c) {
		List<TerminalSlot> out = new ArrayList<>(slots);
		out.add(SameColourTest.pane(index, c));
		return out;
	}

	@Test
	void aCarriedPaneDroppedOnTheFillerNeitherCountsNorMovesTheTarget() {
		target.update(board(RED, ORANGE, YELLOW), false);
		assertEquals(Optional.of(ORANGE), target.target());
		target.update(board(YELLOW, YELLOW, YELLOW), false);
		assertEquals(List.of(new Clicks(10, -1), new Clicks(11, -1), new Clicks(12, -1)),
				target.update(dropped(board(YELLOW, YELLOW, YELLOW), 30, YELLOW), true), "slot 30 isn't a puzzle pane");
		assertEquals(Optional.of(ORANGE), target.target());
		target.update(board(YELLOW, YELLOW, YELLOW), false);
		assertEquals(Optional.of(ORANGE), target.target(), "and nothing of it is remembered");
	}

	@Test
	void aBoardFirstSeenWhileCarryingStillGetsATarget() {
		assertEquals(List.of(new Clicks(12, -1)), target.update(board(RED, RED, ORANGE), true));
	}

	@Test
	void anotherTerminalOpenedWhileCarryingPicksItsOwnTarget() {
		target.update(board(RED, RED, ORANGE), false);
		target.opened();
		target.update(board(GREEN, GREEN, ORANGE), true);
		assertEquals(Optional.of(GREEN), target.target());
	}
}
