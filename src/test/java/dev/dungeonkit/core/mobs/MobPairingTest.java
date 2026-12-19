package dev.dungeonkit.core.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.mobs.MobPairing.Body;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobPairingTest {
	private static final double TX = 10, TY = 72, TZ = -4;

	private static int pick(MobKind kind, List<Body> bodies) {
		return MobPairing.pick(TX, TY, TZ, kind, bodies, id -> false);
	}

	@Test
	void picksTheBodyUnderTheTag() {
		List<Body> bodies = List.of(new Body(7, TX, TY - 2, TZ, false));
		assertEquals(0, pick(MobKind.STARRED, bodies));
	}

	@Test
	void nearestOfSeveralWins() {
		List<Body> bodies = List.of(new Body(1, TX + 0.9, TY - 3, TZ, false), new Body(2, TX, TY - 2, TZ + 0.1, false),
				new Body(3, TX - 0.5, TY - 3.4, TZ, false));
		assertEquals(1, pick(MobKind.STARRED, bodies));
	}

	@Test
	void nothingNearIsMinusOne() {
		assertEquals(-1, pick(MobKind.STARRED, List.of()));
		assertEquals(-1, pick(MobKind.STARRED, List.of(new Body(1, TX + 1.5, TY - 2, TZ, false))));
	}

	@Test
	void playersOnlyForMinibosses() {
		List<Body> teammateCloser = List.of(new Body(1, TX, TY - 1.8, TZ, true), new Body(2, TX + 0.8, TY - 2, TZ,
				false));
		assertEquals(1, pick(MobKind.STARRED, teammateCloser), "a teammate is never a starred mob");
		assertEquals(1, pick(MobKind.FEL, teammateCloser));
		assertEquals(0, pick(MobKind.MINIBOSS, teammateCloser), "Shadow Assassins are player-shaped");
		assertEquals(-1, pick(MobKind.STARRED, List.of(new Body(1, TX, TY - 2, TZ, true))));
	}

	@Test
	void reachIsABoxUnderTheTag() {
		assertTrue(MobPairing.inReach(TX, TY, TZ, TX + 1, TY - 3.5, TZ - 1), "edges count");
		assertTrue(MobPairing.inReach(TX, TY, TZ, TX, TY + 0.5, TZ));
		assertFalse(MobPairing.inReach(TX, TY, TZ, TX, TY - 3.6, TZ), "too far under");
		assertFalse(MobPairing.inReach(TX, TY, TZ, TX, TY + 0.6, TZ), "above the tag");
		assertFalse(MobPairing.inReach(TX, TY, TZ, TX + 1.01, TY - 2, TZ));
		assertFalse(MobPairing.inReach(TX, TY, TZ, TX, TY - 2, TZ - 1.01));
	}

	@Test
	void outOfReachIsSkippedEvenWhenItIsTheOnlyOne() {
		assertEquals(-1, pick(MobKind.MINIBOSS, List.of(new Body(1, TX, TY - 5, TZ, false))));
	}

	/** Regression: a second tag whose nearest body is taken finds its own instead of being dropped. */
	@Test
	void eachBodyOnceASecondTagTakesTheNextNearest() {
		List<Body> pack = List.of(new Body(1, TX, TY - 2, TZ, false), new Body(2, TX + 0.7, TY - 2, TZ, false));
		Set<Integer> taken = new HashSet<>();
		int first = MobPairing.pick(TX, TY, TZ, MobKind.STARRED, pack, taken::contains);
		assertEquals(0, first);
		taken.add(pack.get(first).id());
		int second = MobPairing.pick(TX + 0.2, TY, TZ, MobKind.STARRED, pack, taken::contains);
		assertEquals(1, second);
		taken.add(pack.get(second).id());
		assertEquals(-1, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, pack, taken::contains), "no body left");
	}

	/** Since 132: Hypixel spawns the mob right before its tag, so the tag's id - 1 wins over a mob that stands nearer. */
	@Test
	void theTagsOwnMobWinsOverANearerOne() {
		List<Body> two = List.of(new Body(40, TX + 0.1, TY - 2, TZ, false), new Body(41, TX + 0.8, TY - 2, TZ, false));
		assertEquals(1, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, two, id -> false, 41));
		assertEquals(0, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, two, id -> false, MobPairing.ANY));
		assertEquals(0, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, two, id -> false, 99), "an id that isn't near: nearest");
	}

	@Test
	void theOwnMobStillHasToQualify() {
		List<Body> far = List.of(new Body(40, TX, TY - 2, TZ, false), new Body(41, TX, TY - 5, TZ, false));
		assertEquals(0, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, far, id -> false, 41), "out of reach");
		List<Body> taken = List.of(new Body(40, TX, TY - 2, TZ, false), new Body(41, TX + 0.5, TY - 2, TZ, false));
		assertEquals(0, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, taken, id -> id == 41, 41), "already another tag's");
		List<Body> player = List.of(new Body(40, TX + 0.5, TY - 2, TZ, false), new Body(41, TX, TY - 2, TZ, true));
		assertEquals(0, MobPairing.pick(TX, TY, TZ, MobKind.STARRED, player, id -> false, 41), "a player is no starred mob");
		assertEquals(1, MobPairing.pick(TX, TY, TZ, MobKind.MINIBOSS, player, id -> false, 41));
	}

	@Test
	void aWithermancersMobIsThreeBeforeItsTag() {
		assertEquals(99, MobPairing.bodyId(100, "Zombie Commander"));
		assertEquals(97, MobPairing.bodyId(100, "Withermancer"), "its two skulls come in between");
		assertEquals(97, MobPairing.bodyId(100, "Super withermancer"));
	}

	/** The scene of the staged run: a plain mob nearer the tag than the starred one it belongs to. */
	@Test
	void twoCloseTogetherEachTagKeepsItsOwn() {
		List<Body> pack = List.of(new Body(10, TX + 0.6, TY - 2, TZ, false), new Body(12, TX - 0.2, TY - 2, TZ, false));
		Set<Integer> taken = new HashSet<>();
		int first = MobPairing.pick(TX, TY, TZ, MobKind.STARRED, pack, taken::contains, MobPairing.bodyId(11, "Zombie"));
		assertEquals(0, first);
	}
}
