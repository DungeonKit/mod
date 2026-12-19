package dev.dungeonkit.core.terminal;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class TerminalColourTest {
	@Test
	void wordsIncludingAliases() {
		assertEquals(Optional.of(TerminalColour.LIGHT_BLUE), TerminalColour.fromWords("LIGHT BLUE"));
		assertEquals(Optional.of(TerminalColour.LIGHT_GRAY), TerminalColour.fromWords("silver"));
		assertEquals(Optional.of(TerminalColour.LIGHT_GRAY), TerminalColour.fromWords("Light Grey"));
		assertEquals(Optional.of(TerminalColour.GRAY), TerminalColour.fromWords("grey"));
		assertEquals(Optional.of(TerminalColour.BLUE), TerminalColour.fromWords(" Blue "));
		assertTrue(TerminalColour.fromWords("teal").isEmpty());
		assertTrue(TerminalColour.fromWords(null).isEmpty());
	}

	@Test
	void itemIdBeatsName() {
		assertEquals(Optional.of(TerminalColour.LIGHT_BLUE), TerminalColour.ofItem("minecraft:light_blue_wool", "Wool"));
		assertEquals(Optional.of(TerminalColour.BLUE), TerminalColour.ofItem("minecraft:blue_concrete", "Light Blue"));
		assertEquals(Optional.of(TerminalColour.LIGHT_GRAY),
				TerminalColour.ofItem("minecraft:light_gray_stained_glass", ""));
	}

	@Test
	void twoWordColoursAreNotReadAsTheirLastWord() {
		assertNotEquals(Optional.of(TerminalColour.BLUE), TerminalColour.ofItem("minecraft:light_blue_dye", ""));
		assertNotEquals(Optional.of(TerminalColour.GRAY), TerminalColour.ofItem("", "Light Gray Wool"));
	}

	@Test
	void colourlessDyes() {
		assertEquals(Optional.of(TerminalColour.BLUE), TerminalColour.ofItem("minecraft:lapis_lazuli", "Lapis Lazuli"));
		assertEquals(Optional.of(TerminalColour.BLACK), TerminalColour.ofItem("minecraft:ink_sac", "Ink Sac"));
		assertEquals(Optional.of(TerminalColour.BROWN), TerminalColour.ofItem("minecraft:cocoa_beans", "Cocoa Beans"));
		assertEquals(Optional.of(TerminalColour.WHITE), TerminalColour.ofItem("minecraft:bone_meal", "Bone Meal"));
	}

	@Test
	void nameFallbackWhenTheIdHasNoColour() {
		assertEquals(Optional.of(TerminalColour.LIGHT_GRAY), TerminalColour.ofItem("minecraft:paper", "Silver Dye"));
		assertEquals(Optional.of(TerminalColour.RED), TerminalColour.ofItem(null, "Red Rose"));
		assertTrue(TerminalColour.ofItem("minecraft:stone", "Stone").isEmpty());
		assertTrue(TerminalColour.ofItem("minecraft:redstone", "Redstone").isEmpty());
	}
}
