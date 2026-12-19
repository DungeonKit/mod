package dev.dungeonkit.core.splits

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreMilestones
import dev.dungeonkit.core.score.ScoreTables
import java.util.OptionalInt
import java.util.OptionalLong

/**
 * The run times at which a run's score estimate first reached S (270) and S+ (300), the moments "When S and S+ came" keeps
 * for the table and for Score's number after the run. They are the moments [ScoreMilestones] announces, so a run joined when it
 * already had a rank has no moment for it ([SplitTimes.UNKNOWN]), as has a run that never got there. An estimate that jumps
 * past both at once reached both then. Fed every state with the run and its time.
 */
class SPlusMoment {
	private val milestones = ScoreMilestones()
	private var run = Int.MIN_VALUE
	/** A known total of this run was S or more before: S came then, or before the run was seen. */
	private var sBefore = false

	/** Run time when this run first had S+, or [SplitTimes.UNKNOWN]. */
	var at: Long = SplitTimes.UNKNOWN
		private set

	/** Run time when this run first had S, or [SplitTimes.UNKNOWN]. */
	var s: Long = SplitTimes.UNKNOWN
		private set

	/**
	 * @param runId the tracker's run: another one starts over
	 * @param time the run time of `state` ([SplitTracker.now]), unknown before the clock or the sidebar says one
	 */
	fun update(state: DungeonState?, runId: Int, time: Long) {
		if (runId != run) {
			run = runId
			milestones.reset()
			sBefore = false
			at = SplitTimes.UNKNOWN
			s = SplitTimes.UNKNOWN
		}
		val total = if (state != null && state.runActive()) ScoreEstimate.of(state).total() else OptionalInt.empty()
		val reached = milestones.update(total)
		if (reached == ScoreTables.S_PLUS && at == SplitTimes.UNKNOWN) at = time
		if (reached != ScoreMilestones.NONE && !sBefore) s = time
		if (total.isPresent && total.asInt >= ScoreTables.S) sBefore = true
	}

	/** The moment of `threshold` ([ScoreTables.S] or [ScoreTables.S_PLUS]). */
	fun of(threshold: Int): Long = if (threshold == ScoreTables.S_PLUS) at else s
}

/**
 * A moment of [SPlusMoment] ([at]) and the earliest that ever happened in a won run on its floor before it ([best]); either may
 * be [SplitTimes.UNKNOWN]. The table's "S+" row, and the line beside Score's number after a run.
 */
data class SPlusTime(val at: Long, val best: Long) {
	/** `at` minus `best` (negative: earlier than ever), empty while either is unknown. */
	fun delta(): OptionalLong =
		if (at == SplitTimes.UNKNOWN || best == SplitTimes.UNKNOWN) OptionalLong.empty()
		else OptionalLong.of(SplitMillis.minus(at, best))

	companion object {
		@JvmField
		val NONE = SPlusTime(SplitTimes.UNKNOWN, SplitTimes.UNKNOWN)
	}
}
