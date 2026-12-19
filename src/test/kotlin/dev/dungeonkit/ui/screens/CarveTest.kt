package dev.dungeonkit.ui.screens

import dev.dungeonkit.ui.draw.DrawGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The theme details of [Carve], painted into a pixel grid: every pixel once, the notches where they belong. */
class CarveTest {
	private class Grid(val w: Int, val h: Int) : DrawGeometry.FillSink {
		val px = IntArray(w * h)
		val hits = IntArray(w * h)

		override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, argb: Int) {
			for (y in y0 until y1) for (x in x0 until x1) {
				px[y * w + x] = argb
				hits[y * w + x]++
			}
		}

		override fun dots(x: Int, y: Int, count: Int, argb: Int) = Unit

		operator fun get(x: Int, y: Int) = px[y * w + x]
	}

	private val fill = 0xFF202020.toInt()
	private val border = 0xFF808080.toInt()

	@Test
	fun aNotchedSlabPaintsEveryPixelOnceAndLeavesTheNotchesEmpty() {
		for (n in listOf(Carve.BUTTON_NOTCH, Carve.WINDOW_NOTCH)) {
			val g = Grid(40, 20)
			Carve.notchedSlab(g, 0, 0, 40, 20, fill, border, n)
			assertTrue(g.hits.all { it <= 1 }, "n=$n: no pixel twice (fades stay even)")
			for ((cx, cy) in listOf(0 to 0, 39 to 0, 0 to 19, 39 to 19)) {
				val xs = if (cx == 0) 0 until n else 40 - n until 40
				val ys = if (cy == 0) 0 until n else 20 - n until 20
				for (x in xs) for (y in ys) assertEquals(0, g[x, y], "n=$n: notch at $x,$y empty")
			}
			// The step's corner is border; just inside it is face.
			assertEquals(border, g[n, n])
			assertEquals(border, g[39 - n, 19 - n])
			assertEquals(fill, g[n + 1, n + 1])
			assertEquals(fill, g[20, 10])
			// Outside the notches the edge is whole.
			assertEquals(border, g[n, 0]); assertEquals(border, g[0, n]); assertEquals(border, g[39, 19 - n]); assertEquals(border, g[39 - n, 19])
			val painted = g.hits.count { it == 1 }
			assertEquals(40 * 20 - 4 * n * n, painted, "n=$n: all but the four notches")
		}
	}

	@Test
	fun theNotchesAloneAreTheBordersSteps() {
		val slab = Grid(40, 20)
		Carve.notchedSlab(slab, 0, 0, 40, 20, 0, border, 2)
		val steps = Grid(40, 20)
		Carve.notches(steps, 0, 0, 40, 20, 2, border)
		for (i in steps.px.indices) if (steps.px[i] != 0) assertEquals(border, slab.px[i], "a step lies on the border")
		assertEquals(4 * (2 * 2 - 1), steps.hits.count { it > 0 }, "three pixels a notch")
		assertTrue(steps.hits.all { it <= 1 })
	}

	@Test
	fun tooSmallForNotchesIsAPlainSlab() {
		val g = Grid(6, 6)
		Carve.notchedSlab(g, 0, 0, 6, 6, fill, border, 2)
		assertEquals(fill, g[2, 2])
		assertEquals(0, g[0, 0])
		assertEquals(border, g[1, 0])
	}

	@Test
	fun orbitsPortsStandInFromBothEndsAboutTheMiddle() {
		val g = Grid(60, 20)
		Carve.ports(g, 0, 0, 60, 20, border)
		assertEquals(2 * 2 * Carve.PORT_HALF, g.hits.count { it > 0 })
		for (y in 10 - Carve.PORT_HALF until 10 + Carve.PORT_HALF) {
			assertEquals(border, g[Carve.PORT_IN, y])
			assertEquals(border, g[59 - Carve.PORT_IN, y])
		}
		val icon = Grid(20, 20)
		Carve.ports(icon, 0, 0, 20, 20, border)
		assertTrue(icon.hits.all { it == 0 }, "an icon button gets none")
	}

	@Test
	fun thePressInsetIsOnePixelAlongTopAndLeftInsideTheBorder() {
		val g = Grid(30, 20)
		Carve.pressInset(g, 0, 0, 30, 20, border)
		assertTrue(g.hits.all { it <= 1 })
		assertEquals(border, g[1, 1]); assertEquals(border, g[28, 1]); assertEquals(border, g[1, 18])
		assertEquals(0, g[0, 0]); assertEquals(0, g[2, 2]); assertEquals(0, g[29, 1])
	}

	@Test
	fun vigilsEdgeIsTwoPixelsTheWholeHeight() {
		val g = Grid(30, 20)
		Carve.edge(g, 0, 0, 20, border)
		assertEquals(2 * 20, g.hits.count { it > 0 })
		assertEquals(border, g[1, 19]); assertEquals(0, g[2, 0])
	}

	@Test
	fun theSoulFireFlickersInItsRangeAndHoldsStillWhenMotionIsOff() {
		assertEquals(Carve.STILL, Carve.flicker(0L))
		var min = 1f
		var max = 0f
		for (t in 1L..20_000L step 30) {
			val f = Carve.flicker(t)
			assertTrue(f in 0.45f..1f)
			min = minOf(min, f); max = maxOf(max, f)
		}
		assertTrue(max - min > 0.2f, "it visibly moves")
	}
}
