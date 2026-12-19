package dev.dungeonkit.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * Orbit's sky (`tools/strips.py`): no grid the eye can find, most stars single pixels, a few 2x2, a very few sparkles,
 * clusters and empty patches, nothing touching; two faint constellations in the near layer whose lines stop short of every star;
 * and the pieces of a layer cover a backdrop exactly once wherever it has drifted.
 */
class StarfieldTest {
	private data class Star(val pixels: List<Pair<Int, Int>>, val alphas: List<Int>) {
		val w get() = pixels.maxOf { it.first } - pixels.minOf { it.first } + 1
		val h get() = pixels.maxOf { it.second } - pixels.minOf { it.second } + 1
	}

	private fun image(layer: Starfield.Layer): BufferedImage {
		val stream = javaClass.getResourceAsStream("/assets/dungeonkit/${layer.texture}")
		assertNotNull(stream, layer.texture)
		return stream!!.use { ImageIO.read(it) } // not null: asserted just above
	}

	private fun line(img: BufferedImage, x: Int, y: Int) = img.getRGB(x, y) ushr 24 == Starfield.LINE_ALPHA

	/** Whether (x, y) is part of a star: lit, and not a constellation line's pixel. */
	private fun star(img: BufferedImage, x: Int, y: Int) = img.getRGB(x, y) ushr 24 != 0 && !line(img, x, y)

	/** The stars of a layer: its lit pixels grouped by touching (8 ways), across the wrap too; lines left out. */
	private fun stars(img: BufferedImage): List<Star> = groups(img) { x, y -> star(img, x, y) }

	/** The constellations' lines: line pixels grouped by touching. */
	private fun lines(img: BufferedImage): List<Star> = groups(img) { x, y -> line(img, x, y) }

	private fun groups(img: BufferedImage, lit: (Int, Int) -> Boolean): List<Star> {
		val w = img.width
		val h = img.height
		val seen = Array(h) { BooleanArray(w) }
		val out = ArrayList<Star>()
		for (y in 0 until h) for (x in 0 until w) {
			if (seen[y][x] || !lit(x, y)) continue
			val pixels = ArrayList<Pair<Int, Int>>()
			val alphas = ArrayList<Int>()
			val todo = ArrayDeque(listOf(x to y))
			seen[y][x] = true
			while (todo.isNotEmpty()) {
				val (px, py) = todo.removeFirst()
				// unwrap so a star cut by the seam keeps its shape
				pixels += px to py
				alphas += img.getRGB(Math.floorMod(px, w), Math.floorMod(py, h)) ushr 24
				for (dy in -1..1) for (dx in -1..1) {
					val nx = px + dx
					val ny = py + dy
					val wx = Math.floorMod(nx, w)
					val wy = Math.floorMod(ny, h)
					if (!seen[wy][wx] && lit(wx, wy)) {
						seen[wy][wx] = true
						todo += nx to ny
					}
				}
			}
			out += Star(pixels, alphas)
		}
		return out
	}

	@Test
	fun theLayersAreTheirSizeInOneColourAndTheirSizesSharesNoFactor() {
		for (layer in Starfield.LAYERS) {
			val img = image(layer)
			assertEquals(layer.w, img.width, layer.texture)
			assertEquals(layer.h, img.height, layer.texture)
			for (y in 0 until img.height) for (x in 0 until img.width) {
				val argb = img.getRGB(x, y)
				if (argb ushr 24 != 0) assertEquals(Starfield.COLOUR and 0xFFFFFF, argb and 0xFFFFFF, "${layer.texture} ($x, $y)")
			}
		}
		fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
		assertEquals(1, gcd(Starfield.FAR.w, Starfield.NEAR.w))
		assertEquals(1, gcd(Starfield.FAR.h, Starfield.NEAR.h))
		// a 1080p screen at GUI scale 2 never shows a near layer twice from top to bottom
		assertTrue(Starfield.NEAR.h >= 540)
	}

	@Test
	fun mostStarsAreSinglePixelsAFewTwoByTwoAndAVeryFewSparkles() {
		val all = Starfield.LAYERS.flatMap { stars(image(it)) }
		val dots = all.count { it.pixels.size == 1 }
		val big = all.count { it.pixels.size == 4 && it.w == 2 && it.h == 2 }
		val sparkles = all.filter { it.pixels.size == 9 && it.w == 5 && it.h == 5 }
		assertEquals(all.size, dots + big + sparkles.size, "only those three shapes")
		assertTrue(dots >= all.size * 85 / 100, "most single pixels: $dots of ${all.size}")
		assertTrue(big in 3..all.size / 10, "a few 2x2: $big")
		assertTrue(sparkles.size in 2..6, "a very few sparkles: ${sparkles.size}")
		for (s in sparkles) {
			val core = s.alphas.max()
			assertEquals(1, s.alphas.count { it == core }, "one bright middle")
			assertTrue(s.alphas.filter { it != core }.all { it < core / 2 }, "a dimmer plus")
		}
		// brightness varies too: at least five strengths over the single pixels
		assertTrue(all.filter { it.pixels.size == 1 }.map { it.alphas[0] }.toSet().size >= 5)
	}

	@Test
	fun theSkyHasClustersAndEmptyPatchesNotAnEvenSpread() {
		val img = image(Starfield.FAR)
		val cell = 48
		val counts = ArrayList<Int>()
		for (y in 0..img.height - cell step cell) for (x in 0..img.width - cell step cell) {
			var n = 0
			for (yy in y until y + cell) for (xx in x until x + cell) if (img.getRGB(xx, yy) ushr 24 != 0) n++
			counts += n
		}
		assertTrue(counts.any { it == 0 }, "an empty patch: $counts")
		assertTrue(counts.max() >= 3 * counts.average(), "a cluster: $counts")
	}

	@Test
	fun noTwoStarsTouch() {
		// grouped by touching, a star is one of the three shapes: two touching stars would make a group of another shape
		for (layer in Starfield.LAYERS) for (s in stars(image(layer))) assertTrue(s.pixels.size in setOf(1, 4, 9), "${layer.texture} $s")
	}

	@Test
	fun theNearLayerHasTwoFaintConstellationsWhoseLinesNeverTouchAStar() {
		assertTrue(lines(image(Starfield.FAR)).isEmpty(), "no lines in the far layer")
		val img = image(Starfield.NEAR)
		val segments = lines(img)
		// two figures of four stars: six lines in all, each a run of whole pixels long enough to read as one
		assertEquals(6, segments.size, "six lines")
		assertTrue(segments.all { it.pixels.size >= 12 }, "${segments.map { it.pixels.size }}")
		val starPixels = stars(img).flatMap { it.pixels }.map { (x, y) -> Math.floorMod(x, img.width) to Math.floorMod(y, img.height) }.toSet()
		for (seg in segments) for ((x, y) in seg.pixels) {
			for (dy in -2..2) for (dx in -2..2) assertTrue((x + dx to y + dy) !in starPixels, "line pixel ($x, $y) 2 px off every star")
			// a line is 1 px: no 2x2 block of line pixels
			assertTrue(!(line(img, x + 1, y) && line(img, x, y + 1) && line(img, x + 1, y + 1)), "1 px line at ($x, $y)")
		}
		// faint: fainter than every star in the layer
		assertTrue(stars(img).all { s -> s.alphas.max() > Starfield.LINE_ALPHA })
	}

	@Test
	fun piecesCoverABackdropOnceWhereverTheSkyHasDrifted() {
		for (layer in Starfield.LAYERS) for ((w, h) in listOf(480 to 270, 960 to 540, 1 to 1, layer.w + 1 to layer.h + 1)) {
			for (shift in listOf(0L, 1L, layer.w - 1L, layer.w.toLong(), 12_345L)) {
				val covered = Array(h) { IntArray(w) }
				Starfield.tiles(layer, w, h, shift) { x, y, u, v, tw, th ->
					assertTrue(u >= 0 && v >= 0 && u + tw <= layer.w && v + th <= layer.h, "inside the picture")
					for (yy in y until y + th) for (xx in x until x + tw) {
						covered[yy][xx]++
						// the sky moved right by shift: picture pixel (xx - shift) lands on xx
						assertEquals(Math.floorMod(xx - shift, layer.w.toLong()).toInt(), u + (xx - x), "moved by $shift")
					}
				}
				assertTrue(covered.all { row -> row.all { it == 1 } }, "${w}x$h shifted $shift covered once")
			}
		}
		Starfield.tiles(Starfield.FAR, 0, 0, 0L) { _, _, _, _, _, _ -> throw AssertionError("nothing to cover") }
	}

	@Test
	fun theFarLayerDriftsSlowerThanTheNear() {
		assertTrue(Starfield.FAR.driftMs > Starfield.NEAR.driftMs)
		assertEquals(0L, Starfield.shift(Starfield.NEAR, 0L))
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	fun onlyOrbitHasStars(look: Look) {
		assertEquals(look == Look.ORBIT, look.stars(), look.name())
	}
}
