package dev.dungeonkit.core.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

class MobCountsTest {
	private static StarredMob mob(int id, MobKind k) {
		return new StarredMob(id, k, 0, 0, 0, 0.6, 1.95);
	}

	@Test
	void countsEachKind() {
		MobCounts c = MobCounts.of(List.of(mob(1, MobKind.STARRED), mob(2, MobKind.STARRED), mob(3, MobKind.FEL),
				mob(4, MobKind.MINIBOSS)));
		assertEquals(new MobCounts(2, 1, 1), c);
		assertEquals(4, c.total());
	}

	@Test
	void emptyIsNone() {
		assertSame(MobCounts.NONE, MobCounts.of(List.of()));
		assertEquals(0, MobCounts.NONE.total());
	}
}
