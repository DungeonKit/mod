package dev.dungeonkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class SmokeTest {
	@Test
	void modIdIsStable() {
		assertEquals("dungeonkit", DungeonKit.MOD_ID);
	}
}
