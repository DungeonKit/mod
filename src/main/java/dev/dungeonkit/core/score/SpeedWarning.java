package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.Optional;

/**
 * Decides when to say that the clear is about to take too long for full speed points: once per run, {@value #AHEAD_SECONDS} s
 * before the {@link Moment}. {@link #reset()} at every run boundary.
 *
 * <p>Only where it can change what the player does: while clearing (in the boss fight nobody can choose to be quicker)
 * and while S+ is in reach ({@link RunGoal}), so never on the Entrance. If S+ comes back within that minute, it is said then.
 * A run first seen after the warning was due stays quiet: after a rejoin it may have been said already. A time that jumps over
 * it, or a floor that is known late, still gets it until the moment itself.
 *
 * <p>The best times are read anew each time, because they can be reset or put back during a run. That moves the moment, but a
 * run that was warned, or whose moment is over, stays quiet.
 */
public final class SpeedWarning {
	public static final int AHEAD_SECONDS = 60;

	private static final int NOT_SEEN = -1;

	/**
	 * What to be in time for.
	 *
	 * @param seconds run time up to which Speed can still be full
	 * @param enterBoss it is the last moment to enter the boss room; otherwise the floor's time limit itself
	 */
	public record Moment(int seconds, boolean enterBoss) {}

	/** The first run time known, {@link #NOT_SEEN} before that. */
	private int firstSeen = NOT_SEEN;
	private boolean done;

	public void reset() {
		firstSeen = NOT_SEEN;
		done = false;
	}

	/**
	 * The limit minus the player's best boss fight on the floor, if they were ever in the boss room by then. If not (no best, a
	 * fight about as long as the limit, a slow clear) that moment is nothing to aim for, and it is the limit, where the first
	 * point goes in the second after it.
	 */
	public static Moment moment(Floor floor, SplitBests bests) {
		int limit = ScoreTables.timeLimitSeconds(floor);
		long fight = bests.fight(floor);
		long entry = bests.of(floor).get(Split.BOSS);
		if (fight != SplitTimes.UNKNOWN && entry != SplitTimes.UNKNOWN) {
			long latest = limit - Math.ceilDiv(fight, 1000L);
			if (entry <= latest * 1000) return new Moment((int) latest, true);
		}
		return new Moment(limit, false);
	}

	/** Feeds a state of the run and the best times as they are now; what to warn about, if it is time to. */
	public Optional<Moment> update(DungeonState s, SplitBests bests) {
		if (done || s.phase() != RunPhase.CLEARING || s.elapsedSeconds().isEmpty()) return Optional.empty();
		int time = s.elapsedSeconds().getAsInt();
		if (firstSeen == NOT_SEEN) firstSeen = time;
		if (s.floor().isEmpty()) return Optional.empty();
		Moment moment = moment(s.floor().get(), bests);
		int due = moment.seconds() - AHEAD_SECONDS;
		if (time < due) return Optional.empty();
		if (time > moment.seconds() || firstSeen >= due) {
			done = true;
			return Optional.empty();
		}
		if (RunGoal.of(s).threshold() != ScoreTables.S_PLUS) return Optional.empty();
		done = true;
		return Optional.of(moment);
	}
}
