package dev.dungeonkit.ui.draw

import dev.dungeonkit.ui.config.ConfigLayout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ResetMarkTest {
	private fun pixels(): Set<Pair<Int, Int>> {
		val out = mutableSetOf<Pair<Int, Int>>()
		ResetMark.draw({ x0, y0, x1, y1, _ ->
			for (x in x0 until x1) for (y in y0 until y1) out += x to y
		}, 10, 20, 0xFFFFFFFF.toInt())
		return out
	}

	@Test
	fun theColumnIsTheResetColumn() = assertEquals(ConfigLayout.RESET_WIDTH, ResetMark.COLUMN)

	@Test
	fun sevenSquareCentredInTheColumnOnTheLetters() {
		val p = pixels()
		assertEquals(12..18, p.minOf { it.first }..p.maxOf { it.first })
		assertEquals(20..26, p.minOf { it.second }..p.maxOf { it.second }, "a letter's 7 px")
	}

	@Test
	fun aRingOpenAtTheTopRightWithAnArrowheadThere() {
		val p = pixels()
		// The ring: left side, bottom and the right side's lower half.
		for (y in 22..24) assertTrue(12 to y in p, "left side at $y")
		for (x in 14..16) assertTrue(x to 26 in p, "bottom at $x")
		assertTrue(18 to 24 in p, "right side below the gap")
		// The gap: between the ring's top and the arrowhead, and under the arrowhead on the right side.
		assertTrue(16 to 20 !in p, "gap at the top")
		assertTrue(18 to 23 !in p, "gap on the right")
		// The arrowhead: a solid triangle in the top-right corner, its tip at the top.
		assertEquals(setOf(18 to 20, 17 to 21, 18 to 21, 16 to 22, 17 to 22, 18 to 22),
			p.filter { it.first >= 16 && it.second <= 22 }.toSet())
		// Hollow in the middle.
		assertTrue(15 to 23 !in p)
	}
}
