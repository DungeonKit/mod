package dev.dungeonkit.ui.draw

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChevronTest {
	/** The pixels a drawing covers, as (x, y) pairs. */
	private fun pixels(open: Boolean): Set<Pair<Int, Int>> {
		val out = mutableSetOf<Pair<Int, Int>>()
		Chevron.draw({ x0, y0, x1, y1, _ ->
			for (x in x0 until x1) for (y in y0 until y1) out += x to y
		}, 10, 20, open, 0xFFFFFFFF.toInt())
		return out
	}

	@Test
	fun openPointsDownFiveAcrossThreeDeep() {
		val p = pixels(open = true)
		assertEquals(5 + 3 + 1, p.size)
		assertEquals(11..15, p.minOf { it.first }..p.maxOf { it.first })
		assertEquals(22..24, p.minOf { it.second }..p.maxOf { it.second })
		assertEquals(setOf(13 to 24), p.filter { it.second == 24 }.toSet(), "the tip in the middle of the column")
	}

	@Test
	fun shutPointsRightFiveTallThreeDeep() {
		val p = pixels(open = false)
		assertEquals(5 + 3 + 1, p.size)
		assertEquals(12..14, p.minOf { it.first }..p.maxOf { it.first })
		assertEquals(21..25, p.minOf { it.second }..p.maxOf { it.second })
		assertEquals(setOf(14 to 23), p.filter { it.first == 14 }.toSet(), "the tip on the letters' middle")
	}

	@Test
	fun bothFitTheColumnAndTheLetters() {
		for (open in listOf(true, false)) {
			val p = pixels(open)
			assert(p.all { it.first in 10 until 10 + Chevron.WIDTH }) { "inside the column: $p" }
			assert(p.all { it.second in 20 until 27 }) { "inside a letter's 7 px: $p" }
		}
	}
}
