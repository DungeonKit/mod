package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import java.util.function.LongSupplier;

/**
 * The run time to the millisecond, counted from Mort's opening line. The sidebar's "Time Elapsed" has whole seconds and
 * is read twice a second, so it can be a second and a half late; it is only used to check this clock. Once the two are
 * further apart than that explains (a frozen server, a start that wasn't one), this clock has no time for the rest of
 * the run, and the caller falls back to the sidebar.
 *
 * <p>Fed every published {@link DungeonState}. Mort's line is the only thing that starts a run before the sidebar counts;
 * a run that begins with seconds on the sidebar was joined part-way, and has no start here.
 */
public final class RunClock {
	/** How far the sidebar may be ahead of this clock: Mort may speak a moment after the server starts counting. */
	static final long SIDEBAR_AHEAD_MS = 1_000;
	/** How far it may be behind when it changes: its own second, the poll, and a second of lag. */
	static final long SIDEBAR_BEHIND_MS = 2_500;

	private final LongSupplier now;
	private DungeonState last;
	private boolean running;
	private long start;

	/** @param now a clock in milliseconds that never jumps */
	public RunClock(LongSupplier now) {
		this.now = now;
	}

	/** Takes the next state; {@code null} or out of a dungeon stops the clock. */
	public void update(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			last = null;
			running = false;
			return;
		}
		if (last != null && RunBoundary.newRun(last, s)) {
			last = null;
			running = false;
		}
		boolean waiting = last == null || last.phase() == RunPhase.LOBBY;
		int sidebar = s.elapsedSeconds().orElse(0);
		if (waiting && s.phase() == RunPhase.CLEARING && sidebar == 0) {
			running = true;
			start = now.getAsLong();
		} else if (running && sidebar != 0 && (last == null || !s.elapsedSeconds().equals(last.elapsedSeconds()))) {
			long ahead = now.getAsLong() - start - sidebar * 1000L;
			if (ahead < -SIDEBAR_AHEAD_MS || ahead > SIDEBAR_BEHIND_MS) running = false;
		}
		last = s;
	}

	/** Time since the start, marked as exact ({@link SplitMillis}), or {@link SplitTimes#UNKNOWN}. */
	public long millis() {
		return running ? SplitMillis.exact(now.getAsLong() - start) : SplitTimes.UNKNOWN;
	}
}
