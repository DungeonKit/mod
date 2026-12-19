package dev.dungeonkit.core.dungeon

import dev.dungeonkit.core.model.Floor
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The boss room boxes (NoammAddons' numbers), without the clearing grid's rooms. */
class BossRoomsTest {
	private fun f(code: String) = Floor.parse(code).orElseThrow()

	@Test
	fun aSpotInEachFloorsBossRoomCounts() {
		// Inside each box and outside the grid (x or z above -9).
		val spots = mapOf("F1" to doubleArrayOf(-40.0, 75.0, 20.0), "F2" to doubleArrayOf(0.0, 72.0, 20.0),
			"F3" to doubleArrayOf(10.0, 80.0, 10.0), "F4" to doubleArrayOf(10.0, 70.0, 10.0),
			"F5" to doubleArrayOf(10.0, 80.0, 60.0), "F6" to doubleArrayOf(0.0, 70.0, 60.0),
			"F7" to doubleArrayOf(73.0, 221.0, 14.0))
		for ((code, p) in spots) {
			assertTrue(BossRooms.contains(f(code), p[0], p[1], p[2]), code)
			assertTrue(BossRooms.contains(f(code.replace('F', 'M')), p[0], p[1], p[2]), "Master Mode has the same room, $code")
		}
	}

	@Test
	fun theCornerRoomOfTheClearingNeverCounts() {
		// Floors 1 to 4 reach into the room at x and z -40..-10, where the clearing has an ordinary room.
		for (code in listOf("F1", "F2", "F3", "F4")) {
			assertFalse(BossRooms.contains(f(code), -25.0, 70.0, -25.0), code)
			assertFalse(BossRooms.contains(f(code), -9.0, 70.0, -9.0), "$code, grid's last block")
		}
		assertTrue(BossRooms.contains(f("F2"), -8.5, 70.0, -25.0), "a step past the grid on x")
		assertTrue(BossRooms.contains(f("F2"), -25.0, 70.0, -8.5), "a step past the grid on z")
	}

	@Test
	fun theClearingTheEntranceAndAnotherFloorsRoomDont() {
		assertFalse(BossRooms.contains(f("F7"), -105.0, 70.0, -105.0), "middle of the grid")
		assertFalse(BossRooms.contains(Floor.ENTRANCE, 0.0, 70.0, 20.0), "no boss room on the Entrance")
		assertFalse(BossRooms.contains(f("F1"), 73.0, 221.0, 14.0), "floor 7's room is not floor 1's")
		assertFalse(BossRooms.contains(f("F7"), 73.0, -1.0, 14.0), "below the room")
		assertFalse(BossRooms.contains(f("F7"), 73.0, 255.0, 14.0), "above it")
	}

	@Test
	fun theEdgesAreIn() {
		assertTrue(BossRooms.contains(f("F7"), -8.0, 0.0, -8.0))
		assertTrue(BossRooms.contains(f("F7"), 134.0, 254.0, 147.0))
		assertFalse(BossRooms.contains(f("F7"), 134.1, 100.0, 50.0))
	}
}
