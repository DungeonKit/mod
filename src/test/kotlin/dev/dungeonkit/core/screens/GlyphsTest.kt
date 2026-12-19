package dev.dungeonkit.core.screens

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GlyphsTest {
	private val all = listOf(Glyphs.CRAFTING_ARROW, Glyphs.FURNACE_FLAME, Glyphs.FURNACE_ARROW, Glyphs.BREWING_COIL,
		Glyphs.BREWING_BUBBLES, Glyphs.BREWING_ARROW, Glyphs.BREWING_CHANNELS, Glyphs.ANVIL_HAMMER, Glyphs.ANVIL_PLUS,
		Glyphs.ANVIL_ARROW, Glyphs.ANVIL_ERROR_CROSS, Glyphs.ANVIL_ERROR_ARROW, Glyphs.SMITHING_HAMMER, Glyphs.SMITHING_ARROW,
		Glyphs.SMITHING_ERROR_CROSS, Glyphs.SMITHING_ERROR_ARROW, Glyphs.GRINDSTONE_ARROW, Glyphs.GRINDSTONE_ERROR_CROSS,
		Glyphs.GRINDSTONE_ERROR_ARROW)

	@Test
	fun everyShapeLiesInsideTheMachineAboveThePlayersInventory() {
		for (g in all) {
			assertTrue(g.size > 0)
			for (i in 0 until g.size) {
				assertTrue(g.x(i) in 7..168 && g.x(i) + g.length(i) <= 169, "x in the frame")
				// The player's inventory starts at y 83 in every machine (its cells at 84); the anvil's hammer starts at y 7,
				// left of its title (x 60).
				assertTrue(g.y(i) in 6..80, "y above the player's inventory")
				assertTrue(g.length(i) > 0)
			}
		}
	}

	@Test
	fun runsGoRowByRowAndNeverOverlap() {
		for (g in all) {
			for (i in 1 until g.size) {
				val sameRow = g.y(i) == g.y(i - 1)
				assertTrue(g.y(i) > g.y(i - 1) || (sameRow && g.x(i) > g.x(i - 1) + g.length(i - 1)), "run $i after ${i - 1}")
			}
		}
	}

	@Test
	fun theArrowsAreTheGamesShape() {
		// 22 px from the shaft's start to the head's tip, the tip on the shaft's middle row, 15 rows tall.
		for (arrow in listOf(Glyphs.CRAFTING_ARROW, Glyphs.FURNACE_ARROW, Glyphs.SMITHING_ARROW, Glyphs.GRINDSTONE_ARROW)) {
			val rows = (0 until arrow.size).map { arrow.y(it) }.distinct()
			assertEquals(15, rows.size)
			val widest = (0 until arrow.size).maxBy { arrow.x(it) + arrow.length(it) }
			assertEquals(rows[7], arrow.y(widest))
			assertEquals(22, (0 until arrow.size).maxOf { arrow.x(it) + arrow.length(it) } - (0 until arrow.size).minOf { arrow.x(it) })
		}
	}

	@Test
	fun theAnvilsErrorLeavesPartOfItsArrowAndCrossesTheRest() {
		val arrow = pixels(Glyphs.ANVIL_ARROW)
		val left = pixels(Glyphs.ANVIL_ERROR_ARROW)
		val cross = pixels(Glyphs.ANVIL_ERROR_CROSS)
		assertTrue(arrow.containsAll(left), "what the error leaves is part of the arrow")
		assertTrue(left.size < arrow.size)
		assertTrue(cross.intersect(left).isEmpty())
		// The error sprite is 28x21 at (99, 45).
		assertTrue(cross.all { (x, y) -> x in 99 until 127 && y in 45 until 66 })
	}

	@Test
	fun theSmithingErrorLeavesPartOfItsArrowAndCrossesTheRest() {
		val arrow = pixels(Glyphs.SMITHING_ARROW)
		val left = pixels(Glyphs.SMITHING_ERROR_ARROW)
		val cross = pixels(Glyphs.SMITHING_ERROR_CROSS)
		assertTrue(arrow.containsAll(left))
		assertTrue(left.size < arrow.size)
		assertTrue(cross.intersect(left).isEmpty())
		assertTrue(cross.all { (x, y) -> x in 65 until 93 && y in 46 until 67 })
	}

	@Test
	fun theGrindstonesErrorLeavesPartOfItsArrowAndCrossesTheRest() {
		val arrow = pixels(Glyphs.GRINDSTONE_ARROW)
		val left = pixels(Glyphs.GRINDSTONE_ERROR_ARROW)
		val cross = pixels(Glyphs.GRINDSTONE_ERROR_CROSS)
		assertTrue(arrow.containsAll(left))
		assertTrue(left.size < arrow.size)
		assertTrue(cross.intersect(left).isEmpty())
		// The error sprite is 28x21 at (92, 31); the result's cell starts at x 129.
		assertTrue((cross + arrow).all { (x, y) -> x in 92 until 120 && y in 31 until 52 })
	}

	@Test
	fun theVillagersShapesLieInItsTradePartAndOutOfStockCrossesTheArrow() {
		val arrow = pixels(Glyphs.VILLAGER_ARROW)
		val left = pixels(Glyphs.VILLAGER_OUT_ARROW)
		val cross = pixels(Glyphs.VILLAGER_OUT_CROSS)
		// Right of the trade list (x 99 on) and above the player's inventory (y 83), in the 276-wide frame.
		assertTrue((arrow + left + cross).all { (x, y) -> x in 99 until 276 && y in 0 until 83 })
		assertTrue(arrow.containsAll(left), "what out of stock leaves is part of the arrow")
		assertTrue(left.size < arrow.size)
		assertTrue(cross.intersect(left).isEmpty())
		// The out of stock sprite is 28x21 at (182, 35).
		assertTrue(cross.all { (x, y) -> x in 182 until 210 && y in 35 until 56 })
	}

	@Test
	fun aTradeButtonsArrowsFitTheirTenByNineSprite() {
		val out = pixels(Glyphs.TRADE_OUT_ARROW) + pixels(Glyphs.TRADE_OUT_CROSS)
		assertTrue((pixels(Glyphs.TRADE_ARROW) + out).all { (x, y) -> x in 0 until 10 && y in 0 until 9 })
		assertTrue(pixels(Glyphs.TRADE_OUT_ARROW).intersect(pixels(Glyphs.TRADE_OUT_CROSS)).isEmpty())
	}

	private fun pixels(g: Glyph): Set<Pair<Int, Int>> =
		(0 until g.size).flatMap { i -> (0 until g.length(i)).map { g.x(i) + it to g.y(i) } }.toSet()

	@Test
	fun runsComeInThrees() {
		assertThrows<IllegalArgumentException> { Glyph(intArrayOf(1, 2)) }
	}
}
