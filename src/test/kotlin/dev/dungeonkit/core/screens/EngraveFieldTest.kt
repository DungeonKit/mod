package dev.dungeonkit.core.screens

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EngraveFieldTest {
	private val themes = listOf(ScreenFamily.SPACE, ScreenFamily.CRYPT, ScreenFamily.FLAT)

	private fun field(f: ScreenFamily, w: Int = 960, h: Int = 540, seed: Long = FieldMarks.SEED) =
		EngraveField.scatter(w, h, seed, FieldMarks.of(f)!!)

	@Test
	fun marksKeepTheirSpacing() {
		for (f in themes) {
			val v = FieldMarks.of(f)!!
			val field = field(f)
			var overlaps = 0
			var smallLarge = 0
			for (i in 0 until field.size) {
				for (j in i + 1 until field.size) {
					val a = field.marks[i]
					val b = field.marks[j]
					val both = field.large[i] == field.large[j]
					val gap = if (field.large[i] && field.large[j]) EngraveField.LARGE_GAP else v.minGap
					val ok = EngraveField.apart(field.xs[i], field.ys[i], a.w, a.h, field.xs[j], field.ys[j], b.w, b.h, gap)
					if (both) assertTrue(ok, "$f: marks $i and $j too close")
					else {
						smallLarge++
						if (!EngraveField.apart(field.xs[i], field.ys[i], a.w, a.h, field.xs[j], field.ys[j], b.w, b.h, 0)) overlaps++
					}
				}
			}
			// a few small marks run into a large one, never many
			val smalls = field.large.count { !it }
			assertTrue(overlaps <= smalls / 6, "$f: $overlaps overlaps of $smalls")
			assertTrue(smallLarge > 0)
		}
	}

	@Test
	fun sameSeedAndSizeGiveTheSameField() {
		for (f in themes) {
			val a = field(f)
			val b = field(f)
			assertArrayEquals(a.xs, b.xs)
			assertArrayEquals(a.ys, b.ys)
			assertTrue(a.marks.indices.all { a.marks[it] === b.marks[it] })
			assertFalse(field(f, seed = 7L).xs.contentEquals(a.xs), "$f: another seed, another field")
		}
	}

	@Test
	fun aSmallResizeKeepsEveryMark() {
		val a = field(ScreenFamily.CRYPT, 900, 500)
		val b = field(ScreenFamily.CRYPT, 960, 512)
		assertEquals(a.w, b.w)
		assertArrayEquals(a.xs, b.xs)
		assertEquals(1024, a.w)
		assertEquals(512, a.h)
	}

	@Test
	fun manySmallMarksAndAFewLargeOnes() {
		for (f in themes) {
			val field = field(f, 1920, 1080)
			val large = field.large.count { it }
			val small = field.size - large
			assertTrue(large >= 4, "$f: $large large")
			assertTrue(small >= 12 * large, "$f: $small small, $large large")
			assertTrue(small >= 600, "$f: $small small on a 1920 px canvas")
			// every mark of the vocabulary turns up
			val used = field.marks.toSet()
			val v = FieldMarks.of(f)!!
			assertTrue(v.small.all { it in used }, "$f: every small mark used")
		}
	}

	@Test
	fun someMarksAreCutByTheEdges() {
		for (f in themes) {
			val field = field(f, 1024, 512)
			assertTrue((0 until field.size).any { field.xs[it] < 0 }, "$f: one hangs over the left edge")
			assertTrue((0 until field.size).any { field.ys[it] < 0 }, "$f: one over the top")
			assertTrue((0 until field.size).any { field.xs[it] + field.marks[it].w > field.w }, "$f: one over the right")
		}
	}

	@Test
	fun theWholeCanvasIsWorkedWithoutAGrid() {
		for (f in themes) {
			val field = field(f, 1920, 1080)
			// no stretch of 160 px stands empty
			val block = 160
			for (by in 0 until field.h / block) {
				for (bx in 0 until field.w / block) {
					val any = (0 until field.size).any {
						field.xs[it] + field.marks[it].w > bx * block && field.xs[it] < (bx + 1) * block &&
							field.ys[it] + field.marks[it].h > by * block && field.ys[it] < (by + 1) * block
					}
					assertTrue(any, "$f: block ($bx, $by) empty")
				}
			}
			// no repeat: a tiled field would bring one offset between marks of the same kind back for a large share of them;
			// a scatter only by chance, a handful of times
			val offsets = HashMap<Long, Int>()
			for (i in 0 until field.size) {
				for (j in 0 until field.size) {
					if (i == j || field.marks[i] !== field.marks[j]) continue
					val key = (field.xs[j] - field.xs[i]).toLong() shl 32 or ((field.ys[j] - field.ys[i]).toLong() and 0xFFFFFFFFL)
					offsets.merge(key, 1, Int::plus)
				}
			}
			val worst = offsets.values.max()
			assertTrue(worst <= 8, "$f: an offset repeats $worst times")
			// rows and columns don't line up as in a lattice: the tops of the small marks spread over many values
			val tops = (0 until field.size).filter { !field.large[it] }.map { field.ys[it] }.toSet()
			assertTrue(tops.size > field.h / 3, "$f: ${tops.size} distinct rows")
		}
	}

	@Test
	fun competitiveStaysPlain() {
		assertNull(FieldMarks.of(ScreenFamily.PANORAMA))
	}

	@Test
	fun boxesApart() {
		assertTrue(EngraveField.apart(0, 0, 10, 10, 14, 0, 5, 5, 4))
		assertFalse(EngraveField.apart(0, 0, 10, 10, 13, 0, 5, 5, 4))
		assertTrue(EngraveField.apart(0, 0, 10, 10, 0, 20, 5, 5, 10))
		assertFalse(EngraveField.apart(0, 0, 10, 10, 2, 2, 3, 3, 0))
	}
}
