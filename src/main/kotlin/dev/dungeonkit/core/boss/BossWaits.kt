package dev.dungeonkit.core.boss

import dev.dungeonkit.core.parse.ChatEvent

/**
 * Counts down the [BossWait]s in client ticks. A wait starts at its line (again from the top if the line comes again), goes
 * down by one each tick, and is gone at 0; nothing more is said then. Fed while the feature showing it is off too, so turning
 * it on mid-wait shows the right time. Allocation-free.
 */
class BossWaits {
	private val left = IntArray(WAITS.size)

	/** Starts the wait [event] begins; returns it, or null for every other event. */
	fun onChat(event: ChatEvent?): BossWait? {
		val w = BossWait.of(event) ?: return null
		left[w.ordinal] = w.ticks
		return w
	}

	/** One client tick: every running wait goes down by one. Returns the wait that has just ended, or null. */
	fun tick(): BossWait? {
		var ended: BossWait? = null
		for (i in left.indices) {
			if (left[i] <= 0) continue
			if (--left[i] == 0) ended = ended ?: WAITS[i]
		}
		return ended
	}

	/** Ticks still to wait; 0 when [wait] isn't running. */
	fun ticksLeft(wait: BossWait): Int = left[wait.ordinal]

	/** Whether any wait is running. */
	fun any(): Boolean = left.any { it > 0 }

	/** Out of the run: every wait is gone. */
	fun clear() = left.fill(0)

	companion object {
		private val WAITS = BossWait.entries.toTypedArray()

		/**
		 * Tenths of a second still to wait, rounded up: a wait never reads as over while a tick of it is left (1 tick reads 0.1,
		 * 340 read 17.0).
		 */
		@JvmStatic
		fun tenths(ticks: Int): Int = (ticks + 1) / 2
	}
}
