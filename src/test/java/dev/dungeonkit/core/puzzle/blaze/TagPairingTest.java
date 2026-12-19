package dev.dungeonkit.core.puzzle.blaze;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import dev.dungeonkit.core.puzzle.blaze.TagPairing.Point;
import java.util.List;
import org.junit.jupiter.api.Test;

class TagPairingTest {
	private static final double DOWN = 3.5;
	private static final double SIDE = 1.0;

	private static int[] pair(List<Point> tags, List<Point> bodies) {
		return TagPairing.pair(tags, bodies, DOWN, SIDE);
	}

	@Test
	void eachTagTakesTheBodyUnderIt() {
		assertArrayEquals(new int[] {1, 0}, pair(List.of(new Point(0, 72, 0), new Point(5, 72, 0)),
				List.of(new Point(5, 70, 0), new Point(0, 70, 0))));
	}

	@Test
	void aBodyTooFarDownOrAsideOrAboveIsNotPaired() {
		Point tag = new Point(0, 72, 0);
		assertArrayEquals(new int[] {-1}, pair(List.of(tag), List.of(new Point(0, 68.4, 0))));
		assertArrayEquals(new int[] {-1}, pair(List.of(tag), List.of(new Point(1.1, 70, 0))));
		assertArrayEquals(new int[] {-1}, pair(List.of(tag), List.of(new Point(0, 70, -1.1))));
		assertArrayEquals(new int[] {-1}, pair(List.of(tag), List.of(new Point(0, 72.6, 0))));
		assertArrayEquals(new int[] {0}, pair(List.of(tag), List.of(new Point(1, 68.5, 1))));
	}

	/**
	 * Two blazes one over the other, each tag 2 blocks over its blaze: the lower tag is nearest to the upper blaze (0
	 * blocks), and the upper tag reaches only the upper blaze. Each body goes to one tag, and both tags get one.
	 */
	@Test
	void aBodyGoesToOneTagOnlyAndEveryTagThatCanHaveOneGetsOne() {
		List<Point> tags = List.of(new Point(0, 74, 0), new Point(0, 72, 0));
		List<Point> bodies = List.of(new Point(0, 72, 0), new Point(0, 70, 0));
		assertArrayEquals(new int[] {0, 1}, pair(tags, bodies));
		assertArrayEquals(new int[] {1, 0}, pair(List.of(tags.get(1), tags.get(0)), bodies));
	}

	@Test
	void theClosestPairsWinWhenAllCanBePaired() {
		List<Point> tags = List.of(new Point(0, 72, 0), new Point(0.5, 72, 0));
		List<Point> bodies = List.of(new Point(0.5, 70, 0), new Point(0, 70, 0));
		assertArrayEquals(new int[] {1, 0}, pair(tags, bodies));
	}

	@Test
	void moreTagsThanBodiesLeavesTheFarthestOut() {
		assertArrayEquals(new int[] {-1, 0}, pair(List.of(new Point(0, 73, 0), new Point(0, 72, 0)),
				List.of(new Point(0, 70, 0))));
	}

	@Test
	void nothingToPair() {
		assertArrayEquals(new int[0], pair(List.of(), List.of(new Point(0, 70, 0))));
		assertArrayEquals(new int[] {-1}, pair(List.of(new Point(0, 72, 0)), List.of()));
	}
}
