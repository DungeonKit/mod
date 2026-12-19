package dev.dungeonkit.core.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.mobs.StarredName;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TargetTest {
	@Test
	void mobFromItsTagWithMax() {
		Target t = Target.mob(7, StarredName.parse("§8[§7Lv90§8] §6✯ §cSkeleton Master §e512k§f/§a1.2M§c❤").orElseThrow());
		assertEquals(TargetKind.STARRED, t.kind());
		assertEquals("Skeleton Master", t.name());
		assertEquals(512_000, t.health());
		assertEquals(1_200_000, t.max());
		assertEquals(512_000 / 1_200_000.0, t.fraction(), 1e-9);
		assertEquals("512k/1.2M", HealthText.of(t));
	}

	@Test
	void mobWithoutMaxHasNoFraction() {
		Target t = Target.mob(7, StarredName.parse("§6✯ §dFel §a250k§c❤").orElseThrow());
		assertEquals(TargetKind.FEL, t.kind());
		assertEquals(-1, t.max());
		assertEquals(-1, t.fraction());
		assertEquals("250k", HealthText.of(t));
	}

	@Test
	void mobWithoutHealthReadsQuestionMark() {
		Target t = Target.mob(7, StarredName.parse("§6✯  §cSuper   Archer").orElseThrow());
		assertEquals("?", HealthText.of(t));
	}

	@Test
	void minibossKind() {
		Target t = Target.mob(1, StarredName.parse("§cLost Adventurer §a4M§f/§a4M§c❤").orElseThrow());
		assertEquals(TargetKind.MINIBOSS, t.kind());
		assertEquals(1.0, t.fraction());
	}

	@Test
	void teammateDetailIsClassAndLevel() {
		PartyMember m = new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(42), false);
		Target t = Target.teammate(3, m, 30, 40);
		assertEquals(TargetKind.TEAMMATE, t.kind());
		assertEquals("Mage 42", t.detail());
		assertEquals(0.75, t.fraction());
	}

	@Test
	void deadTeammateReadsDeadAndZero() {
		PartyMember m = new PartyMember("Alex", Optional.empty(), OptionalInt.empty(), true);
		Target t = Target.teammate(3, m, 30, 40);
		assertEquals("dead", t.detail());
		assertTrue(t.dead());
	}

	@Test
	void teammateWithNothingKnownHasNoDetail() {
		PartyMember m = new PartyMember("Alex", Optional.empty(), OptionalInt.empty(), false);
		assertNull(Target.teammate(3, m, -1, -1).detail());
	}

	@Test
	void fractionIsClamped() {
		assertEquals(1.0, new Target(1, TargetKind.BOSS, "Maxor", 120, 100).fraction());
	}

	@Test
	void healthTextIsShortLikeTheTags() {
		assertEquals("950", HealthText.of(950));
		assertEquals("12.5k", HealthText.of(12_500));
		assertEquals("1k", HealthText.of(1_000));
		assertEquals("512k", HealthText.of(512_000));
		assertEquals("1.2M", HealthText.of(1_250_000));
		assertEquals("100M", HealthText.of(100_000_000));
		assertEquals("1.4B", HealthText.of(1_400_000_000));
		assertEquals("?", HealthText.of(-1));
	}

	@Test
	void onlyTheMarkedKindsReadTheirHealthFromATag() {
		for (TargetKind k : TargetKind.values()) {
			assertEquals(k != TargetKind.BOSS && k != TargetKind.TEAMMATE, k.fromTag(), k.name());
		}
	}
}
