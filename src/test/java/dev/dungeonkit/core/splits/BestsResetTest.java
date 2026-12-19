package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.Floor;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BestsResetTest {
	private final SplitBests bests = new SplitBests();
	private final AtomicInteger changes = new AtomicInteger();
	private final BestsReset reset = new BestsReset(bests, changes::incrementAndGet);

	private static SplitTimes end(long millis) {
		return SplitTimes.NONE.with(Split.END, millis);
	}

	@BeforeEach
	void setUp() {
		bests.record(M3, end(300_000));
		bests.record(F7, end(400_000).with(Split.BOSS, 200_000));
		bests.record(Floor.ENTRANCE, end(90_000));
	}

	@Test
	void floorsComeInOrder() {
		assertEquals(List.of(Floor.ENTRANCE, F7, M3), bests.floors());
	}

	@Test
	void oneFloorGoesAndComesBack() {
		assertTrue(reset.reset(List.of(F7)));
		assertTrue(bests.of(F7).isEmpty());
		assertEquals(end(300_000), bests.of(M3));
		assertEquals(List.of(F7), reset.undo());
		assertEquals(end(400_000).with(Split.BOSS, 200_000), bests.of(F7));
		assertEquals(2, changes.get());
		assertFalse(reset.canUndo());
		assertEquals(List.of(), reset.undo());
		assertEquals(2, changes.get());
	}

	@Test
	void undoKeepsAFasterTimeSetSince() {
		reset.reset(bests.floors());
		assertTrue(bests.floors().isEmpty());
		bests.record(F7, end(390_000).with(Split.BOSS, 210_000));
		reset.undo();
		assertEquals(end(390_000).with(Split.BOSS, 200_000), bests.of(F7));
		assertEquals(end(90_000), bests.of(Floor.ENTRANCE));
	}

	@Test
	void aResetOfNothingKeepsTheLastUndo() {
		reset.reset(List.of(F7));
		assertFalse(reset.reset(List.of(F7)));
		assertEquals(1, changes.get());
		assertTrue(reset.canUndo());
	}
}
