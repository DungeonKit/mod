package dev.dungeonkit.core.run;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitTable;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * What is known of a run that reached its score screen, won or lost. Unknown values are empty, never 0. Times are in
 * milliseconds as {@code SplitMillis} keeps them: a multiple of 1000 is known to the second only.
 *
 * @param time     the End split when it was timed, otherwise the sidebar's run time at the score screen
 * @param delta    {@code time} against the best End before this run (negative: faster); empty for a lost run
 * @param loss     the split where the most time was lost against the best
 * @param compared the splits were compared with best times, so an empty {@code loss} means nothing was lost
 * @param whole    the run was seen from its start, without a break; otherwise counts may be short
 * @param splits   the run's own split times, {@link SplitTimes#NONE} when they weren't followed (Splits off)
 */
public record FinishedRun(Optional<Floor> floor, boolean won, OptionalLong time, OptionalLong delta, OptionalInt score,
		Optional<String> rank, OptionalInt secrets, OptionalInt crypts, OptionalInt deaths, Optional<SplitTable.Loss> loss,
		boolean compared, boolean whole, SplitTimes splits) {

	/** @param splits the run's splits against the bests; {@code null} when they weren't followed (Splits off) */
	public static FinishedRun of(DungeonState end, SplitTable splits, boolean whole) {
		OptionalLong time = end.elapsedSeconds().isPresent()
				? OptionalLong.of(end.elapsedSeconds().getAsInt() * 1000L) : OptionalLong.empty();
		OptionalLong delta = OptionalLong.empty();
		boolean compared = false;
		SplitTimes own = SplitTimes.NONE;
		if (splits != null) {
			for (SplitTable.Row r : splits.rows()) {
				compared |= r.delta().isPresent();
				if (r.time().isPresent()) own = own.with(r.split(), r.time().getAsLong());
				if (r.split() != Split.END || r.time().isEmpty()) continue;
				time = r.time();
				delta = r.delta();
			}
		}
		Optional<SplitTable.Loss> loss = splits == null ? Optional.empty() : splits.loss();
		return new FinishedRun(end.floor(), end.won(), time, delta, end.score(), end.scoreRank(), end.secretsFound(),
				end.crypts(), end.deaths(), loss, compared, whole, own);
	}
}
