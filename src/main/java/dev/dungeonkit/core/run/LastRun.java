package dev.dungeonkit.core.run;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.splits.SplitTable;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The last run that reached its score screen, for {@code /dk last}. It is taken again with every state of the score
 * screen, so a score that comes later is in it, and kept through the hub and the next run until that one ends. A run
 * left before its end changes nothing. Client thread only.
 */
public final class LastRun {
	/** Hears each run that ends, and each change to it while its score screen is up. */
	public interface Listener {
		/** @param again the same run as the last call, with something new (a score that came later) */
		void ended(FinishedRun run, boolean again);
	}

	private final Supplier<SplitTable> splits;
	private final Listener listener;
	/** The last state of the run being followed; {@code null} outside a dungeon. */
	private DungeonState current;
	/** The last state before leaving a dungeon, to tell a rejoin. */
	private DungeonState left;
	private boolean whole;
	private Optional<FinishedRun> run = Optional.empty();

	/** @param splits the followed run's splits against the bests, read at its end; may give {@code null} */
	public LastRun(Supplier<SplitTable> splits) {
		this(splits, (run, again) -> {});
	}

	/** @param listener told after the run is taken, only when it changed (the run log saves it) */
	public LastRun(Supplier<SplitTable> splits, Listener listener) {
		this.splits = splits;
		this.listener = listener;
	}

	/** Every state the tracker publishes, after Splits has seen it. */
	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			if (current != null) left = current;
			current = null;
			return;
		}
		// The score screen of this same run was seen already: a later state changes that run, it isn't another one.
		boolean again;
		if (current == null && RunBoundary.backIn(left, s)) {
			whole = false;
			again = left.phase() == RunPhase.END;
		} else {
			boolean fresh = current == null || RunBoundary.newRun(current, s);
			whole = RunBoundary.startSeen(!fresh && whole, fresh ? null : current, s);
			again = !fresh && current.phase() == RunPhase.END;
		}
		current = s;
		if (s.phase() != RunPhase.END) return;
		FinishedRun next = FinishedRun.of(s, splits.get(), whole);
		if (again && run.isPresent() && run.get().equals(next)) return;
		run = Optional.of(next);
		listener.ended(next, again);
	}

	/** The last run that ended, the one on its score screen included. */
	public Optional<FinishedRun> run() {
		return run;
	}
}
