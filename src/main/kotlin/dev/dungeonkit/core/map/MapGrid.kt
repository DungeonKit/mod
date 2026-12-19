package dev.dungeonkit.core.map

/** What a room on the dungeon map is, told by its colour. */
enum class RoomKind {
	BLOOD, FAIRY, RARE, MINIBOSS, PUZZLE, TRAP, NORMAL, ENTRANCE;

	companion object {
		// Ported from NoammAddons (CC0): utils/dungeons/map/core/RoomType.kt
		@JvmStatic
		fun ofColour(colour: Int): RoomKind? = when (colour) {
			18 -> BLOOD
			82 -> FAIRY
			34 -> RARE
			74 -> MINIBOSS
			66 -> PUZZLE
			62 -> TRAP
			63, 85 -> NORMAL
			30 -> ENTRANCE
			else -> null
		}
	}
}

/** How far a room is, best first: a room of several squares takes the best any of them shows. */
enum class RoomState {
	/** Green checkmark: every secret found. */
	GREEN,
	/** White checkmark: cleared. */
	CLEARED,
	/** Opened (or seen), nothing on it yet. */
	OPENED,
	/** Red cross: a puzzle that was failed. Nothing more to do there. */
	FAILED,
	/** Grey with a question mark: next to an open door, not opened. */
	UNOPENED;

	/** Still something to do: opened or not yet opened, no checkmark and not a failed puzzle. */
	val left: Boolean get() = this == OPENED || this == UNOPENED
}

/** One room: its kind, its state and the squares (0..5, 0..5) it covers. */
data class MapRoom(val kind: RoomKind, val state: RoomState, val squares: List<Square>) {
	data class Square(val x: Int, val y: Int)

	/** A room that still wants clearing; the entrance never does. */
	val left: Boolean get() = kind != RoomKind.ENTRANCE && state.left
}

/**
 * The rooms on the dungeon map (the filled map Hypixel keeps in the ninth hotbar slot), read from its 128×128 colour bytes. The map
 * draws only rooms someone has opened and the grey ones next to their doors, so [roomsLeft] is a floor: there may be more.
 *
 * Grid: up to 6×6 rooms of 16 px (18 on small floors) with a 4 px gap. The entrance's top edge, the first run of 16 or 18 bytes of
 * colour 30, gives the size and, from F4 up, the corner; F1–F3 and the Entrance have fixed corners.
 */
class MapGrid private constructor(val rooms: List<MapRoom>) {
	/** Rooms on the map without a checkmark, other than the entrance and failed puzzles. */
	val roomsLeft: Int get() = rooms.count { it.left }

	companion object {
		const val SIDE = 128
		private const val TILES = 11

		/**
		 * The map's rooms, or `null` when the colours are not a dungeon map (no entrance edge of 16 or 18, as in the boss room).
		 * @param floorNumber 0 for the Entrance, 1–7 for F1–F7 and M1–M7
		 */
		@JvmStatic
		fun read(colours: ByteArray, floorNumber: Int): MapGrid? {
			if (colours.size < SIDE * SIDE) return null
			// Ported from NoammAddons (CC0): utils/dungeons/map/utils/MapUtils.kt (calibrateMap, findEntranceCorner)
			val (start, size) = entranceEdge(colours)
			if (size != 16 && size != 18) return null
			val cornerX: Int
			val cornerY: Int
			when (floorNumber) {
				0 -> { cornerX = 22; cornerY = 22 }
				1 -> { cornerX = 22; cornerY = 11 }
				2, 3 -> { cornerX = 11; cornerY = 11 }
				else -> { cornerX = (start % SIDE) % (size + 4); cornerY = (start / SIDE) % (size + 4) }
			}
			return MapGrid(rooms(colours, size, cornerX, cornerY))
		}

		/** Index of the first byte and length of the first run, within a row, of at least 16 bytes of colour 30 (0 long if none). */
		private fun entranceEdge(colours: ByteArray): Pair<Int, Int> {
			for (y in 0 until SIDE) {
				var length = 0
				for (x in 0..SIDE) {
					if (x < SIDE && colours[y * SIDE + x] == ENTRANCE) {
						length++
					} else {
						if (length >= 16) return (y * SIDE + x - length) to length
						length = 0
					}
				}
			}
			return 0 to 0
		}

		// Ported from NoammAddons (CC0): utils/dungeons/map/handlers/HotbarMapScanner.kt (updateMap, scanTile, getConnected)
		private fun rooms(colours: ByteArray, size: Int, cornerX: Int, cornerY: Int): List<MapRoom> {
			val half = size / 2
			val step = half + 2
			val kinds = arrayOfNulls<RoomKind>(TILES * TILES)
			val states = arrayOfNulls<RoomState>(TILES * TILES)
			fun at(x: Int, y: Int): Int = if (x in 0 until SIDE && y in 0 until SIDE) colours[y * SIDE + x].toInt() and 0xFF else 0
			for (ty in 0 until TILES) for (tx in 0 until TILES) {
				val mx = cornerX + half + tx * step
				val my = cornerY + half + ty * step
				if (mx >= SIDE || my >= SIDE) continue
				val centre = at(mx, my)
				if (centre == 0) continue
				val i = ty * TILES + tx
				if (tx % 2 == 0 && ty % 2 == 0) {
					// A room square: its top-left pixel is the kind, its middle the checkmark or cross.
					val kind = RoomKind.ofColour(at(mx - half, my - half)) ?: continue
					kinds[i] = kind
					states[i] = when (centre) {
						18 -> if (kind == RoomKind.PUZZLE) RoomState.FAILED else RoomState.OPENED
						30 -> if (kind == RoomKind.ENTRANCE) RoomState.OPENED else RoomState.GREEN
						34 -> RoomState.CLEARED
						85, 119 -> RoomState.UNOPENED
						else -> RoomState.OPENED
					}
				} else {
					// Between two squares: a door has the gap 4 px to the side, a room going on has its own colour there.
					val side = if (ty % 2 == 1) at(mx - 4, my) else at(mx, my - 4)
					if (side == 0) continue
					kinds[i] = RoomKind.ofColour(side) ?: continue
				}
			}
			val seen = BooleanArray(TILES * TILES)
			val rooms = mutableListOf<MapRoom>()
			for (start in 0 until TILES * TILES) {
				if (states[start] == null || seen[start]) continue
				val kind = kinds[start] ?: continue
				var best: RoomState? = null
				val squares = mutableListOf<MapRoom.Square>()
				val queue = ArrayDeque(listOf(start))
				seen[start] = true
				while (queue.isNotEmpty()) {
					val i = queue.removeFirst()
					val tx = i % TILES
					val ty = i / TILES
					val state = states[i]
					if (state != null) {
						squares += MapRoom.Square(tx / 2, ty / 2)
						best = best?.let { minOf(it, state) } ?: state
					}
					for ((dx, dy) in NEIGHBOURS) {
						val nx = tx + dx
						val ny = ty + dy
						if (nx !in 0 until TILES || ny !in 0 until TILES) continue
						val n = ny * TILES + nx
						if (seen[n] || kinds[n] == null) continue
						seen[n] = true
						queue += n
					}
				}
				rooms += MapRoom(kind, best ?: RoomState.OPENED, squares)
			}
			return rooms
		}

		private const val ENTRANCE: Byte = 30
		private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
	}
}
