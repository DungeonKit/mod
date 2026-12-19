package dev.dungeonkit.core.terminal.board;

import static dev.dungeonkit.core.terminal.board.Boards.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.TerminalSlot;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PendingClicksTest {
	@Test
	void aClickedSlotWaitsUntilTheServerChangesIt() {
		List<TerminalSlot> slots = new ArrayList<>(panes());
		PendingClicks p = new PendingClicks();
		p.clicked(slots.get(12), 0);
		p.update(slots, 100);
		assertTrue(p.pending(12, 100), "same item: no answer yet");
		assertEquals(Set.of(12), p.slots(100));
		slots.set(12, pane(12, "lime", 1));
		p.update(slots, 150);
		assertFalse(p.pending(12, 150));
		assertEquals(Set.of(), p.slots(150));
	}

	@Test
	void aClickTheServerIgnoresStopsWaitingAfterTheTimeout() {
		PendingClicks p = new PendingClicks();
		p.clicked(panes().get(12), 1000);
		assertTrue(p.pending(12, 1000 + PendingClicks.TIMEOUT_MS - 1));
		assertFalse(p.pending(12, 1000 + PendingClicks.TIMEOUT_MS));
		assertEquals(Set.of(), p.slots(1000 + PendingClicks.TIMEOUT_MS));
	}

	@Test
	void aNewContainerClearsEverything() {
		PendingClicks p = new PendingClicks();
		p.clicked(panes().get(12), 0);
		p.clicked(panes().get(13), 0);
		p.reset();
		assertEquals(Set.of(), p.slots(1));
	}

	@Test
	void aSlotGoneFromTheContainerIsAnswered() {
		PendingClicks p = new PendingClicks();
		p.clicked(panes().get(12), 0);
		p.update(List.of(), 1);
		assertFalse(p.pending(12, 1));
	}

	@Test
	void otherSlotsAreNeverPending() {
		PendingClicks p = new PendingClicks();
		p.clicked(panes().get(12), 0);
		assertFalse(p.pending(13, 0));
	}
}
