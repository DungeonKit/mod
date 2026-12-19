package dev.dungeonkit.core.boss

import dev.dungeonkit.core.Samples
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DragonBoardTest {
	private val lines = Samples.lines("scoreboard_m7_dragons.txt")

	@Test
	fun linesNameTheDragonAndItsHealth() {
		val read = lines.map { DragonLine.parse(it) }
		assertEquals(DragonLine(Dragon.POWER, 1_200_000_000, "1.2B"), read[0])
		assertEquals(DragonLine(Dragon.FLAME, 640_000_000, "640M"), read[1])
		assertEquals(DragonLine(Dragon.APEX, 950_000, "950k"), read[2])
		assertEquals(DragonLine(Dragon.ICE, 0, "0"), read[3])
		assertEquals(DragonLine(Dragon.SOUL, 12_345_678, "12.3M"), read[4])
		assertNull(read[5], "a teammate")
		assertNull(read[6], "no dragon's name")
	}

	@Test
	fun numbersInsideWordsAreNotHealth() {
		assertNull(DragonLine.parse("Power Dragon (M7)"))
		assertEquals("5M", DragonLine.parse("M7 Power Dragon 5m")?.text)
		assertEquals("1.5B", DragonLine.parse("power dragon ❤1.5b")?.text)
	}

	@Test
	fun compactNeverShowsADecimalItHasNot() {
		assertEquals("950", DragonLine.compact(950))
		assertEquals("1.2k", DragonLine.compact(1_299))
		assertEquals("640M", DragonLine.compact(640_900_000))
		assertEquals("2B", DragonLine.compact(2_000_000_000))
	}

	@Test
	fun boardShowsHealthWhileAliveAndDoneOnceTheStatueIsGone() {
		val board = DragonBoard()
		assertTrue(board.onSidebar(lines))
		assertEquals("1.2B", board.health(Dragon.POWER))
		assertNull(board.health(Dragon.ICE), "at 0 it isn't alive")
		assertFalse(board.done(Dragon.ICE))
		assertEquals(0, board.doneCount())

		assertFalse(board.onSidebar(lines), "nothing changed")
		assertFalse(board.onChin(Dragon.ICE, false))
		assertTrue(board.onChin(Dragon.ICE, true))
		assertFalse(board.onChin(Dragon.ICE, false), "a statue doesn't come back")
		assertTrue(board.done(Dragon.ICE))
		assertEquals(1, board.doneCount())

		assertTrue(board.onSidebar(lines.drop(1)))
		assertNull(board.health(Dragon.POWER))
		assertTrue(board.onChin(Dragon.POWER, true))
		assertEquals(2, board.doneCount())
	}

	@Test
	fun aLivingDragonIsNotDoneWhateverItsChin() {
		val board = DragonBoard()
		board.onChin(Dragon.POWER, true)
		board.onSidebar(lines)
		assertFalse(board.done(Dragon.POWER))
		assertEquals("1.2B", board.health(Dragon.POWER))
		assertEquals(0, board.doneCount())
	}

	@Test
	fun clearForgetsEverything() {
		val board = DragonBoard()
		board.onSidebar(lines)
		board.onChin(Dragon.SOUL, true)
		val before = board.version
		board.clear()
		assertTrue(board.version > before)
		assertTrue(Dragon.entries.all { board.health(it) == null && !board.done(it) })
		val v = board.version
		board.clear()
		assertEquals(v, board.version, "clearing an empty board changes nothing")
	}

	@Test
	fun statueChinsAreWhereTheStatuesStand() {
		assertEquals(listOf("Red", "Orange", "Green", "Blue", "Purple"), Dragon.entries.map { it.colour })
		assertEquals(listOf(19, 19, 18, 19, 18), Dragon.entries.map { it.chinY })
	}
}
