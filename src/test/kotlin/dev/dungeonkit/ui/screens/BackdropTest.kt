package dev.dungeonkit.ui.screens

import dev.dungeonkit.ui.draw.DrawGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The title backdrops' moving and computed parts: embers and the planet. */
class BackdropTest {
	/** Every pixel drawn, last colour wins, and whether any fill reached outside the screen. */
	private class Pixels(val w: Int, val h: Int) : DrawGeometry.FillSink {
		val at = HashMap<Long, Int>()
		var outside = false
		var fills = 0

		override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, argb: Int) {
			fills++
			if (x0 < 0 || y0 < 0 || x1 > w || y1 > h || x1 <= x0 || y1 <= y0) outside = true
			for (y in y0 until y1) for (x in x0 until x1) at[y.toLong() * 100_000 + x] = argb
		}

		operator fun get(x: Int, y: Int): Int? = at[y.toLong() * 100_000 + x]
	}

	@Test
	fun embersStayOnScreenFadeAndHoldStillAtTimeZero() {
		for (t in longArrayOf(0, 1_234, 9_999, 61_000, 3_600_000)) {
			val p = Pixels(480, 270)
			Embers.draw(480, 270, t, 0xFF4CC2B8.toInt(), 0xFF1F7A73.toInt(), p)
			assertTrue(!p.outside, "inside the screen at $t")
			assertTrue(p.fills <= Embers.COUNT * 2)
		}
		val a = Pixels(480, 270)
		val b = Pixels(480, 270)
		Embers.draw(480, 270, 0, -1, -1, a)
		Embers.draw(480, 270, 0, -1, -1, b)
		assertEquals(a.at, b.at, "Reduce motion: the same picture every frame")
		for (i in 0 until Embers.COUNT) {
			assertEquals(0f, Embers.alpha(i, 0f), "born invisible")
			assertEquals(0f, Embers.alpha(i, 1f), "gone invisible")
			assertTrue(Embers.alpha(i, 0.4f) in 0.2f..0.7f, "never a bright dot")
		}
	}

	@Test
	fun theEmbersRiseOverTime() {
		val start = Embers.life(0, 0)
		val later = Embers.life(0, 1_000)
		assertTrue(later > start, "$later > $start")
	}

	private val palette = Planet.Palette.of(0xFF101010.toInt(), 0xFF909090.toInt(), 0xFF0000FF.toInt(), 0xFF00FF00.toInt(),
		0xFF000000.toInt())

	private fun planet(w: Int, h: Int): Pixels = Pixels(w, h).also { Planet.draw(w, h, palette, it) }

	@Test
	fun thePlanetIsASphereInTheBottomRightMostlyNightWithADayCrescentTowardsTheButtons() {
		for ((w, h) in listOf(480 to 270, 960 to 540, 320 to 240, 1920 to 1080)) {
			val p = planet(w, h)
			assertTrue(!p.outside, "inside $w x $h")
			val r = Planet.radius(w, h)
			val cx = Planet.centreX(w, h)
			val cy = Planet.centreY(w, h)
			assertTrue(r in Planet.MIN_RADIUS..Planet.MAX_RADIUS)
			// enough of it shows for the curve to read: more than half its radius up and across
			assertTrue(cy - r < h - r / 2 && cx - r < w - r / 2, "$w x $h shows the curve")
			assertEquals(null, p[cx - r / 2, cy - r - 2], "sky over it")
			assertTrue(palette.tones[0] == p[w - 1, h - 1] || palette.banded[0] == p[w - 1, h - 1], "night in the corner")
			// along the light (up and left), from outside in: the atmosphere in the accent, then day
			val row = (0 until w).mapNotNull { x -> p[x, cy - r * 6 / 10]?.let { x to it } }
			assertEquals(palette.rimLit, row.first().second, "$w x $h: the lit edge in the accent")
			assertTrue(row.drop(1).take(3).all { it.second == palette.tones[3] || it.second == palette.banded[3] }, "day inside it")
			// the side that shows is the sunward one: its edge is never the night's
			assertTrue(!p.at.values.contains(palette.rimNight), "no night edge on screen")
			assertTrue(p.fills < h * 24, "runs, not a fill per pixel: ${p.fills}")
		}
	}

	@Test
	fun itsShadingIsCleanBandsNotACheckerboard() {
		val w = 960
		val h = 540
		val p = planet(w, h)
		for (y in 0 until h - 1) for (x in 0 until w - 1) {
			val a = p[x, y] ?: continue
			val b = p[x + 1, y] ?: continue
			val c = p[x, y + 1] ?: continue
			val d = p[x + 1, y + 1] ?: continue
			assertTrue(!(a == d && b == c && a != b), "checker at ($x, $y)")
		}
		// four tones and the bands, nothing else inside
		val inside = setOf(*palette.tones.toTypedArray(), *palette.banded.toTypedArray(), palette.rimLit, palette.rimDusk, palette.rimNight)
		assertTrue(inside.containsAll(p.at.values.toSet()))
		assertTrue(p.at.values.toSet().containsAll(palette.tones.toList()), "all four tones show")
	}

	@Test
	fun aSmallMoonStandsAboveItAndTheSamePictureComesBackEveryFrame() {
		val w = 480
		val h = 270
		val r = Planet.radius(w, h)
		val p = planet(w, h)
		val above = p.at.keys.map { (it / 100_000).toInt() }.filter { it < Planet.centreY(w, h) - r - 1 }
		assertTrue(above.isNotEmpty(), "a moon over the planet")
		assertTrue(above.max() - above.min() <= 2 * maxOf(5, r * 7 / 100) + 1, "and small")
		assertEquals(p.at, planet(w, h).at, "the same every frame")
		planet(960, 540)
		assertEquals(p.at, planet(w, h).at, "and after a resize back")
	}
}
