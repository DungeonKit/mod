package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.model.BossPhase

/** Where a terminal of Goldor's phase stands: its section (1 to 4) and the spot its armour stand is near. */
data class TerminalSpot(val section: Int, val x: Double, val y: Double, val z: Double) {
	/** Squared distance from a point. */
	fun distanceSq(px: Double, py: Double, pz: Double): Double {
		val dx = px - x
		val dy = py - y
		val dz = pz - z
		return dx * dx + dy * dy + dz * dz
	}
}

/**
 * Which terminals of Goldor's phase (F7 and M7) are still open. Each terminal has an armour stand named "Inactive Terminal" over it
 * that turns into "Terminal Active" once somebody finished it; a stand counts for the spot of [SPOTS] it stands at. A spot keeps
 * what it was last seen as: stands leave and come back with the distance to the player, a finished terminal stays finished.
 *
 * Only in Goldor's phase; a new run ([RunBoundary.newRun]), leaving the phase or the dungeon forgets every spot.
 */
class OpenTerminals {
	enum class Seen { UNSEEN, OPEN, DONE }

	companion object {
		const val INACTIVE = "Inactive Terminal"
		const val ACTIVE = "Terminal Active"

		/** A stand this close (squared, blocks) to a spot is its terminal's; the figure NoammAddons uses. */
		const val NEAR_SQ = 1.5

		/** A player this close (blocks) to a spot stands at its terminal. */
		const val STANDING = 3.0

		/**
		 * The 17 terminals by section, 4, 5, 4 and 4. Ported from NoammAddons `floor7/TerminalESP.kt` (`terminalPositions`, CC0).
		 */
		@JvmField
		val SPOTS: List<TerminalSpot> = listOf(
			listOf(110, 113, 73), listOf(110, 119, 79), listOf(90, 112, 92), listOf(90, 122, 101),
		).map { spot(1, it) } + listOf(
			listOf(68, 109, 122), listOf(59, 119, 123), listOf(47, 109, 122), listOf(39, 108, 142), listOf(40, 124, 123),
		).map { spot(2, it) } + listOf(
			listOf(-2, 109, 112), listOf(-2, 119, 93), listOf(18, 123, 93), listOf(-2, 109, 77),
		).map { spot(3, it) } + listOf(
			listOf(41, 109, 30), listOf(44, 121, 30), listOf(67, 109, 30), listOf(72, 114, 47),
		).map { spot(4, it) }

		private fun spot(section: Int, xyz: List<Int>) =
			TerminalSpot(section, xyz[0].toDouble(), xyz[1].toDouble(), xyz[2].toDouble())

		/** The index in [SPOTS] of the spot a stand at x, y, z belongs to, or -1. */
		@JvmStatic
		fun spotOf(x: Double, y: Double, z: Double): Int = SPOTS.indexOfFirst { it.distanceSq(x, y, z) <= NEAR_SQ }

		/** The index of the spot a player at x, y, z stands at, or -1. */
		@JvmStatic
		fun standingAt(x: Double, y: Double, z: Double): Int =
			SPOTS.indexOfFirst { it.distanceSq(x, y, z) <= STANDING * STANDING }

		/** Whether [plain] is the name of a terminal's stand, open or done: the scanner skips every other stand. */
		@JvmStatic
		fun isTerminalName(plain: String): Boolean = plain.trim().let { it == INACTIVE || it == ACTIVE }
	}

	private val seen = Array(SPOTS.size) { Seen.UNSEEN }
	private var followed: DungeonState? = null
	private var inPhase = false

	/** Bumps whenever a spot changed. */
	var version = 0
		private set

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		val before = followed
		followed = s?.takeIf { it.inDungeon() }
		val now = s != null && s.inDungeon() && s.inBoss() && s.bossPhase().orElse(null) == BossPhase.GOLDOR
		val newRun = before != null && s != null && s.inDungeon() && RunBoundary.newRun(before, s)
		if (now != inPhase || newRun) {
			inPhase = now
			forget()
		}
	}

	/** Whether stands are read now. */
	fun active(): Boolean = inPhase

	/**
	 * A named armour stand at x, y, z ([plain] without formatting): the index of the spot it is the terminal of, or -1 for any other
	 * stand, and outside Goldor's phase.
	 */
	fun onStand(plain: String, x: Double, y: Double, z: Double): Int {
		if (!inPhase) return -1
		val to = when (plain.trim()) {
			INACTIVE -> Seen.OPEN
			ACTIVE -> Seen.DONE
			else -> return -1
		}
		val i = spotOf(x, y, z)
		if (i < 0 || seen[i] == to || seen[i] == Seen.DONE) return i
		seen[i] = to
		version++
		return i
	}

	/** What spot [i] of [SPOTS] was last seen as. */
	fun seen(i: Int): Seen = seen[i]

	/** Whether spot [i] is known to be open. */
	fun open(i: Int): Boolean = seen[i] == Seen.OPEN

	private fun forget() {
		if (seen.all { it == Seen.UNSEEN }) return
		seen.fill(Seen.UNSEEN)
		version++
	}
}
