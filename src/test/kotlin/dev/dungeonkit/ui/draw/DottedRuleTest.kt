package dev.dungeonkit.ui.draw

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Orbit's dotted rule (docs/DESIGN.md "Orbit, the space theme"): which pixels, both ends, odd and even widths, and one run of dots per rule. */
class DottedRuleTest {
	private class Recorder : DrawGeometry.FillSink {
		val pixels = sortedSetOf<Int>()
		var fills = 0
		var runs = 0

		override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, argb: Int) {
			fills++
			for (x in x0 until x1) assertTrue(pixels.add(x), "pixel $x drawn twice")
		}

		override fun dots(x: Int, y: Int, count: Int, argb: Int) {
			runs++
			super.dots(x, y, count, argb)
		}
	}

	private fun dotted(x0: Int, x1: Int) = Recorder().also { DrawGeometry.rule(it, x0, x1, 3, COLOUR, true) }

	@Test
	fun everyWidthLeavesAGapAtBothEndsAndDotsEverySecondPixel() {
		for (w in 0..40) {
			val r = dotted(10, 10 + w)
			val expected = (11 until 10 + w - 1 step 2).toSortedSet()
			assertEquals(expected, r.pixels, "width $w")
			assertEquals(DrawGeometry.dotCount(10, 10 + w), expected.size, "count, width $w")
			assertTrue(r.pixels.none { it == 10 || it == 10 + w - 1 }, "no dot on either end, width $w")
		}
	}

	@Test
	fun oddWidthsEndOnADotOneInFromTheEndEvenWidthsTwoIn() {
		assertEquals(19, dotted(10, 21).pixels.last(), "width 11: 10 + 1 .. 19, the end pixel 20 clear")
		assertEquals(19, dotted(10, 22).pixels.last(), "width 12: 20 would be a dot but stands next to the end gap")
		assertEquals(sortedSetOf(11), dotted(10, 13).pixels, "width 3: one dot in the middle")
		assertTrue(dotted(10, 12).pixels.isEmpty(), "width 2: no room")
	}

	@Test
	fun aRuleIsOneRunOfDotsNotAFillPerPixel() {
		val r = dotted(0, 120)
		assertEquals(1, r.runs, "the game's sink draws a run as one blit")
		assertEquals(59, r.pixels.size)
		val none = dotted(0, 2)
		assertEquals(0, none.runs, "no run for no dots")
		val clear = Recorder().also { DrawGeometry.rule(it, 0, 120, 3, 0x00FFFFFF, true) }
		assertEquals(0, clear.runs + clear.fills)
	}

	@Test
	fun aSolidRuleNeverAsksForDots() {
		val r = Recorder().also { DrawGeometry.rule(it, 0, 120, 3, COLOUR, false) }
		assertEquals(0, r.runs)
		assertEquals(1, r.fills)
	}

	private companion object {
		const val COLOUR = 0xFF4D5670.toInt()
	}
}
