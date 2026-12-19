package dev.dungeonkit.core.event;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ActionBarEventTest {
	@Test
	void featuresReadTheCleanTextAndCapturesTheRawOne() {
		ActionBarEvent e = ActionBarEvent.of("§c1,200/1,500❤     §73/7 Secrets ");
		assertEquals("1,200/1,500❤     3/7 Secrets", e.plain());
		assertEquals("§c1,200/1,500❤     §73/7 Secrets ", e.raw());
	}

	@Test
	void theNewerGlyphsAreReadAsTheOldOnesButKeptInTheRawText() {
		ActionBarEvent e = ActionBarEvent.of("§c1,200/1,500\uE010     §b80/890\uE003 Mana");
		assertEquals("1,200/1,500❤     80/890✎ Mana", e.plain());
		assertEquals("§c1,200/1,500\uE010     §b80/890\uE003 Mana", e.raw());
	}
}
