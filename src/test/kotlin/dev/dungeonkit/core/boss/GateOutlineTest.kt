package dev.dungeonkit.core.boss

import dev.dungeonkit.core.boss.GoldorGates.Box
import dev.dungeonkit.core.boss.GoldorGates.Reading
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.parse.ChatEvent.TaskKind
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "Outline the gate": which gate to outline, and its box. */
class GateOutlineTest {
	private val t = SectionTracker()
	private var clock = 100_000L

	private fun witnessed() {
		t.onState(SplitStates.boss(SplitStates.F7, 250, BossPhase.STORM))
		t.onState(SplitStates.boss(SplitStates.F7, 300, BossPhase.GOLDOR))
	}

	private fun say(e: ChatEvent) {
		clock += 5_000
		t.onChat(e, clock)
	}

	private fun tasks(from: Int, to: Int, total: Int) {
		for (i in from..to) say(ChatEvent.SectionTask("Steve", TaskKind.TERMINAL, i, total))
	}

	private fun block(r: Reading) {
		clock += 50
		t.onGateBlock(t.gateToRead(), r, clock)
	}

	@Test
	fun theThreeBoxesWithTheirCornersInOrder() {
		assertEquals(Box(95, 114, 122, 106, 134, 124), GoldorGates.box(1))
		assertEquals(Box(18, 114, 127, 19, 134, 138), GoldorGates.box(2))
		assertEquals(Box(1, 114, 49, 14, 134, 51), GoldorGates.box(3), "NoammAddons gives this one's corners swapped")
		assertNull(GoldorGates.box(4), "the fourth section has no gate")
		assertNull(GoldorGates.box(0))
		for (s in 1..3) {
			val b = GoldorGates.box(s)!! // 1 to 3 have one, asserted above
			assertTrue(b.minX <= b.maxX && b.minY <= b.maxY && b.minZ <= b.maxZ, "box $s")
		}
	}

	@Test
	fun onlyAfterTheLastTaskWhileTheBlockStands() {
		witnessed()
		block(Reading.STANDING)
		assertEquals(0, t.gateToOutline(), "tasks are open")
		tasks(1, 6, 7)
		assertEquals(0, t.gateToOutline())
		tasks(7, 7, 7)
		assertEquals(1, t.gateToOutline(), "all done, the block said it stands")
	}

	@Test
	fun notBeforeTheBlockSaysItStands() {
		witnessed()
		tasks(1, 7, 7)
		assertEquals(0, t.gateToOutline(), "no reading yet")
		block(Reading.UNKNOWN)
		assertEquals(0, t.gateToOutline(), "chunk not loaded")
		val v = t.version()
		block(Reading.STANDING)
		assertEquals(1, t.gateToOutline())
		assertNotEquals(v, t.version(), "a change is a new version")
		val again = t.version()
		block(Reading.STANDING)
		assertEquals(again, t.version(), "the same reading changes nothing")
		block(Reading.UNKNOWN)
		assertEquals(0, t.gateToOutline(), "out of reach: nothing to say, nothing drawn")
	}

	@Test
	fun goesWhenItsBlockFalls() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.STANDING)
		block(Reading.GONE)
		assertEquals(0, t.gateToOutline())
		assertEquals(2, t.section())
		tasks(1, 8, 8)
		assertEquals(0, t.gateToOutline(), "the next gate waits for its own reading")
		block(Reading.STANDING)
		assertEquals(2, t.gateToOutline())
	}

	@Test
	fun goesWhenItsLineComes() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.STANDING)
		say(ChatEvent.GateOpening())
		assertEquals(1, t.gateToOutline(), "opening: it still stands")
		say(ChatEvent.GateDestroyed())
		assertEquals(0, t.gateToOutline())
	}

	@Test
	fun theFourthSectionAndTheCoreHaveNone() {
		witnessed()
		tasks(1, 7, 7)
		block(Reading.GONE)
		tasks(1, 8, 8)
		block(Reading.GONE)
		tasks(1, 7, 7)
		block(Reading.STANDING)
		assertEquals(3, t.gateToOutline())
		block(Reading.GONE)
		assertEquals(4, t.section())
		tasks(1, 7, 7)
		assertEquals(0, t.gateToOutline(), "no gate in section 4")
		say(ChatEvent.CoreOpening())
		assertEquals(0, t.gateToOutline())
	}

	@Test
	fun joinedPartWayOutlinesNothing() {
		val joined = SectionTracker()
		joined.onState(SplitStates.boss(SplitStates.F7, 300, BossPhase.GOLDOR))
		joined.onChat(ChatEvent.SectionTask("Steve", TaskKind.TERMINAL, 7, 7), clock)
		joined.onGateBlock(1, Reading.STANDING, clock)
		assertEquals(0, joined.gateToOutline(), "which gate is unknown")
	}
}
