package dev.dungeonkit.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class HexColourTest {
	@Test
	void sixDigitsAreOpaqueEightCarryAlpha() {
		assertEquals(0xFFB78CFF, HexColour.parse("#B78CFF"));
		assertEquals(0xFFB78CFF, HexColour.parse(" b78cff "));
		assertEquals(0xCC000000, HexColour.parse("#CC000000"));
		assertEquals(0x00000000, HexColour.parse("00000000"));
	}

	@Test
	void anythingElseIsNull() {
		for (String s : new String[] {null, "", "#", "#FFF", "#FFFFFFF", "#FFFFFFFFF", "#-12345", "+123456", "#GG0000", "##FFFFFF"}) {
			assertNull(HexColour.parse(s), s);
		}
	}

	@Test
	void formatIsTheShortestFormThatReadsBack() {
		assertEquals("#B78CFF", HexColour.format(0xFFB78CFF));
		assertEquals("#CC000000", HexColour.format(0xCC000000));
		assertEquals("#00000000", HexColour.format(0));
		for (int argb : new int[] {0xFFB78CFF, 0xCC000000, 0x1AFFFFFF, 0, -1}) {
			assertEquals(argb, HexColour.parse(HexColour.format(argb)));
		}
	}
}
