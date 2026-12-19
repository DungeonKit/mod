package dev.dungeonkit.core.dungeon

import dev.dungeonkit.core.model.Floor

/**
 * Where each floor's boss room is, so that a run joined again inside it knows it is in the boss before anyone speaks
 * ([DungeonTracker.onPosition]). Master Mode floors have the same rooms. The Entrance has none.
 *
 * The rooms of the clearing (a 6×6 grid of 32-block rooms whose first centre is x = z = -185, so up to -9 on both axes)
 * never count: the boxes of floors 1 to 4 reach into that grid's corner, where an ordinary room stands.
 */
object BossRooms {
	/** Last block of the clearing grid on both axes: the corner room spans -40..-10. */
	const val GRID_END = -9.0

	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/utils/location/LocationUtils.kt (bossRoomBounds).
	// x1, y1, z1, x2, y2, z2 per floor 1..7; the corners come in any order.
	private val BOXES = arrayOf(
		doubleArrayOf(-14.0, 55.0, 49.0, -72.0, 146.0, -40.0),
		doubleArrayOf(-40.0, 99.0, -40.0, 24.0, 54.0, 59.0),
		doubleArrayOf(-40.0, 118.0, -40.0, 42.0, 64.0, 37.0),
		doubleArrayOf(-40.0, 112.0, -40.0, 50.0, 53.0, 47.0),
		doubleArrayOf(-40.0, 112.0, -8.0, 50.0, 53.0, 118.0),
		doubleArrayOf(-40.0, 51.0, -8.0, 22.0, 110.0, 134.0),
		doubleArrayOf(-8.0, 0.0, -8.0, 134.0, 254.0, 147.0),
	)

	/** Whether ([x], [y], [z]) is in [floor]'s boss room and not in a room of the clearing. */
	@JvmStatic
	fun contains(floor: Floor, x: Double, y: Double, z: Double): Boolean {
		val b = BOXES.getOrNull(floor.number() - 1) ?: return false
		if (x <= GRID_END && z <= GRID_END) return false
		return within(x, b[0], b[3]) && within(y, b[1], b[4]) && within(z, b[2], b[5])
	}

	private fun within(v: Double, a: Double, b: Double): Boolean = v >= minOf(a, b) && v <= maxOf(a, b)
}
