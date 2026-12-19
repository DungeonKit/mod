package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.text.Text;
import org.junit.jupiter.api.Test;

class TextTest {
	@Test
	void stripsFormattingCodes() {
		assertEquals("Hello world", Text.stripFormatting("§a§lHello §rworld"));
	}

	@Test
	void stripHandlesNullEmptyAndTrailingSection() {
		assertEquals("", Text.stripFormatting(null));
		assertEquals("", Text.stripFormatting(""));
		assertEquals("abc", Text.stripFormatting("abc§"));
	}

	@Test
	void stripLeavesPlainTextUntouched() {
		String s = "no codes here";
		assertEquals(s, Text.stripFormatting(s));
	}

	@Test
	void cleanLineDropsEmojiFillerButKeepsSymbols() {
		assertEquals("⏣ The Catacombs (F7)", Text.cleanLine(" §7⏣ §cThe Catacombs §7(F7)🎂"));
		assertEquals("The Catacombs (M3)", Text.cleanLine("The Catacombs 👾(M3)"));
		assertEquals("Steve 20,481❤ ✔ ✖ ☠", Text.cleanLine("Steve 20,481§c❤ ✔ ✖ ☠"));
		assertEquals("ab", Text.cleanLine("a​b️"));
		assertEquals("Village", Text.cleanLine("⚽Village"));
	}

	/** Hypixel's second set of stat glyphs, by the player's font setting: private-use characters, so written as escapes. */
	@Test
	void cleanLineTurnsTheNewerStatGlyphsIntoTheOldSymbols() {
		assertEquals("1,200/1,500❤ 450❈ 567/890✎ 100ʬ 5/10♨",
				Text.cleanLine("§c1,200/1,500\uE010 §a450\uE008 §b567/890\uE003 §3100\uE017 §45/10\uE028"));
		assertEquals("near the \uE067 camp", Text.cleanLine("near the \uE067 camp"), "others stay as they are");
	}

	@Test
	void stripFormattingLeavesTheNewerGlyphsAlone() {
		assertEquals("900\uE010", Text.stripFormatting("§c900\uE010"));
	}
}
