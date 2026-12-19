package dev.dungeonkit.core.score;

import java.util.OptionalInt;

/**
 * Decides when the estimate first reaches S (270) and S+ (300) in a run, so each is announced once. A threshold that
 * is already met by the first known estimate of a run (joining or reconnecting late) is marked as seen without being
 * announced: the player didn't just get there. {@link #reset()} at every run boundary.
 */
public final class ScoreMilestones {
	/** Nothing new reached. */
	public static final int NONE = 0;

	private boolean seenAny;
	private boolean s;
	private boolean sPlus;

	public void reset() {
		seenAny = false;
		s = false;
		sPlus = false;
	}

	/**
	 * Feeds the current total; returns the highest threshold ({@link ScoreTables#S_PLUS} or {@link ScoreTables#S})
	 * reached for the first time this run, or {@link #NONE}. Unknown totals change nothing. Jumping past both at once
	 * returns S+ only.
	 */
	public int update(OptionalInt total) {
		if (total.isEmpty()) return NONE;
		int t = total.getAsInt();
		boolean first = !seenAny;
		seenAny = true;
		int reached = NONE;
		if (t >= ScoreTables.S && !s) {
			s = true;
			reached = ScoreTables.S;
		}
		if (t >= ScoreTables.S_PLUS && !sPlus) {
			sPlus = true;
			reached = ScoreTables.S_PLUS;
		}
		return first ? NONE : reached;
	}
}
