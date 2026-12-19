package dev.dungeonkit.core.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LowHealthTest {
	private final LowHealth low = new LowHealth();

	private boolean at(float health) {
		return low.update(health, 40, 30, true);
	}

	@Test
	void firesOnceWhenHealthFallsUnderTheThreshold() {
		assertFalse(at(40));
		assertFalse(at(12), "exactly 30% is not under it");
		assertTrue(at(11.9f));
		assertFalse(at(8), "once per fall");
		assertFalse(at(4));
	}

	@Test
	void firesAgainOnlyAfterBeingBackOverSixtyPercent() {
		at(40);
		assertTrue(at(10));
		assertFalse(at(23.9f));
		assertFalse(at(10), "59% was not enough to count as healed");
		assertFalse(at(24), "60% is");
		assertTrue(at(10));
	}

	@Test
	void aFirstReadingAlreadyLowSaysNothing() {
		assertFalse(at(5), "a run joined part-way, or a revive at low health");
		assertFalse(at(5));
		assertFalse(at(30));
		assertTrue(at(5));
	}

	@Test
	void quietWhileNotWatchedAndHealedBeforeItCountsAgain() {
		at(40);
		assertFalse(low.update(5, 40, 30, false), "dead, spectating or outside a run");
		assertFalse(at(5), "back in at low health: no alert before a heal");
		assertFalse(at(30));
		assertTrue(at(5));
	}

	@Test
	void aDeathAfterTheAlertNeedsAHealToo() {
		at(40);
		assertTrue(at(5));
		low.update(0, 40, 30, false);
		assertFalse(at(5));
	}

	@Test
	void followsTheThresholdOfTheMoment() {
		at(40);
		assertFalse(low.update(16, 40, 30, true), "40%");
		assertTrue(low.update(16, 40, 50, true), "the option was raised to 50%");
	}

	@Test
	void anUnknownMaximumIsNoReading() {
		at(40);
		assertFalse(low.update(5, 0, 30, true));
		assertFalse(low.update(Float.NaN, 40, 30, true));
		assertFalse(low.update(5, Float.NaN, 30, true));
		assertTrue(at(5), "still armed: nothing was read");
	}

	@Test
	void healthOverTheMaximumCountsAsFull() {
		assertFalse(low.update(60, 40, 30, true));
		assertTrue(at(5));
	}

	@Test
	void theThresholdIsClampedToItsBounds() {
		assertEquals(15, LowHealth.clamp(5));
		assertEquals(50, LowHealth.clamp(90));
		assertEquals(30, LowHealth.clamp(30));
		at(40);
		assertFalse(low.update(7, 40, 5, true), "17.5%: the threshold is 15% at least");
		assertTrue(low.update(5.9f, 40, 5, true));
		assertTrue(LowHealth.MAX_PERCENT < LowHealth.REARM_PERCENT, "or it could fire on every reading");
	}
}
