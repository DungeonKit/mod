package dev.dungeonkit.core.boss

import dev.dungeonkit.core.boss.GoldorGates.Reading
import dev.dungeonkit.core.boss.SectionTracker.Gate
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.parse.ChatEvent.TaskKind
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** "Gate seen by its blocks": the gate's block sets what its chat line sets, once between them. */
class GateBlocksTest {
	private val goldor = SplitStates.boss(SplitStates.F7, 300, BossPhase.GOLDOR)
	private val storm = SplitStates.boss(SplitStates.F7, 250, BossPhase.STORM)
	private val t = SectionTracker()
	private var clock = 100_000L

	private fun witnessed() {
		t.onState(storm)
		t.onState(goldor)
	}

	private fun say(e: ChatEvent, afterMs: Long = 5_000) {
		clock += afterMs
		t.onChat(e, clock)
	}

	private fun tasks(from: Int, to: Int, total: Int) {
		for (i in from..to) say(ChatEvent.SectionTask("Steve", TaskKind.TERMINAL, i, total))
	}

	private fun block(r: Reading, afterMs: Long = 50) {
		clock += afterMs
		t.onGateBlock(t.gateToRead(), r, clock)
	}

	private fun isAt(section: Int, done: Int, total: Int, gate: Gate) =
		assertEquals("S$section $done/$total $gate", "S${t.section()} ${t.done()}/${t.total()} ${t.gate()}")

	@Test
	fun theThreeGatesAndTheirBlocks() {
		assertEquals(GoldorGates.Spot(103, 134, 123), GoldorGates.spot(1))
		assertEquals(GoldorGates.Spot(17, 134, 135), GoldorGates.spot(2))
		assertEquals(GoldorGates.Spot(5, 134, 49), GoldorGates.spot(3))
		assertNull(GoldorGates.spot(4), "the fourth section has no gate")
		assertNull(GoldorGates.spot(0), "an unknown section has none to read")
	}

	@Test
	fun onlyALoadedChunkMaySayGone() {
		assertEquals(Reading.STANDING, GoldorGates.read("cracked_stone_bricks", true))
		assertEquals(Reading.STANDING, GoldorGates.read("infested_stone_bricks", true))
		assertEquals(Reading.GONE, GoldorGates.read("air", true))
		assertEquals(Reading.UNKNOWN, GoldorGates.read("air", false))
		assertEquals(Reading.UNKNOWN, GoldorGates.read("cracked_stone_bricks", false))
	}

	@Test
	fun theBlockEndsAnOpeningThatNoLineEnds() {
		witnessed()
		tasks(1, 7, 7)
		say(ChatEvent.GateOpening())
		isAt(1, 7, 7, Gate.OPENING)
		block(Reading.STANDING)
		isAt(1, 7, 7, Gate.OPENING)
		block(Reading.GONE, 5_000)
		isAt(2, 0, 8, Gate.NONE)
	}

	@Test
	fun theLineAfterTheBlockIsTheSameGate() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.GONE)
		isAt(2, 0, 8, Gate.NONE)
		say(ChatEvent.GateDestroyed(), 300)
		tasks(1, 8, 8)
		isAt(2, 8, 8, Gate.CLOSED)
	}

	@Test
	fun theLineAsChatAndSubtitleAfterTheBlockIsStillOneGate() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.GONE)
		say(ChatEvent.GateDestroyed(), 300)
		say(ChatEvent.GateDestroyed(), 50)
		tasks(1, 8, 8)
		isAt(2, 8, 8, Gate.CLOSED)
	}

	@Test
	fun theBlockAfterTheLineChangesNothing() {
		witnessed()
		tasks(1, 7, 7)
		say(ChatEvent.GateDestroyed())
		isAt(2, 0, 8, Gate.NONE)
		assertEquals(2, t.gateToRead(), "the next gate is the one to read")
		block(Reading.STANDING)
		isAt(2, 0, 8, Gate.NONE)
		tasks(1, 8, 8)
		isAt(2, 8, 8, Gate.CLOSED)
	}

	@Test
	fun aGateThatFellEarlyWaitsForTheLastTask() {
		witnessed()
		tasks(1, 3, 7)
		block(Reading.GONE)
		isAt(1, 3, 7, Gate.NONE)
		assertEquals(0, t.gateToRead(), "nothing left to read in this section")
		say(ChatEvent.GateDestroyed(), 200)
		tasks(4, 7, 7)
		isAt(2, 0, 8, Gate.NONE)
	}

	@Test
	fun aLineLongAfterTheBlockIsTheNextGate() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.GONE)
		tasks(1, 8, 8)
		say(ChatEvent.GateDestroyed(), SectionTracker.GATE_LINE_MS)
		isAt(3, 0, 7, Gate.NONE)
	}

	@Test
	fun anUnloadedChunkSaysNothing() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.UNKNOWN)
		isAt(1, 7, 7, Gate.CLOSED)
	}

	@Test
	fun noGateToReadInTheFourthOrAnUnknownSection() {
		witnessed()
		for (total in listOf(7, 8, 7)) {
			tasks(1, total, total)
			say(ChatEvent.GateDestroyed())
		}
		isAt(4, 0, 7, Gate.NONE)
		assertEquals(0, t.gateToRead())
		val joined = SectionTracker()
		joined.onState(goldor)
		assertEquals(0, joined.gateToRead(), "joined part-way: no telling which gate")
	}

	@Test
	fun aBlockOfAnotherSectionIsIgnored() {
		witnessed()
		tasks(1, 7, 7)
		t.onGateBlock(2, Reading.GONE, clock + 50)
		isAt(1, 7, 7, Gate.CLOSED)
	}

	@Test
	fun outsideThePhaseNothingIsRead() {
		t.onState(storm)
		assertEquals(0, t.gateToRead())
	}
}
