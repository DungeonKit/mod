package dev.dungeonkit.core.puzzle.creeper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** When the whole box is read and when only the known lantern blocks are. */
class LanternScanTest {
	private static final Lantern A = new Lantern(-12, 70, 0), B = new Lantern(12, 70, 0), C = new Lantern(0, 79, 0);
	private final LanternScan scan = new LanternScan();

	private void settle() {
		scan.full(0, 0, 70, 0, List.of(A, B));
		scan.full(10, 0, 70, 0, List.of(A, B));
	}

	@Test
	void firstScanIsFull() {
		assertTrue(scan.fullDue(0, 0, 70, 0));
		assertTrue(scan.watched().isEmpty());
	}

	@Test
	void fullAgainWhileLanternsKeepTurningUp() {
		scan.full(0, 0, 70, 0, List.of(A));
		assertTrue(scan.fullDue(10, 0, 70, 0));
		scan.full(10, 0, 70, 0, List.of(A, B));
		assertTrue(scan.fullDue(20, 0, 70, 0));
		scan.full(20, 0, 70, 0, List.of(A, B));
		assertFalse(scan.fullDue(30, 0, 70, 0));
	}

	@Test
	void fullEveryTimeWhileNothingIsFound() {
		scan.full(0, 0, 70, 0, List.of());
		scan.full(10, 0, 70, 0, List.of());
		assertTrue(scan.fullDue(20, 0, 70, 0));
	}

	@Test
	void settledRoomIsReadInFullNowAndThen() {
		settle();
		assertFalse(scan.fullDue(10 + LanternScan.FULL_TICKS - 1, 0, 70, 0));
		assertTrue(scan.fullDue(10 + LanternScan.FULL_TICKS, 0, 70, 0));
	}

	@Test
	void aChangedLanternStaysWatched() {
		settle();
		scan.full(70, 0, 70, 0, List.of(B));
		assertEquals(new HashSet<>(List.of(A, B)), new HashSet<>(scan.watched()));
		assertEquals(2, scan.watched().size());
		assertFalse(scan.fullDue(80, 0, 70, 0));
	}

	@Test
	void creeperOnABlockEdgeDoesNotForceFullScans() {
		settle();
		assertFalse(scan.fullDue(20, 1, 70, -1));
	}

	@Test
	void anotherPlaceStartsOver() {
		settle();
		assertTrue(scan.fullDue(20, 2, 70, 0));
		scan.full(20, 30, 70, 0, List.of(C));
		assertEquals(List.of(C), scan.watched());
		assertTrue(scan.fullDue(30, 30, 70, 0));
	}

	@Test
	void forgetStartsOver() {
		settle();
		scan.forget();
		assertTrue(scan.watched().isEmpty());
		assertTrue(scan.fullDue(11, 0, 70, 0));
	}
}
