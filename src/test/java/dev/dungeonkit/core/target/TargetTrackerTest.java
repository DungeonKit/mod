package dev.dungeonkit.core.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TargetTrackerTest {
	private static final long EXIT = 250;
	private static final long LINGER = TargetTracker.LINGER_MS;

	private static Target mob(int id, long health) {
		return new Target(id, TargetKind.STARRED, "Zombie Commander", health, 1_200_000);
	}

	@Test
	void nothingSeenShowsNothing() {
		TargetTracker t = new TargetTracker(EXIT);
		assertFalse(t.see(null, 0));
		assertNull(t.shown(0));
		assertEquals(0f, t.alpha(0));
	}

	@Test
	void anEqualTargetKeepsTheInstanceShownSoTheCardIsNotRefilled() {
		TargetTracker t = new TargetTracker(EXIT);
		Target first = mob(1, 500_000);
		assertTrue(t.see(first, 0));
		assertFalse(t.see(mob(1, 500_000), 50), "the same mob, the same health: no change");
		assertSame(first, t.shown(50));
		Target hit = mob(1, 400_000);
		assertTrue(t.see(hit, 100));
		assertSame(hit, t.shown(100));
	}

	@Test
	void aSeenTargetShowsAtFullStrength() {
		TargetTracker t = new TargetTracker(EXIT);
		Target a = mob(1, 500_000);
		assertTrue(t.see(a, 100));
		assertSame(a, t.shown(100));
		assertEquals(1f, t.alpha(100));
		assertTrue(t.live(150, 50));
	}

	@Test
	void itLingersThenFadesThenGoes() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 500_000), 0);
		t.see(null, 50);
		assertEquals(1f, t.alpha(LINGER), "still up for the whole linger");
		assertFalse(t.live(LINGER, 50));
		assertEquals(0.5f, t.alpha(LINGER + EXIT / 2), 1e-6);
		assertEquals(0f, t.alpha(LINGER + EXIT));
		assertNull(t.shown(LINGER + EXIT));
	}

	@Test
	void withoutMotionItGoesAtTheEndOfTheLinger() {
		TargetTracker t = new TargetTracker(0);
		t.see(mob(1, 5), 0);
		assertEquals(1f, t.alpha(LINGER - 1));
		assertNull(t.shown(LINGER));
	}

	@Test
	void lookingAgainKeepsItUp() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 500_000), 0);
		assertFalse(t.see(mob(1, 500_000), 1900), "same target, same health: nothing to rebuild");
		assertEquals(1f, t.alpha(1900 + LINGER - 1));
	}

	@Test
	void healthChangeIsAChange() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 500_000), 0);
		assertTrue(t.see(mob(1, 400_000), 50));
		assertEquals(400_000, t.shown(50).health());
	}

	@Test
	void anotherTargetReplacesTheOldOneAtOnce() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 500_000), 0);
		t.see(null, 50);
		Target b = mob(2, 90);
		assertTrue(t.see(b, 1000));
		assertSame(b, t.shown(1000));
		assertEquals(1f, t.alpha(1000 + LINGER - 1));
	}

	@Test
	void unknownHealthStillShows() {
		TargetTracker t = new TargetTracker(EXIT);
		Target odd = new Target(3, TargetKind.FEL, "Fel", -1, -1);
		t.see(odd, 0);
		assertSame(odd, t.shown(0));
		assertFalse(odd.healthKnown());
		assertEquals(-1, odd.fraction());
	}

	@Test
	void aDeadMobLingersFromItsDeathOnly() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 10), 0);
		assertTrue(t.see(mob(1, 0), 100));
		assertFalse(t.see(mob(1, 0), 1500), "staring at the corpse does not keep the card");
		assertEquals(1f, t.alpha(100 + LINGER));
		assertNull(t.shown(100 + LINGER + EXIT));
	}

	@Test
	void aDeadMobsTagFlickeringBackIsIgnored() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 0), 0);
		assertFalse(t.see(mob(1, 10), 50));
		assertTrue(t.shown(50).dead());
	}

	@Test
	void aRevivedTeammateIsSeenAliveAtOnce() {
		// Only a mob's name tag flickers: a teammate who was dead and is back (revive, second life) is news, not noise.
		TargetTracker t = new TargetTracker(EXIT);
		Target dead = new Target(-100, TargetKind.TEAMMATE, "Steve", 0, -1, "Mage 42, dead", null);
		Target back = new Target(-100, TargetKind.TEAMMATE, "Steve", -1, -1, "Mage 42", null);
		t.see(dead, 0);
		assertTrue(t.see(back, 1500));
		assertSame(back, t.shown(1500));
		assertEquals(1f, t.alpha(1500 + LINGER - 1), "looking at them keeps the card up");
	}

	@Test
	void aBossBarThatRefillsAfterEmptyingIsFollowed() {
		// Between phases a boss bar may empty and fill again for the same boss: no tag flicker there either.
		TargetTracker t = new TargetTracker(EXIT);
		t.see(new Target(-3, TargetKind.BOSS, "Maxor", 0, 100), 0);
		assertTrue(t.see(new Target(-3, TargetKind.BOSS, "Maxor", 100, 100), 50));
		assertFalse(t.shown(50).dead());
	}

	@Test
	void forgetDropsItWithoutAFade() {
		TargetTracker t = new TargetTracker(EXIT);
		t.see(mob(1, 10), 0);
		t.forget();
		assertNull(t.shown(1));
		assertEquals(0f, t.alpha(1));
	}
}
