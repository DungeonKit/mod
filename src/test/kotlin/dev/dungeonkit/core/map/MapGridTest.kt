package dev.dungeonkit.core.map

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Hand-painted dungeon maps (synthetic: the layout and colours are NoammAddons' `MapUtils.kt`, `HotbarMapScanner.kt` and
 * `RoomType.kt`, the maps themselves are made up).
 */
class MapGridTest {
	/** Paints rooms of [size] px with a 4 px gap, the first square's corner at [cornerX]/[cornerY]. */
	private class Painter(val size: Int, val cornerX: Int, val cornerY: Int) {
		val colours = ByteArray(128 * 128)
		private val step = size + 4

		private fun fill(x0: Int, y0: Int, w: Int, h: Int, colour: Int) {
			for (y in y0 until y0 + h) for (x in x0 until x0 + w) colours[y * 128 + x] = colour.toByte()
		}

		/** A room covering squares [gx]..[gx]+[w]-1 across and [gy]..[gy]+[h]-1 down, gaps inside it filled. */
		fun room(gx: Int, gy: Int, colour: Int, w: Int = 1, h: Int = 1) = apply {
			fill(cornerX + gx * step, cornerY + gy * step, (w - 1) * step + size, (h - 1) * step + size, colour)
		}

		/** A checkmark, cross or question mark: a few pixels in a square's middle. */
		fun mark(gx: Int, gy: Int, colour: Int) = apply {
			fill(cornerX + gx * step + size / 2 - 2, cornerY + gy * step + size / 2 - 2, 4, 4, colour)
		}

		/** A door from square ([gx], [gy]) to the one right of it. */
		fun doorRight(gx: Int, gy: Int, colour: Int = 63) = apply {
			fill(cornerX + gx * step + size, cornerY + gy * step + size / 2 - 3, 4, 6, colour)
		}

		/** A door from square ([gx], [gy]) to the one below it. */
		fun doorDown(gx: Int, gy: Int, colour: Int = 63) = apply {
			fill(cornerX + gx * step + size / 2 - 3, cornerY + gy * step + size, 6, 4, colour)
		}
	}

	private fun f7() = Painter(16, 5, 5)

	@Test
	fun anEmptyMapIsNoDungeonMap() {
		assertNull(MapGrid.read(ByteArray(128 * 128), 7))
		assertNull(MapGrid.read(ByteArray(10), 7), "too short")
	}

	@Test
	fun aMapWithoutTheEntranceIsNoDungeonMap() {
		// The boss room's map: one big room, no green edge.
		val p = f7().room(0, 0, 63, w = 5, h = 5)
		assertNull(MapGrid.read(p.colours, 7))
	}

	@Test
	fun theEntranceAloneIsNothingLeft() {
		val grid = MapGrid.read(f7().room(3, 5, 30).colours, 7)!!
		assertEquals(listOf(MapRoom(RoomKind.ENTRANCE, RoomState.OPENED, listOf(MapRoom.Square(3, 5)))), grid.rooms)
		assertEquals(0, grid.roomsLeft)
	}

	@Test
	fun eachStateFromTheMiddleOfTheRoom() {
		val p = f7().room(3, 5, 30)
			.room(3, 4, 63).doorDown(3, 4) // opened, nothing on it
			.room(4, 5, 66).mark(4, 5, 18).doorRight(3, 5) // failed puzzle
			.room(4, 4, 62).mark(4, 4, 30).doorRight(3, 4) // trap, all secrets
			.room(2, 4, 74).mark(2, 4, 34).doorRight(2, 4) // miniboss, cleared
			.room(3, 3, 85).mark(3, 3, 119).doorDown(3, 3, 85) // grey with a question mark
			.room(3, 2, 18).doorDown(3, 2, 18) // blood, opened
			.room(2, 2, 82).mark(2, 2, 34).doorRight(2, 2) // fairy, cleared
		val grid = MapGrid.read(p.colours, 7)!!
		val byKind = grid.rooms.associate { it.kind to it.state }
		assertEquals(RoomState.OPENED, byKind[RoomKind.ENTRANCE])
		assertEquals(RoomState.FAILED, byKind[RoomKind.PUZZLE])
		assertEquals(RoomState.GREEN, byKind[RoomKind.TRAP])
		assertEquals(RoomState.CLEARED, byKind[RoomKind.MINIBOSS])
		assertEquals(RoomState.OPENED, byKind[RoomKind.BLOOD])
		assertEquals(RoomState.CLEARED, byKind[RoomKind.FAIRY])
		assertEquals(8, grid.rooms.size)
		assertEquals(
			listOf(RoomState.OPENED, RoomState.UNOPENED),
			grid.rooms.filter { it.kind == RoomKind.NORMAL }.map { it.state }.sorted())
		// The normal opened room, the grey one and blood.
		assertEquals(3, grid.roomsLeft)
	}

	@Test
	fun squaresWithoutAGapAreOneRoomAndTheCheckmarkOnAnyOfThemCounts() {
		val p = f7().room(3, 5, 30)
			.room(1, 4, 63, w = 2).mark(1, 4, 34).doorRight(2, 4) // 2×1, checkmark on the left square
			.room(3, 4, 63)
			.room(3, 1, 63, w = 2, h = 2) // 2×2, nothing on it
			.room(0, 0, 63, h = 3).room(0, 2, 63, w = 2) // L of four squares
		val grid = MapGrid.read(p.colours, 7)!!
		val normal = grid.rooms.filter { it.kind == RoomKind.NORMAL }.sortedBy { it.squares.size }
		assertEquals(listOf(1, 2, 4, 4), normal.map { it.squares.size })
		assertEquals(RoomState.CLEARED, normal[1].state)
		assertEquals(setOf(MapRoom.Square(1, 4), MapRoom.Square(2, 4)), normal[1].squares.toSet())
		assertEquals(3, grid.roomsLeft)
	}

	@Test
	fun roomsTouchingWithoutADoorOrGapFillAreTwoRooms() {
		val p = f7().room(3, 5, 30).room(2, 5, 63).room(4, 5, 63).mark(4, 5, 34)
		val grid = MapGrid.read(p.colours, 7)!!
		assertEquals(3, grid.rooms.size)
		assertEquals(1, grid.roomsLeft)
	}

	@Test
	fun smallFloorsHaveFixedCornersAndBigRooms() {
		// F1: 18 px rooms, corner 22/11; the entrance's corner alone (modulo 22) would give 0/11 here.
		val f1 = Painter(18, 22, 11).room(1, 3, 30).room(1, 2, 63).doorDown(1, 2).room(0, 2, 66).doorRight(0, 2)
		assertEquals(2, MapGrid.read(f1.colours, 1)!!.roomsLeft)
		// F2 and F3: corner 11/11.
		val f3 = Painter(18, 11, 11).room(2, 4, 30).room(2, 3, 18).doorDown(2, 3, 18)
		val grid = MapGrid.read(f3.colours, 3)!!
		assertEquals(listOf(RoomKind.BLOOD, RoomKind.ENTRANCE), grid.rooms.map { it.kind }.sorted())
		// The Entrance: corner 22/22.
		val e = Painter(18, 22, 22).room(0, 0, 30).room(1, 0, 63).mark(1, 0, 30).doorRight(0, 0)
		assertEquals(0, MapGrid.read(e.colours, 0)!!.roomsLeft)
	}

	@Test
	fun fromF4TheEntranceGivesTheCorner() {
		// The grid may start elsewhere than 5/5: here at 15/5 (one square right of the usual, since the dungeon is narrower).
		val p = Painter(16, 15, 5).room(2, 4, 30).room(2, 3, 63).doorDown(2, 3).room(1, 4, 63).mark(1, 4, 34).doorRight(1, 4)
		val grid = MapGrid.read(p.colours, 5)!!
		assertEquals(3, grid.rooms.size)
		assertEquals(1, grid.roomsLeft)
	}

	@Test
	fun aBrokenOffEdgeOfGreenIsNotTheEntrance() {
		// A green checkmark is 4 wide; a green run cut by the right edge of the map counts no further than the row.
		val p = f7().room(1, 1, 63).mark(1, 1, 30).room(3, 5, 30)
		for (x in 120 until 128) p.colours[0 * 128 + x] = 30
		for (x in 0 until 10) p.colours[1 * 128 + x] = 30
		val grid = MapGrid.read(p.colours, 7)!!
		assertEquals(listOf(RoomKind.NORMAL, RoomKind.ENTRANCE), grid.rooms.map { it.kind }.sorted())
	}
}
