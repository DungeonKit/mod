package dev.dungeonkit.core.device

/**
 * The arrow device of section 3 in Goldor's phase (F7/M7): a 5×5 wall of item frames at x [X], y [Y]..[Y]+4, z [Z]..[Z]+4, some holding
 * an arrow. A click turns an arrow one step (of [STEPS]); the device is done when every arrow points the way its board wants. Which of
 * the nine boards it is follows from where the arrows are; an empty frame stays empty.
 *
 * A board is 25 rotations (0 to 7, or [EMPTY]) by index `dy + 5 * dz`, with `dy = y - Y` and `dz = z - Z` ([index]).
 */
object ArrowAlign {
	/** The x of the frames' blocks. */
	const val X = -2

	/** The lowest frame's y. */
	const val Y = 120

	/** The first column's z. */
	const val Z = 75

	const val SIDE = 5
	const val SIZE = SIDE * SIDE

	/** No arrow in this frame. */
	const val EMPTY = -1

	/** Rotations of an item frame; one click turns it one on. */
	const val STEPS = 8

	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/floor7/devices/ArrowAlign.kt (possibleSolutions)
	private val BOARDS: List<IntArray> = listOf(
		intArrayOf(7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, -1, -1, -1, 7, 1),
		intArrayOf(-1, -1, 7, 7, 5, -1, 7, 1, -1, 5, -1, -1, -1, -1, -1, -1, 7, 5, -1, 1, -1, -1, 7, 7, 1),
		intArrayOf(7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, -1, 7, 5, -1, -1, -1, -1, 5, -1, -1, -1, 3, 3),
		intArrayOf(5, 3, 3, 3, -1, 5, -1, -1, -1, -1, 7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, -1),
		intArrayOf(5, 3, 3, 3, 3, 5, -1, -1, -1, 1, 7, 7, -1, -1, 1, -1, -1, -1, -1, 1, -1, 7, 7, 7, 1),
		intArrayOf(7, 7, 7, 7, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, -1, 7, 7, 7, 1),
		intArrayOf(-1, -1, -1, -1, -1, 1, -1, 1, -1, 1, 1, -1, 1, -1, 1, 1, -1, 1, -1, 1, -1, -1, -1, -1, -1),
		intArrayOf(-1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, 7, 7, 7, 7, 1, -1, -1, -1, -1, -1),
		intArrayOf(-1, -1, -1, -1, -1, -1, 1, -1, 1, -1, 7, 1, 7, 1, 3, 1, -1, 1, -1, 1, -1, -1, -1, -1, -1),
	)

	/** How many boards are known. */
	val boardCount: Int get() = BOARDS.size

	/** A copy of known board [n], for tests and the staged run. */
	@JvmStatic
	fun board(n: Int): IntArray = BOARDS[n].copyOf()

	/** The index of the frame at y, z, or -1 outside the wall. */
	@JvmStatic
	fun index(y: Int, z: Int): Int {
		val dy = y - Y
		val dz = z - Z
		return if (dy in 0 until SIDE && dz in 0 until SIDE) dy + SIDE * dz else -1
	}

	/** Clicks that turn [now] into [target], 0 to 7. */
	@JvmStatic
	fun clicks(now: Int, target: Int): Int = Math.floorMod(target - now, STEPS)

	/**
	 * The clicks each frame of [now] still needs (0 for a right or empty one), or null when its arrows are where no known board has them
	 * (an empty wall, a frame not loaded yet, or a board nobody has written down).
	 */
	@JvmStatic
	fun solve(now: IntArray): IntArray? {
		if (now.size != SIZE) return null
		val board = BOARDS.firstOrNull { b -> b.indices.all { (b[it] == EMPTY) == (now[it] == EMPTY) } } ?: return null
		return IntArray(SIZE) { if (board[it] == EMPTY) 0 else clicks(now[it], board[it]) }
	}
}
