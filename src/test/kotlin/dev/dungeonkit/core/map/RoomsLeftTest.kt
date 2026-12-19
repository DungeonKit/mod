package dev.dungeonkit.core.map

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.OptionalInt

/** Synthetic map: an entrance and one opened room on F7's grid (corner 5/5, 16 px rooms). */
class RoomsLeftTest {
	private val map = ByteArray(128 * 128).also { c ->
		for (y in 105 until 121) for (x in 65 until 81) c[y * 128 + x] = 30 // entrance, square 3/5
		for (y in 85 until 101) for (x in 65 until 81) c[y * 128 + x] = 63 // opened room above it, square 3/4
	}

	@Test
	fun whileClearingTheMapsCount() {
		val r = RoomsLeft()
		r.read(map, SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false))
		assertEquals(OptionalInt.of(1), r.current())
	}

	@Test
	fun notKnownWithoutAMapOutsideTheClearOrOnAnotherMap() {
		val r = RoomsLeft()
		r.read(map, SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false))
		r.read(null, SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 61, false, false))
		assertTrue(r.current().isEmpty, "no map")
		r.read(map, SplitStates.at(SplitStates.F7, RunPhase.BOSS, 300, true, true))
		assertTrue(r.current().isEmpty, "boss")
		r.read(map, DungeonState.OUTSIDE)
		assertTrue(r.current().isEmpty, "outside")
		r.read(map, null)
		assertTrue(r.current().isEmpty, "no state yet")
		r.read(ByteArray(128 * 128), SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 62, false, false))
		assertTrue(r.current().isEmpty, "not a dungeon map")
	}

	@Test
	fun twiceASecond() {
		val r = RoomsLeft()
		assertEquals(listOf(0L, 10L, 20L), (0L until 25L).filter(r::due))
	}
}
