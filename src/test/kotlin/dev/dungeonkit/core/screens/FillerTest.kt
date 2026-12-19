package dev.dungeonkit.core.screens

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FillerTest {
	private val black = "minecraft:black_stained_glass_pane"
	private val grey = "minecraft:gray_stained_glass_pane"

	@Test
	fun blankBlackAndGreyPanesAreFiller() {
		assertTrue(Filler.isFiller(black, " "))
		assertTrue(Filler.isFiller(grey, " "))
		assertTrue(Filler.isFiller(black, ""))
		assertTrue(Filler.isFiller(grey, "§r "))
		assertTrue(Filler.isFiller(black, "§7"))
	}

	@Test
	fun aNamedPaneIsAButton() {
		// Hypixel's menus name the panes that do something: "Close" is a barrier, but a page or a locked slot is a named pane.
		assertFalse(Filler.isFiller(black, "§cLocked"))
		assertFalse(Filler.isFiller(grey, "Previous Page"))
		assertFalse(Filler.isFiller(grey, "§a-"))
	}

	@Test
	fun otherPanesAndItemsAreNeverFiller() {
		assertFalse(Filler.isFiller("minecraft:red_stained_glass_pane", " "))
		assertFalse(Filler.isFiller("minecraft:lime_stained_glass_pane", " "))
		assertFalse(Filler.isFiller("minecraft:light_gray_stained_glass_pane", " "))
		assertFalse(Filler.isFiller("minecraft:glass_pane", " "))
		assertFalse(Filler.isFiller("minecraft:barrier", " "))
		assertFalse(Filler.isPane("minecraft:chest"))
		assertTrue(Filler.isPane(grey))
	}
}
