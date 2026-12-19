package dev.dungeonkit.core.splits

import dev.dungeonkit.core.model.Floor
import java.util.Optional

/**
 * The time a run is heading for: its last split plus the best segments from there on. Once the running segment takes longer
 * than its best, the time moves on with the clock, so it never promises what is already lost. Not the best End minus the
 * best split: those can come from different runs.
 *
 * @property next when the running segment ends at best
 * @property after the best segments after that one, 0 for the last
 */
data class Projection(val next: Long, val after: Long) {
	/** The projected End at run time [now]; an unknown [now] counts as in time. Allocation-free. */
	fun at(now: Long): Long {
		if (next == SplitTimes.UNKNOWN) return SplitTimes.UNKNOWN
		return SplitMillis.plus(if (SplitMillis.beats(next, now)) now else next, after) // nothing beats an unknown one, -1
	}

	companion object {
		/** A segment that is needed has no best, or it isn't known where the run stands. */
		@JvmField
		val NONE = Projection(SplitTimes.UNKNOWN, SplitTimes.UNKNOWN)

		/**
		 * @param since the last split of the run so far, `null` if it had none yet
		 * @param at when that was, 0 for the start
		 */
		@JvmStatic
		fun of(segments: SplitTimes, floor: Floor, since: Split?, at: Long): Projection {
			val on = Optional.of(floor)
			// The first split still ahead decides; none ahead means the run is at the end already. A boss part without a best
			// segment had no row in any run, so it isn't ahead either (as in SplitBests.sumAfter).
			val s = Split.all().firstOrNull {
				it.on(on) && (it.bossStep().isEmpty || segments.known(it)) && (since == null || it > since)
			} ?: return NONE
			val after = SplitBests.sumAfter(segments, s, floor)
			if (at == SplitTimes.UNKNOWN || !segments.known(s) || after == SplitTimes.UNKNOWN) return NONE
			return Projection(SplitMillis.plus(at, segments.get(s)), after)
		}
	}
}
