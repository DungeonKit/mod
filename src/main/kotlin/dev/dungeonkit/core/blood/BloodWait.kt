package dev.dungeonkit.core.blood

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor

/**
 * How long from the blood door opening until the Watcher's first mobs can be hit, counted on a tick clock.
 *
 * Starts only when this run's states show the door going from shut to open while clearing: a run joined or rejoined after the
 * door opened shows nothing (its moment was not seen, so it is never guessed). After the wait it stays [ready] until the blood room is
 * cleared, the boss starts, the run ends or a new one begins. The clock is whatever the caller counts in (the client's ticks): a server
 * that lags runs behind it, so the moment can come a little early, as NoammAddons says of its own table.
 */
class BloodWait {
	companion object {
		// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/dungeon/BloodCamp.kt (moveTimes),
		// by floor number, Entrance first. Its own note: "Not always accurate". Master Mode uses the same row.
		private val TICKS = intArrayOf(480, 580, 500, 500, 500, 470, 470, 420)

		/** Ticks from the door opening to the first mobs that can be hit on [floor]. */
		@JvmStatic
		fun ticks(floor: Floor): Int = TICKS[floor.number()]

		/** Whole seconds shown for [ticks] left: rounded up, so "0:00" never stands while there is still a wait. */
		@JvmStatic
		fun seconds(ticks: Int): Int = (ticks + 19) / 20

		/** No moment counted: a primitive, as [left] is read every frame. */
		const val NONE = -1L
	}

	private var followed: DungeonState? = null

	/** The tick the mobs can be hit at; [NONE] while nothing is counted. */
	private var readyAt = NONE
	private var told = false

	/** Every state the tracker publishes, with the tick it came on. */
	fun onState(s: DungeonState?, tick: Long) {
		val prev = followed
		if (s == null || !s.inDungeon()) {
			followed = null
			stop()
			return
		}
		followed = s
		val sameRun = prev != null && !RunBoundary.newRun(prev, s)
		if (!sameRun) stop()
		if (s.phase() != RunPhase.CLEARING || s.bloodCleared()) {
			stop()
			return
		}
		val floor = s.floor().orElse(null) ?: return
		if (prev != null && sameRun && readyAt == NONE && !prev.bloodOpened() && s.bloodOpened()) {
			readyAt = tick + ticks(floor)
			told = false
		}
	}

	private fun stop() {
		readyAt = NONE
	}

	/** Ticks until the mobs can be hit (0 once they can), -1 while nothing is counted. */
	fun left(tick: Long): Int = if (readyAt == NONE) -1 else maxOf(0L, readyAt - tick).toInt()

	/** True exactly once a run: on the first tick the mobs can be hit. */
	fun ready(tick: Long): Boolean {
		if (readyAt == NONE || told || tick < readyAt) return false
		told = true
		return true
	}
}
