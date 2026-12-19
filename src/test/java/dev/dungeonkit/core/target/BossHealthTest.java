package dev.dungeonkit.core.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.dungeonkit.core.model.Floor;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BossHealthTest {
	private static final Optional<Floor> F7 = Floor.parse("F7"), M7 = Floor.parse("M7"), F4 = Floor.parse("F4"),
			M4 = Floor.parse("M4"), F3 = Floor.parse("F3");

	@Test
	void witherLordsHaveTheirMaximaPerMode() {
		assertEquals(100_000_000L, BossHealth.max("Maxor", F7));
		assertEquals(800_000_000L, BossHealth.max("Maxor", M7));
		assertEquals(400_000_000L, BossHealth.max("Storm", F7));
		assertEquals(1_000_000_000L, BossHealth.max("Storm", M7));
		assertEquals(750_000_000L, BossHealth.max("Goldor", F7));
		assertEquals(1_200_000_000L, BossHealth.max("Goldor", M7));
		assertEquals(1_000_000_000L, BossHealth.max("Necron", F7));
		assertEquals(1_400_000_000L, BossHealth.max("Necron", M7));
	}

	@Test
	void thornAndTheWatcherCountSmall() {
		assertEquals(4, BossHealth.max("Thorn", F4));
		assertEquals(6, BossHealth.max("Thorn", M4));
		assertEquals(11, BossHealth.max("The Watcher", F3));
		assertEquals(8, BossHealth.max("The Watcher", Optional.empty()), "unknown floor: the base");
	}

	@Test
	void marksRoundTheNameDontCount() {
		assertEquals(400_000_000L, BossHealth.max("﴾ Storm ﴿", F7));
		assertEquals("Storm", BossHealth.of("﴾ Storm ﴿", 1f, F7).name());
		assertEquals(-1, BossHealth.max("﴾ Storm's Echo ﴿", F7), "still the whole name");
		assertEquals(-1, BossHealth.max("﴾ ﴿", F7));
	}

	@Test
	void anUnknownFloorIsNormalMode() {
		assertEquals(100_000_000L, BossHealth.max("Maxor", Optional.empty()));
	}

	@Test
	void otherBarsAreNoTarget() {
		assertEquals(-1, BossHealth.max("Wither King", M7));
		assertEquals(-1, BossHealth.max("Maxor is angry", F7));
		assertEquals(-1, BossHealth.max(null, F7));
		assertNull(BossHealth.of("Bonzo", 0.5f, Floor.parse("F1")));
	}

	@Test
	void healthIsTheBarsShareOfTheMaximum() {
		Target t = BossHealth.of("  Storm ", 0.25f, M7);
		assertEquals(TargetKind.BOSS, t.kind());
		assertEquals("Storm", t.name());
		assertEquals(250_000_000L, t.health());
		assertEquals(1_000_000_000L, t.max());
		assertEquals("250M/1B", HealthText.of(t));
	}

	@Test
	void aBarOutOfRangeIsClamped() {
		assertEquals(4, BossHealth.of("Thorn", 1.5f, F4).health());
		assertEquals(0, BossHealth.of("Thorn", -0.1f, F4).health());
		assertEquals(0, BossHealth.of("Thorn", Float.NaN, F4).health());
	}

	@Test
	void theSameBossKeepsItsIdAsTheBarMoves() {
		assertEquals(BossHealth.of("Goldor", 0.9f, F7).id(), BossHealth.of("Goldor", 0.2f, F7).id());
		assertNotEquals(BossHealth.of("Goldor", 0.9f, F7).id(), BossHealth.of("Necron", 0.9f, F7).id());
		assertEquals(-1, BossHealth.of("The Watcher", 1f, F7).id());
	}
}
