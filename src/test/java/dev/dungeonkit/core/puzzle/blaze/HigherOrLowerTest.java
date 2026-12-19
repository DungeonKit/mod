package dev.dungeonkit.core.puzzle.blaze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Blaze;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Order;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HigherOrLowerTest {
	private final HigherOrLower h = new HigherOrLower();

	/** Blaze {@code id} with {@code health}, standing {@code id} blocks east of the origin. */
	private static Blaze b(int id, long health) {
		return new Blaze(id, health, id, 0, 0);
	}

	/** The room: ids 1..n with the given healths. */
	private static List<Blaze> room(long... health) {
		List<Blaze> out = new ArrayList<>();
		for (int i = 0; i < health.length; i++) out.add(b(i + 1, health[i]));
		return out;
	}

	private static List<Blaze> without(List<Blaze> all, int... ids) {
		List<Blaze> out = new ArrayList<>(all);
		for (int id : ids) out.removeIf(x -> x.id() == id);
		return out;
	}

	private boolean scan(List<Blaze> now) {
		return h.scan(0, 0, 0, now);
	}

	@Test
	void unknownOrderOffersBothEndsAndNoNext() {
		scan(room(300, 100, 200));
		assertTrue(h.order().isEmpty());
		assertNull(h.next());
		assertNull(h.then());
		assertEquals(2, h.lowest().id());
		assertEquals(1, h.highest().id());
		assertEquals(0, h.killed());
		assertEquals(3, h.total());
		assertEquals(3, h.present());
	}

	@Test
	void killingTheLowestLearnsLowestFirst() {
		List<Blaze> all = room(300, 100, 200, 400);
		scan(all);
		scan(without(all, 2));
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		assertEquals(3, h.next().id());
		assertEquals(1, h.then().id());
		assertEquals(1, h.killed());
		assertEquals(4, h.total());
		assertFalse(h.outOfOrder());
	}

	@Test
	void killingTheHighestLearnsHighestFirst() {
		List<Blaze> all = room(300, 100, 200, 400);
		scan(all);
		scan(without(all, 4));
		assertEquals(Order.HIGHEST_FIRST, h.order().orElseThrow());
		assertEquals(1, h.next().id());
		assertEquals(3, h.then().id());
	}

	@Test
	void killInTheMiddleFirstIsOutOfOrderAndNeverGuesses() {
		List<Blaze> all = room(300, 100, 200, 400);
		scan(all);
		scan(without(all, 3));
		assertTrue(h.outOfOrder());
		assertTrue(h.order().isEmpty());
		assertNull(h.next());
		// a later kill at an end doesn't teach the order after a wrong one
		scan(without(all, 3, 2));
		assertTrue(h.order().isEmpty());
	}

	@Test
	void outOfOrderKillAfterTheOrderIsKnown() {
		List<Blaze> all = room(100, 200, 300, 400);
		scan(all);
		scan(without(all, 1));
		assertFalse(h.outOfOrder());
		scan(without(all, 1, 3)); // skipped 200
		assertTrue(h.outOfOrder());
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		assertEquals(2, h.next().id()); // still points at the lowest left
	}

	@Test
	void fullRunCountsUpAndEndsWithNothingNext() {
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 1));
		scan(without(all, 1, 2));
		assertEquals(3, h.next().id());
		assertNull(h.then());
		scan(List.of());
		assertEquals(3, h.killed());
		assertNull(h.next());
		assertNull(h.lowest());
		assertFalse(h.outOfOrder());
		assertEquals(0, h.present());
	}

	@Test
	void tiesStillLearnTheOrderAndSortByIdStably() {
		List<Blaze> all = room(100, 100, 200);
		scan(all);
		assertEquals(1, h.lowest().id());
		scan(without(all, 2)); // one of the two lowest
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		assertEquals(1, h.next().id());
		assertFalse(h.outOfOrder());
	}

	@Test
	void allTheSameHealthKeepsTheOrderUnknown() {
		List<Blaze> all = room(100, 100, 100);
		scan(all);
		scan(without(all, 1));
		assertTrue(h.order().isEmpty());
		assertFalse(h.outOfOrder());
	}

	@Test
	void twoKillsInOneScanDecideTogether() {
		List<Blaze> all = room(100, 200, 300, 400);
		scan(all);
		scan(without(all, 3, 4));
		assertEquals(Order.HIGHEST_FIRST, h.order().orElseThrow());
		assertEquals(2, h.next().id());
	}

	@Test
	void blazeOutOfRangeIsNotKilled() {
		List<Blaze> all = List.of(b(1, 100), new Blaze(2, 200, 18, 0, 0), b(3, 300));
		h.scan(0, 0, 0, all);
		h.scan(0, 0, 0, List.of(b(1, 100), b(3, 300))); // 2 is 18 blocks away: may have only left range
		assertEquals(0, h.killed());
		assertEquals(3, h.total());
		assertEquals(2, h.present());
	}

	@Test
	void everythingVanishingAfterALeapIsNotAKill() {
		List<Blaze> all = room(100, 200, 300);
		h.scan(0, 0, 0, all);
		h.scan(100, 0, 0, List.of()); // the player is far away now
		assertEquals(0, h.killed());
		assertEquals(0, h.present());
		assertEquals(1, h.lowest().id()); // remembered at their last spot
	}

	@Test
	void flickerBackUndoesTheKillAndTheOrderItTaught() {
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 1));
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		scan(all); // 1 was only hidden for a moment
		assertEquals(0, h.killed());
		assertTrue(h.order().isEmpty());
		assertEquals(3, h.total());
	}

	@Test
	void flickerOfALaterKillKeepsTheOrder() {
		List<Blaze> all = room(100, 200, 300, 400);
		scan(all);
		scan(without(all, 1));
		scan(without(all, 1, 2));
		scan(without(all, 1)); // 2 back
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		assertEquals(2, h.next().id());
		assertEquals(1, h.killed());
	}

	@Test
	void versionMovesOnlyOnChange() {
		List<Blaze> all = room(100, 200);
		assertTrue(scan(all));
		int v = h.version();
		assertFalse(scan(room(100, 200)));
		assertEquals(v, h.version());
		assertTrue(scan(List.of(b(1, 100), new Blaze(2, 200, 2.5, 0, 0)))); // moved
		assertTrue(h.version() > v);
	}

	@Test
	void duplicateEntriesCountOnce() {
		scan(List.of(b(1, 100), b(1, 100), b(2, 200)));
		assertEquals(2, h.present());
		assertEquals(2, h.total());
	}

	@Test
	void resetForgetsTheRoom() {
		List<Blaze> all = room(100, 200);
		scan(all);
		scan(without(all, 1));
		int v = h.version();
		h.reset();
		assertTrue(h.version() > v);
		assertEquals(0, h.total());
		assertTrue(h.order().isEmpty());
		v = h.version();
		h.reset(); // already empty: no change
		assertEquals(v, h.version());
	}

	@Test
	void inOrderListsEveryLivingBlazeOnceTheOrderIsKnown() {
		List<Blaze> all = room(300, 100, 200, 400);
		scan(all);
		assertTrue(h.inOrder().isEmpty(), "unknown order: nothing numbered");
		scan(without(all, 2));
		assertEquals(List.of(3, 1, 4), h.inOrder().stream().map(Blaze::id).toList());
		assertEquals(h.next(), h.inOrder().get(0));
		assertEquals(h.then(), h.inOrder().get(1));
	}

	@Test
	void inOrderHighestFirstIsReversed() {
		List<Blaze> all = room(300, 100, 200, 400);
		scan(all);
		scan(without(all, 4));
		assertEquals(Order.HIGHEST_FIRST, h.order().orElseThrow());
		assertEquals(List.of(1, 3, 2), h.inOrder().stream().map(Blaze::id).toList());
	}

	@Test
	void aWrongKillThatComesBackIsNoLongerOutOfOrder() {
		List<Blaze> all = room(100, 200, 300, 400);
		scan(all);
		scan(without(all, 1));
		scan(without(all, 1, 3)); // 3's tag was gone for a moment
		assertTrue(h.outOfOrder());
		scan(without(all, 1)); // 3 back: it never died
		assertFalse(h.outOfOrder());
		assertEquals(Order.LOWEST_FIRST, h.order().orElseThrow());
		assertEquals(2, h.next().id());
	}

	@Test
	void aWrongFirstKillThatComesBackLetsTheOrderBeLearned() {
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 2));
		assertTrue(h.outOfOrder());
		scan(all);
		assertFalse(h.outOfOrder());
		scan(without(all, 3));
		assertEquals(Order.HIGHEST_FIRST, h.order().orElseThrow());
	}

	@Test
	void aRealWrongKillStaysWhenAnotherOneComesBack() {
		List<Blaze> all = room(100, 200, 300, 400, 500);
		scan(all);
		scan(without(all, 1));
		scan(without(all, 1, 3)); // a real mistake
		scan(without(all, 1, 3, 4)); // and a flicker
		scan(without(all, 1, 3)); // 4 back
		assertTrue(h.outOfOrder(), "3 is still dead");
	}
}
