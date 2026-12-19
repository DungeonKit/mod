package dev.dungeonkit.core.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.party.SeenTeammates.Teammate;
import java.util.List;
import org.junit.jupiter.api.Test;

class SeenTeammatesTest {
	private static final Teammate A = new Teammate(1, DungeonClass.MAGE, 1, 2, 3, 1.8, 1, 2, 3);
	private static final Teammate B = new Teammate(2, DungeonClass.TANK, 4, 5, 6, 1.8, 4, 5, 6);

	private final SeenTeammates seen = new SeenTeammates();

	private List<Teammate> tick(Teammate... all) {
		seen.begin();
		for (Teammate t : all) {
			seen.add(t.id(), t.dungeonClass(), t.x(), t.y(), t.z(), t.height(), t.prevX(), t.prevY(), t.prevZ());
		}
		return seen.end();
	}

	@Test
	void theSameListWhileNothingChanges() {
		List<Teammate> first = tick(A, B);
		assertEquals(List.of(A, B), first);
		assertSame(first, tick(A, B));
		assertSame(tick(), tick());
	}

	@Test
	void everyValueCounts() {
		for (Teammate other : List.of(
				new Teammate(9, DungeonClass.MAGE, 1, 2, 3, 1.8, 1, 2, 3), new Teammate(1, DungeonClass.TANK, 1, 2, 3, 1.8, 1, 2, 3),
				new Teammate(1, DungeonClass.MAGE, 9, 2, 3, 1.8, 1, 2, 3), new Teammate(1, DungeonClass.MAGE, 1, 9, 3, 1.8, 1, 2, 3),
				new Teammate(1, DungeonClass.MAGE, 1, 2, 9, 1.8, 1, 2, 3), new Teammate(1, DungeonClass.MAGE, 1, 2, 3, 1.5, 1, 2, 3),
				new Teammate(1, DungeonClass.MAGE, 1, 2, 3, 1.8, 9, 2, 3), new Teammate(1, DungeonClass.MAGE, 1, 2, 3, 1.8, 1, 9, 3),
				new Teammate(1, DungeonClass.MAGE, 1, 2, 3, 1.8, 1, 2, 9))) {
			List<Teammate> before = tick(A, B);
			List<Teammate> after = tick(other, B);
			assertNotSame(before, after, other.toString());
			assertEquals(List.of(other, B), after);
			assertEquals(List.of(A, B), before, "a list that was given out doesn't change");
		}
	}

	@Test
	void whoeverIsntAddedIsGone() {
		tick(A, B);
		assertEquals(List.of(B), tick(B));
		assertEquals(List.of(B, A), tick(B, A));
		assertEquals(List.of(), tick());
	}
}
