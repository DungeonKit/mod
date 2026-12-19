package dev.dungeonkit.core.blood

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BloodWaitTest {
	private val f7 = Floor(false, 7)

	private fun clearing(floor: Floor, secs: Int, open: Boolean, cleared: Boolean = false): DungeonState =
		SplitStates.at(floor, RunPhase.CLEARING, secs, open, cleared)

	/** A run on [floor] whose door opens at tick 100. */
	private fun opened(floor: Floor): BloodWait = BloodWait().apply {
		onState(clearing(floor, 30, false), 0)
		onState(clearing(floor, 35, true), 100)
	}

	@Test
	fun everyFloorWaitsAsTheTableSays() {
		val rows = javaClass.getResourceAsStream("/samples/blood_wait_ticks.txt")!!.bufferedReader().readLines()
			.filter { it.isNotBlank() && !it.startsWith("#") }
			.map { it.split('\t') }
		assertEquals(8, rows.size)
		for ((code, ticks) in rows) {
			val floor = Floor.parse(code).orElseThrow()
			assertEquals(ticks.toInt(), BloodWait.ticks(floor), code)
			val wait = opened(floor)
			assertEquals(ticks.toInt(), wait.left(100), code)
			assertEquals(ticks.toInt() - 40, wait.left(140), code)
			if (floor.number() > 0) assertEquals(ticks.toInt(), BloodWait.ticks(Floor(true, floor.number())), "M${floor.number()}")
		}
	}

	@Test
	fun secondsRoundUp() {
		assertEquals(24, BloodWait.seconds(480))
		assertEquals(1, BloodWait.seconds(1))
		assertEquals(0, BloodWait.seconds(0))
		assertEquals(2, BloodWait.seconds(21))
	}

	@Test
	fun readyComesOnceThenStaysUntilCleared() {
		val wait = opened(f7)
		assertFalse(wait.ready(519))
		assertEquals(1, wait.left(519))
		assertTrue(wait.ready(520))
		assertFalse(wait.ready(521), "once")
		assertFalse(wait.ready(900), "once")
		assertEquals(0, wait.left(900))
		wait.onState(clearing(f7, 80, true), 900)
		assertEquals(0, wait.left(901), "another state of the same run keeps it")
		wait.onState(clearing(f7, 90, true, true), 1_000)
		assertEquals(-1, wait.left(1_001), "blood cleared")
	}

	@Test
	fun theBossOrLeavingStopsIt() {
		val boss = opened(f7)
		boss.onState(SplitStates.at(f7, RunPhase.BOSS, 200, true, true), 200)
		assertEquals(-1, boss.left(200))
		assertFalse(boss.ready(1_000))
		val left = opened(f7)
		left.onState(DungeonState.OUTSIDE, 200)
		assertEquals(-1, left.left(200))
		assertFalse(left.ready(1_000))
		val gone = opened(f7)
		gone.onState(null, 200)
		assertEquals(-1, gone.left(200))
	}

	@Test
	fun aNewRunResets() {
		val wait = opened(f7)
		assertTrue(wait.ready(600))
		wait.onState(SplitStates.at(f7, RunPhase.LOBBY, null, false, false), 700)
		assertEquals(-1, wait.left(700))
		wait.onState(clearing(f7, 1, false), 800)
		wait.onState(clearing(f7, 40, true), 1_000)
		assertEquals(420, wait.left(1_000))
		assertTrue(wait.ready(1_420), "the next run tells again")
		val other = opened(f7)
		other.onState(clearing(Floor(false, 5), 30, true), 200)
		assertEquals(-1, other.left(200), "another floor is another run, its door wasn't seen opening")
	}

	@Test
	fun aRunJoinedAfterTheDoorOpenedShowsNothing() {
		val wait = BloodWait()
		wait.onState(clearing(f7, 300, true), 0)
		wait.onState(clearing(f7, 301, true), 20)
		assertEquals(-1, wait.left(20))
		assertFalse(wait.ready(10_000))
		val back = BloodWait()
		back.onState(clearing(f7, 30, false), 0)
		back.onState(DungeonState.OUTSIDE, 10)
		back.onState(clearing(f7, 300, true), 20)
		assertEquals(-1, back.left(20), "rejoined: the opening came while away")
	}

	@Test
	fun noFloorNoWait() {
		val wait = BloodWait()
		wait.onState(SplitStates.at(null, RunPhase.CLEARING, 30, false, false), 0)
		wait.onState(SplitStates.at(null, RunPhase.CLEARING, 31, true, false), 10)
		assertEquals(-1, wait.left(10))
	}
}
