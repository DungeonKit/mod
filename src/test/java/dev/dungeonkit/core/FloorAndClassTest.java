package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FloorAndClassTest {
	@Test
	void parsesFloorCodes() {
		assertEquals(Optional.of(new Floor(false, 7)), Floor.parse("F7"));
		assertEquals(Optional.of(new Floor(true, 3)), Floor.parse("m3"));
		assertEquals(Optional.of(Floor.ENTRANCE), Floor.parse("E"));
		assertEquals("M3", Floor.parse("M3").orElseThrow().code());
		assertEquals("E", Floor.ENTRANCE.code());
	}

	@Test
	void rejectsBadFloorCodes() {
		assertTrue(Floor.parse("F8").isEmpty());
		assertTrue(Floor.parse("M0").isEmpty());
		assertTrue(Floor.parse("X1").isEmpty());
		assertTrue(Floor.parse("").isEmpty());
		assertTrue(Floor.parse(null).isEmpty());
		assertThrows(IllegalArgumentException.class, () -> new Floor(true, 0));
		assertThrows(IllegalArgumentException.class, () -> new Floor(false, 8));
	}

	@Test
	void parsesClasses() {
		assertEquals(Optional.of(DungeonClass.MAGE), DungeonClass.parse("Mage"));
		assertEquals(Optional.of(DungeonClass.BERSERK), DungeonClass.parse("Berserker"));
		assertEquals(Optional.of(DungeonClass.BERSERK), DungeonClass.parse("berserk"));
		assertEquals(Optional.of(DungeonClass.HEALER), DungeonClass.parse(" HEALER "));
		assertEquals(Optional.of(DungeonClass.ARCHER), DungeonClass.parse("Archer"));
		assertEquals(Optional.of(DungeonClass.TANK), DungeonClass.parse("Tank"));
		assertTrue(DungeonClass.parse("DEAD").isEmpty());
		assertTrue(DungeonClass.parse(null).isEmpty());
	}

	@Test
	void bossNamesPerFloor() {
		assertEquals(java.util.Set.of("Bonzo"), Floor.parse("F1").orElseThrow().bossNames());
		assertEquals(Floor.parse("F4").orElseThrow().bossNames(), Floor.parse("M4").orElseThrow().bossNames());
		assertTrue(Floor.parse("M7").orElseThrow().bossNames().contains("Wither King"));
		assertTrue(!Floor.parse("F7").orElseThrow().bossNames().contains("Wither King"));
		assertTrue(Floor.ENTRANCE.bossNames().isEmpty());
		for (int n = 1; n <= 7; n++) assertTrue(!new Floor(false, n).bossNames().isEmpty(), "F" + n);
	}

	@Test
	void everyClassHasItsOwnLetter() {
		assertEquals("HMBAT", java.util.Arrays.stream(DungeonClass.values()).map(DungeonClass::letter).collect(java.util.stream.Collectors.joining()));
	}

	@Test
	void corePackagesLayerOneWay() throws java.io.IOException {
		// model <- parse <- dungeon: model imports no core package, parse never imports dungeon.
		assertNoImport("model", "dev.dungeonkit.core.");
		assertNoImport("parse", "dev.dungeonkit.core.dungeon");
		assertNoImport("parse", "dev.dungeonkit.core.event");
	}

	private static void assertNoImport(String pkg, String forbidden) throws java.io.IOException {
		java.nio.file.Path dir = java.nio.file.Path.of("src/main/java/dev/dungeonkit/core", pkg);
		try (var files = java.nio.file.Files.list(dir)) {
			for (var f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
				String src = java.nio.file.Files.readString(f);
				assertTrue(!src.contains("import " + forbidden), f + " must not import " + forbidden);
			}
		}
	}
}
