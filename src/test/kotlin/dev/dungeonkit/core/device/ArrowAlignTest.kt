package dev.dungeonkit.core.device

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

class ArrowAlignTest {
	private fun fixture(): List<IntArray> = javaClass.getResourceAsStream("/samples/arrow_align_boards.txt")!!.bufferedReader()
		.readLines().filter { it.isNotBlank() && !it.startsWith("#") }
		.map { line -> line.trim().split(Regex("\\s+")).map(String::toInt).toIntArray() }

	@Test
	fun theNineBoardsAreTheReferenceOnes() {
		val boards = fixture()
		assertEquals(9, boards.size)
		assertEquals(boards.size, ArrowAlign.boardCount)
		boards.forEachIndexed { n, b -> assertArrayEquals(b, ArrowAlign.board(n), "board $n") }
	}

	@Test
	fun everyBoardIsTellableByWhereItsArrowsAre() {
		val shapes = fixture().map { b -> b.map { it == ArrowAlign.EMPTY } }
		assertEquals(shapes.size, shapes.toSet().size)
	}

	@Test
	fun aSolvedBoardNeedsNoClicks() {
		for (b in fixture()) assertArrayEquals(IntArray(ArrowAlign.SIZE), ArrowAlign.solve(b))
	}

	@Test
	fun clicksGoOnlyForwardRoundTheEightSteps() {
		assertEquals(0, ArrowAlign.clicks(3, 3))
		assertEquals(2, ArrowAlign.clicks(1, 3))
		assertEquals(6, ArrowAlign.clicks(3, 1))
		assertEquals(1, ArrowAlign.clicks(7, 0))
		assertEquals(7, ArrowAlign.clicks(0, 7))
	}

	@Test
	fun eachWrongArrowGetsItsClicksAndEmptyFramesNone() {
		val b = fixture()[0]
		val now = b.copyOf()
		now[0] = 5 // wants 7: two clicks
		now[5] = 2 // wants 1: seven clicks
		now[23] = 0 // wants 7: seven clicks
		val clicks = ArrowAlign.solve(now) ?: fail("a known board")
		assertEquals(2, clicks[0])
		assertEquals(7, clicks[5])
		assertEquals(7, clicks[23])
		assertEquals(0, clicks[2], "no arrow there")
		assertEquals(3, clicks.count { it != 0 })
	}

	@Test
	fun theRotationsDoNotMatterForWhichBoardItIs() {
		for (b in fixture()) {
			val now = IntArray(b.size) { if (b[it] == ArrowAlign.EMPTY) ArrowAlign.EMPTY else (b[it] + it) % 8 }
			val clicks = ArrowAlign.solve(now) ?: fail("a known shape")
			for (i in b.indices) if (b[i] != ArrowAlign.EMPTY) assertEquals(ArrowAlign.clicks(now[i], b[i]), clicks[i])
		}
	}

	@Test
	fun anUnknownOrHalfLoadedWallIsNoBoard() {
		assertNull(ArrowAlign.solve(IntArray(ArrowAlign.SIZE) { ArrowAlign.EMPTY }), "empty wall")
		val missing = ArrowAlign.board(0).also { it[0] = ArrowAlign.EMPTY }
		assertNull(ArrowAlign.solve(missing), "a frame not loaded yet")
		val extra = ArrowAlign.board(0).also { it[2] = 0 }
		assertNull(ArrowAlign.solve(extra), "an arrow where no board has one")
		assertNull(ArrowAlign.solve(IntArray(24)), "wrong size")
	}

	@Test
	fun indexIsRowPlusFiveTimesColumnInsideTheWallOnly() {
		assertEquals(0, ArrowAlign.index(120, 75))
		assertEquals(4, ArrowAlign.index(124, 75))
		assertEquals(5, ArrowAlign.index(120, 76))
		assertEquals(24, ArrowAlign.index(124, 79))
		assertEquals(-1, ArrowAlign.index(119, 75))
		assertEquals(-1, ArrowAlign.index(120, 80))
	}
}
