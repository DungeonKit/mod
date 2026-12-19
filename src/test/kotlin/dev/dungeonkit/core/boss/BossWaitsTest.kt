package dev.dungeonkit.core.boss

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.parse.ChatParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "First boss countdowns": the boss lines that start a wait, and the count down in client ticks. */
class BossWaitsTest {
	private val lines = Samples.lines("chat_boss_waits.txt")
	private val waits = BossWaits()

	private fun event(i: Int): ChatEvent = ChatParser.parse(lines[i]).orElseThrow()

	private fun ticks(n: Int): BossWait? {
		var ended: BossWait? = null
		repeat(n) { ended = waits.tick() ?: ended }
		return ended
	}

	@Test
	fun everyLineStartsItsWait() {
		assertEquals(listOf(BossWait.LIVID, BossWait.MAXOR, BossWait.GOLDOR), lines.indices.map { BossWait.of(event(it)) })
		assertEquals(listOf(340, 83, 62), BossWait.entries.map { it.ticks })
	}

	@Test
	fun otherLinesAndSpeakersStartNothing() {
		assertNull(BossWait.of(ChatEvent.BossDialogue("Livid", "I respect you for making it to here, but I'll be your undoing.")))
		assertNull(BossWait.of(ChatEvent.BossDialogue("Storm", "WELL! WELL! WELL! LOOK WHO'S HERE!")), "Maxor's line, said by another")
		assertNull(BossWait.of(ChatEvent.BossDialogue("Storm", "ENERGY HEED MY CALL!")), "the PY wait is left out")
		assertNull(BossWait.of(ChatEvent.BossDialogue("Maxor")))
		assertNull(BossWait.of(ChatEvent.RunStarted()))
		assertNull(BossWait.of(null))
		assertNull(waits.onChat(ChatEvent.RunStarted()))
		assertFalse(waits.any())
	}

	@Test
	fun livid17SecondsThenGoneOnce() {
		assertEquals(BossWait.LIVID, waits.onChat(event(0)))
		assertEquals(340, waits.ticksLeft(BossWait.LIVID))
		assertEquals(170, BossWaits.tenths(waits.ticksLeft(BossWait.LIVID)), "17.0 s")
		assertNull(ticks(339))
		assertEquals(1, waits.ticksLeft(BossWait.LIVID))
		assertEquals(1, BossWaits.tenths(1), "the last tick still reads 0.1")
		assertEquals(BossWait.LIVID, waits.tick())
		assertEquals(0, waits.ticksLeft(BossWait.LIVID))
		assertFalse(waits.any())
		assertNull(ticks(100), "says nothing more")
	}

	@Test
	fun maxorAndGoldorOnFloorSeven() {
		waits.onChat(event(1))
		assertEquals(BossWait.MAXOR, ticks(83))
		waits.onChat(event(2))
		assertEquals(62, waits.ticksLeft(BossWait.GOLDOR))
		assertEquals(31, BossWaits.tenths(62), "3.1 s")
		assertNull(ticks(61))
		assertEquals(BossWait.GOLDOR, waits.tick())
	}

	@Test
	fun theLineAgainStartsFromTheTop() {
		waits.onChat(event(1))
		ticks(50)
		waits.onChat(event(1))
		assertEquals(83, waits.ticksLeft(BossWait.MAXOR))
	}

	@Test
	fun twoAtOnceCountApartAndClearEndsBoth() {
		waits.onChat(event(0))
		ticks(10)
		waits.onChat(event(1))
		ticks(10)
		assertEquals(320, waits.ticksLeft(BossWait.LIVID))
		assertEquals(73, waits.ticksLeft(BossWait.MAXOR))
		assertTrue(waits.any())
		waits.clear()
		assertFalse(waits.any())
		assertNull(ticks(400))
	}
}
