package dev.dungeonkit.core.puzzle.creeper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Pair;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Room geometry is {@code # synthetic}: creeper feet at 0.5, 70, 0.5, lanterns on the walls around it. */
class CreeperBeamTest {
	private static final double CX = 0.5, CY = 70, CZ = 0.5;

	private static Lantern l(int x, int y, int z) {
		return new Lantern(x, y, z);
	}

	private static List<Pair> pairs(List<Lantern> lanterns) {
		return CreeperBeam.pairs(lanterns, CX, CY, CZ);
	}

	@Test
	void pairsOppositeLanternsThroughTheCentre() {
		List<Pair> p = pairs(List.of(l(-10, 70, 0), l(10, 70, 0)));
		assertEquals(List.of(new Pair(l(-10, 70, 0), l(10, 70, 0))), p);
	}

	@Test
	void pairsDiagonalAndVerticalLines() {
		// Diagonal across the room, rising through the creeper's body; and floor to ceiling.
		Lantern a = l(-8, 66, -8), b = l(8, 74, 8);
		Lantern floor = l(0, 64, 0), ceiling = l(0, 78, 0);
		List<Pair> p = pairs(List.of(b, ceiling, a, floor));
		assertEquals(List.of(new Pair(a, b), new Pair(floor, ceiling)), p);
	}

	@Test
	void nearMissLineIsRejected() {
		// Both centres at z 2.5: the line passes 2 blocks beside the creeper.
		assertTrue(pairs(List.of(l(-10, 70, 2), l(10, 70, 2))).isEmpty());
		// Over its head: centres at y 73.5, the creeper is 1.7 tall from y 70.
		assertTrue(pairs(List.of(l(-10, 73, 0), l(10, 73, 0))).isEmpty());
	}

	@Test
	void sameSideLanternsAreNotAPair() {
		// Both west of the creeper: the segment between them never reaches it.
		assertTrue(pairs(List.of(l(-10, 70, 0), l(-5, 70, 0))).isEmpty());
	}

	@Test
	void oddLanternIsLeftOut() {
		List<Pair> p = pairs(List.of(l(-10, 70, 0), l(10, 70, 0), l(3, 75, 9)));
		assertEquals(1, p.size());
	}

	@Test
	void emptyInputHasNoPairs() {
		assertTrue(pairs(List.of()).isEmpty());
		assertTrue(pairs(List.of(l(-10, 70, 0))).isEmpty());
	}

	@Test
	void eachLanternInOnePairOnly_closestLineWins() {
		// a can see both b (straight through the middle) and c (clipping the top); b is the better match.
		Lantern a = l(-10, 70, 0), b = l(10, 70, 0), c = l(10, 72, 0);
		List<Pair> p = pairs(List.of(a, b, c));
		assertEquals(List.of(new Pair(a, b)), p);
	}

	@Test
	void fourPairsAllFound_inStableOrder() {
		List<Lantern> room = room();
		List<Pair> p = pairs(room);
		assertEquals(4, p.size());
		List<Lantern> reversed = new ArrayList<>(room);
		java.util.Collections.reverse(reversed);
		assertEquals(p, pairs(reversed));
		for (int i = 1; i < p.size(); i++) assertTrue(p.get(i - 1).compareTo(p.get(i)) < 0);
	}

	/**
	 * The room of {@code StagedRunGameTest.creeperBeams}: the creeper's feet at 0.5, 0, 9.5 from the player's block, each pair
	 * crossing at 0.5, 1.5, 9.5, no lantern below the floor. Numbered by the west lantern, so the westmost pair is 1.
	 */
	@Test
	void theStagedRoomPairsAsBuilt() {
		int[][] west = {{-5, 0, 12}, {-4, 1, 9}, {-3, 2, 7}, {-2, 0, 5}};
		List<Lantern> room = new ArrayList<>();
		List<Pair> expected = new ArrayList<>();
		for (int[] w : west) {
			Lantern a = l(w[0], w[1], w[2]), b = l(-w[0], 2 - w[1], 18 - w[2]);
			room.add(b);
			room.add(a);
			expected.add(new Pair(a, b));
		}
		assertEquals(expected, CreeperBeam.pairs(room, 0.5, 0, 9.5));
	}

	@Test
	void lanternInsideTheCreeperIsIgnored() {
		assertTrue(pairs(List.of(l(0, 70, 0), l(10, 70, 0))).isEmpty());
	}

	@Test
	void pairEndsAreOrdered() {
		Pair p = Pair.of(l(10, 70, 0), l(-10, 70, 0));
		assertEquals(l(-10, 70, 0), p.a());
		assertEquals(l(10, 70, 0), p.b());
	}

	@Test
	void segmentBoxTest() {
		assertTrue(CreeperBeam.crosses(-5, 0.5, 0, 5, 0.5, 0, -1, 0, -1, 1, 1, 1));
		assertFalse(CreeperBeam.crosses(-5, 2, 0, 5, 2, 0, -1, 0, -1, 1, 1, 1));
		assertFalse(CreeperBeam.crosses(-5, 0.5, 0, -2, 0.5, 0, -1, 0, -1, 1, 1, 1)); // stops short
		assertTrue(CreeperBeam.crosses(0, -5, 0, 0, 5, 0, -1, 0, -1, 1, 1, 1)); // axis-parallel
		assertFalse(CreeperBeam.crosses(2, -5, 0, 2, 5, 0, -1, 0, -1, 1, 1, 1)); // parallel, outside
	}

	/** Four synthetic pairs: east-west, north-south, a diagonal and floor-ceiling. */
	static List<Lantern> room() {
		return List.of(l(-12, 70, 0), l(12, 70, 0), l(0, 71, -12), l(0, 70, 12), l(-9, 68, -9), l(9, 72, 9),
				l(0, 64, 0), l(0, 79, 0));
	}
}
