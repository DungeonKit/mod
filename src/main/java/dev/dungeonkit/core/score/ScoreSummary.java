package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The one score a run shows: Hypixel's own "Team Score" once it has been printed, otherwise the estimate. Everything
 * the panel says about the total (header, rank, what's missing for S / S+) comes from here, so the total and
 * what is missing can never disagree.
 *
 * @param total  the score, or empty while the estimate is unknown and Hypixel hasn't printed one
 * @param rank   Hypixel's rank letter when printed with the score, else {@link ScoreTables#tier} of the total
 * @param actual true when {@code total} is Hypixel's own score, not the estimate
 * @param targets false on the Entrance, where a perfect run is 214 and nobody counts to S
 * @param goal   the best threshold the run can still get ({@link RunGoal#threshold}); S+ with Hypixel's own score, where
 *               {@link #missing} says how far off it was
 */
public record ScoreSummary(OptionalInt total, Optional<String> rank, boolean actual,
		boolean targets, int goal) {
	public static final ScoreSummary UNKNOWN = new ScoreSummary(OptionalInt.empty(), Optional.empty(), false, true,
			ScoreTables.S_PLUS);

	public static ScoreSummary of(DungeonState s, ScoreEstimate e) {
		boolean targets = s == null || !s.floor().equals(Optional.of(Floor.ENTRANCE));
		if (s != null && s.score().isPresent()) {
			int score = s.score().getAsInt();
			String rank = s.scoreRank().filter(r -> !r.isBlank()).orElse(ScoreTables.tier(score));
			return new ScoreSummary(OptionalInt.of(score), Optional.of(rank), true, targets, ScoreTables.S_PLUS);
		}
		OptionalInt t = e.total();
		if (t.isEmpty()) return UNKNOWN;
		return new ScoreSummary(t, Optional.of(ScoreTables.tier(t.getAsInt())), false, targets,
				RunGoal.of(s).threshold());
	}

	/**
	 * The next threshold to reach: S below 270, S+ below 300; empty once S+ is reached, while unknown, on the Entrance and when
	 * it is out of reach ({@link #outOfReach}).
	 */
	public OptionalInt nextThreshold() {
		OptionalInt next = above();
		return next.isPresent() && next.getAsInt() > goal ? OptionalInt.empty() : next;
	}

	/** The threshold that would be next but can't be reached any more. */
	public OptionalInt outOfReach() {
		OptionalInt next = above();
		return next.isPresent() && next.getAsInt() > goal ? next : OptionalInt.empty();
	}

	private OptionalInt above() {
		if (total.isEmpty() || !targets) return OptionalInt.empty();
		int t = total.getAsInt();
		if (t < ScoreTables.S) return OptionalInt.of(ScoreTables.S);
		if (t < ScoreTables.S_PLUS) return OptionalInt.of(ScoreTables.S_PLUS);
		return OptionalInt.empty();
	}

	/** Points still missing for {@link #nextThreshold()}; empty when there is none. */
	public OptionalInt missing() {
		OptionalInt next = nextThreshold();
		return next.isEmpty() ? next : OptionalInt.of(next.getAsInt() - total.getAsInt());
	}

	/** True once the total is S+ (300) or more. */
	public boolean sPlusReached() {
		return total.isPresent() && total.getAsInt() >= ScoreTables.S_PLUS;
	}
}
