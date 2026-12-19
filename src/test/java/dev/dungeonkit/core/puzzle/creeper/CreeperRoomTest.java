package dev.dungeonkit.core.puzzle.creeper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.core.puzzle.creeper.CreeperRoom.Numbered;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** Synthetic room from {@link CreeperBeamTest#room()}; creeper feet at 0.5, 70, 0.5. */
class CreeperRoomTest {
	private final CreeperRoom room = new CreeperRoom();

	private boolean see(List<Lantern> lanterns) {
		return room.update(lanterns, true, 0.5, 70, 0.5);
	}

	@Test
	void startsUnknown() {
		assertFalse(room.known());
		assertTrue(room.open().isEmpty());
		assertEquals(0, room.total());
	}

	@Test
	void numbersPairsOneToFour() {
		assertTrue(see(CreeperBeamTest.room()));
		assertTrue(room.known());
		assertEquals(4, room.total());
		assertEquals(0, room.solved());
		List<Integer> numbers = new ArrayList<>();
		for (Numbered n : room.open()) numbers.add(n.number());
		assertEquals(List.of(1, 2, 3, 4), numbers);
	}

	@Test
	void solvedPairKeepsTheOthersNumbers() {
		see(CreeperBeamTest.room());
		Numbered second = room.open().get(1);
		List<Lantern> left = new ArrayList<>(CreeperBeamTest.room());
		Numbered first = room.open().get(0);
		left.remove(first.pair().a());
		left.remove(first.pair().b());
		assertTrue(see(left));
		assertEquals(3, room.open().size());
		assertEquals(second, room.open().get(0));
		assertEquals(4, room.total());
		assertEquals(1, room.solved());
	}

	@Test
	void unchangedScanReportsNoChange() {
		see(CreeperBeamTest.room());
		List<Numbered> open = room.open();
		assertFalse(see(CreeperBeamTest.room()));
		assertSame(open, room.open());
	}

	@Test
	void creeperOutOfSightIsUnknown_butKeepsNumbers() {
		see(CreeperBeamTest.room());
		assertTrue(room.update(CreeperBeamTest.room(), false, 0, 0, 0));
		assertFalse(room.known());
		assertTrue(room.open().isEmpty());
		see(CreeperBeamTest.room());
		assertEquals(4, room.total());
		assertEquals(1, room.open().get(0).number());
	}

	@Test
	void resetForgetsTheRoom() {
		see(CreeperBeamTest.room());
		room.reset();
		assertFalse(room.known());
		assertEquals(0, room.total());
	}

	@Test
	void nearestPairByClosestEnd() {
		see(CreeperBeamTest.room());
		// Standing next to the east lantern (12, 70, 0): its pair is the east-west one.
		OptionalInt n = room.nearest(11, 70, 0);
		assertTrue(n.isPresent());
		Numbered nearest = room.open().get(n.getAsInt());
		assertTrue(nearest.pair().b().equals(new Lantern(12, 70, 0)) || nearest.pair().a().equals(new Lantern(12, 70, 0)));
		room.reset();
		assertTrue(room.nearest(0, 0, 0).isEmpty());
	}

	@Test
	void numbersWrapColoursButNotNumbers() {
		// A pair seen later (a lantern loaded late) gets the next free number.
		List<Lantern> some = new ArrayList<>(CreeperBeamTest.room().subList(0, 6));
		see(some);
		assertEquals(3, room.total());
		see(CreeperBeamTest.room());
		assertEquals(4, room.total());
		assertEquals(4, room.open().get(room.open().size() - 1).number());
	}

	private static List<Lantern> without(Lantern... gone) {
		List<Lantern> out = new ArrayList<>(CreeperBeamTest.room());
		out.removeAll(List.of(gone));
		return out;
	}

	@Test
	void pairStaysOpenUntilBothLanternsAreGone() {
		see(CreeperBeamTest.room());
		List<Numbered> all = room.open();
		Numbered first = all.get(0);
		see(without(first.pair().a()));
		assertEquals(all, room.open(), "its other lantern is still to be hit");
		assertEquals(0, room.solved());
		see(without(first.pair().a(), first.pair().b()));
		assertEquals(1, room.solved());
		assertEquals(3, room.open().size());
	}

	@Test
	void wrongPairFromALateLanternIsReplaced_notCountedAsDone() {
		// The real partner (10, 70, 0) loads late; until then (10, 72, 0) is the best match.
		Lantern a = new Lantern(-10, 70, 0), late = new Lantern(10, 70, 0), stray = new Lantern(10, 72, 0);
		see(List.of(a, stray));
		assertEquals(1, room.total());
		see(List.of(a, stray, late));
		assertEquals(List.of(new Numbered(1, new CreeperBeam.Pair(a, late))), room.open());
		assertEquals(1, room.total());
		assertEquals(0, room.solved());
	}

	@Test
	void relitPairIsOpenAgainUnderItsNumber() {
		see(CreeperBeamTest.room());
		Numbered third = room.open().get(2);
		see(without(third.pair().a(), third.pair().b()));
		assertEquals(1, room.solved());
		see(CreeperBeamTest.room());
		assertEquals(0, room.solved());
		assertEquals(third, room.open().get(2));
	}

	@Test
	void anotherCreeperNearbyIsUnknown_notAllDone() {
		see(CreeperBeamTest.room());
		room.update(List.of(), true, 18.5, 70, 0.5);
		assertFalse(room.known());
		see(CreeperBeamTest.room());
		assertEquals(4, room.open().size());
		assertEquals(0, room.solved());
	}

	@Test
	void pairsAroundACreeperElsewhereAreANewRoom() {
		see(CreeperBeamTest.room());
		Lantern a = new Lantern(90, 70, 0), b = new Lantern(110, 70, 0);
		room.update(List.of(a, b), true, 100.5, 70, 0.5);
		assertEquals(List.of(new Numbered(1, new CreeperBeam.Pair(a, b))), room.open());
		assertEquals(1, room.total());
	}

	private static final CreeperRoom.Spot NEAR = new CreeperRoom.Spot(5.5, 70, 0.5);
	private static final CreeperRoom.Spot MIDDLE = new CreeperRoom.Spot(0.5, 70, 0.5);

	@Test
	void choosesTheNearestCreeperFirst() {
		assertEquals(NEAR, room.choose(List.of(MIDDLE, NEAR), 9, 70, 0.5));
		assertNull(room.choose(List.of(), 9, 70, 0.5));
	}

	@Test
	void triesTheNextCreeperWhenTheFirstHasNoPairs_thenStays() {
		room.update(List.of(), true, NEAR.x(), NEAR.y(), NEAR.z());
		assertEquals(MIDDLE, room.choose(List.of(MIDDLE, NEAR), 9, 70, 0.5));
		see(CreeperBeamTest.room());
		assertEquals(MIDDLE, room.choose(List.of(NEAR, MIDDLE), 9, 70, 0.5));
	}
}
