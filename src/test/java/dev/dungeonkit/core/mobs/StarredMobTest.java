package dev.dungeonkit.core.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StarredMobTest {
	@Test
	void standingStillHasNoMotion() {
		StarredMob m = new StarredMob(1, MobKind.STARRED, 1, 70, 2, 0.6, 1.95);
		assertEquals(1, m.prevX());
		assertEquals(70, m.prevY());
		assertEquals(2, m.prevZ());
	}

	@Test
	void sameComparesEveryFieldButKind() {
		StarredMob m = new StarredMob(1, MobKind.STARRED, 1, 70, 2, 0.6, 1.95, 0.8, 70, 2);
		assertTrue(m.same(1, 1, 70, 2, 0.6, 1.95, 0.8, 70, 2));
		assertFalse(m.same(2, 1, 70, 2, 0.6, 1.95, 0.8, 70, 2));
		assertFalse(m.same(1, 1.1, 70, 2, 0.6, 1.95, 0.8, 70, 2));
		assertFalse(m.same(1, 1, 70, 2, 0.6, 2.0, 0.8, 70, 2), "a baby/grown-up hitbox change counts");
		assertFalse(m.same(1, 1, 70, 2, 0.6, 1.95, 1, 70, 2), "stopping (prev catches up) counts: the glide ends");
	}

	@Test
	void motionIsPartOfEquality() {
		assertNotEquals(new StarredMob(1, MobKind.STARRED, 1, 70, 2, 0.6, 1.95),
				new StarredMob(1, MobKind.STARRED, 1, 70, 2, 0.6, 1.95, 0.9, 70, 2));
	}
}
