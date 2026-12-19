package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.Optional;

/**
 * Records the run time at each {@link Split} the moment the tracker's state first shows it. Fed every published
 * {@link DungeonState}; times come from a {@link RunClock}, or from the sidebar's "Time Elapsed" (whole seconds) while
 * that has none ({@link SplitMillis} tells them apart).
 *
 * <p>Only splits that are <i>seen happening</i> get a time. A split that has already passed when the run is first seen
 * (joining or reconnecting mid-run) stays unknown, never timed at the join moment. A run whose start wasn't seen
 * ({@link #countsForBests()} false) still shows its live splits but never sets personal bests, because the tracker
 * can't tell a boss entry from a reconnect during the boss. On floor 7 a boss phase whose first line was missed stays
 * unknown too, never timed at the next one's; the same for the parts of the floor 1 to 6 fights ({@link Split#bossStep()}). A lost run has a score screen as well, but no {@link Split#END}.
 */
public final class SplitTracker {
	private static final Split[] SPLITS = Split.all();

	private final long[] times = new long[SPLITS.length];
	private final boolean[] armed = new boolean[SPLITS.length];
	private final RunClock clock;
	private DungeonState last;
	private Optional<Floor> floor = Optional.empty();
	private boolean startSeen;
	private boolean finished;
	private boolean finishPending;
	private boolean winPending;
	private int version;
	private int runId;

	public SplitTracker(RunClock clock) {
		this.clock = clock;
		clear();
	}

	/**
	 * Takes the next state ({@code null} or out of a dungeon ends the run without finishing it). Returns whether the
	 * shown splits changed.
	 */
	public boolean update(DungeonState s) {
		clock.update(s);
		if (s == null || !s.inDungeon()) {
			boolean had = last != null;
			if (had) clear();
			return had;
		}
		boolean changed = false;
		if (last == null || RunBoundary.newRun(last, s)) {
			clear();
			for (Split sp : SPLITS) armed[sp.ordinal()] = !passed(sp, s);
			changed = true;
		}
		startSeen = RunBoundary.startSeen(startSeen, last, s);
		// After a reconnect into the boss room the first line heard can be any of that boss's lines, so only a run whose
		// start was seen, or a phase taking over from another, gives a phase its start.
		boolean midPhase = !startSeen && s.bossPhase().isPresent() && (last == null || last.bossPhase().isEmpty());
		last = s;
		if (s.floor().isPresent() && !s.floor().equals(floor)) {
			floor = s.floor();
			changed = true;
		}
		if (s.phase() == RunPhase.END && !finished && armed[Split.END.ordinal()]) {
			finished = true;
			finishPending = true;
			changed = true;
		}
		for (Split sp : SPLITS) {
			int i = sp.ordinal();
			if (!armed[i] || !happens(sp, s)) continue;
			armed[i] = false;
			if (midPhase && sp.bossPhase().isPresent()) continue;
			times[i] = time(s);
			changed = true;
			if (sp == Split.END) winPending = true;
		}
		if (changed) version++;
		return changed;
	}

	/**
	 * Where the run is heading by {@code bests}; {@link Projection#NONE} outside the run itself (lobby, score screen) and
	 * while it isn't known where it stands. That is so after joining part-way until a split is seen: the chat said before
	 * that whether the blood door is open. A boss entry counts there only after a split that was seen, because a boss who
	 * speaks in the middle of the fight looks like one.
	 */
	public Projection projection(SplitBests bests) {
		if (last == null || floor.isEmpty()
				|| (last.phase() != RunPhase.CLEARING && last.phase() != RunPhase.BOSS)) return Projection.NONE;
		Split since = null;
		boolean placed = startSeen;
		for (Split sp : SPLITS) {
			if (armed[sp.ordinal()] || !sp.on(floor)) continue;
			since = sp;
			placed |= sp != Split.BOSS && times[sp.ordinal()] != SplitTimes.UNKNOWN;
		}
		if (!placed) return Projection.NONE;
		return bests.projection(floor.get(), since, since == null ? 0 : times[since.ordinal()]);
	}

	/** The run time now, or {@link SplitTimes#UNKNOWN}; allocation-free. */
	public long now() {
		return last == null ? SplitTimes.UNKNOWN : time(last);
	}

	private long time(DungeonState s) {
		long exact = clock.millis();
		if (exact != SplitTimes.UNKNOWN) return exact;
		return s.elapsedSeconds().isPresent() ? s.elapsedSeconds().getAsInt() * 1000L : SplitTimes.UNKNOWN;
	}

	/** Splits of the current run so far (empty outside a run). */
	public SplitTimes times() {
		return SplitTimes.of(times);
	}

	/** Time at {@code s} in the current run, or {@link SplitTimes#UNKNOWN}; allocation-free. */
	public long time(Split s) {
		return times[s.ordinal()];
	}

	/** Floor of the current run, once the sidebar has said it. */
	public Optional<Floor> floor() {
		return floor;
	}

	/** Phase of the current run; {@link RunPhase#NONE} outside one. */
	public RunPhase phase() {
		return last == null ? RunPhase.NONE : last.phase();
	}

	/** Whether a run (any dungeon state) is being followed. */
	public boolean active() {
		return last != null;
	}

	/** Whether the run reached its score screen, won or lost. */
	public boolean finished() {
		return finished;
	}

	/** Whether the start of this run was seen (needed for its times to count as personal bests). */
	public boolean countsForBests() {
		return startSeen;
	}

	/** True exactly once per run, on the first call after it reached its score screen, won or lost. */
	public boolean consumeFinish() {
		boolean f = finishPending;
		finishPending = false;
		return f;
	}

	/** True exactly once per won run, on the first call after the End split; the caller then records bests. */
	public boolean consumeWin() {
		boolean w = winPending;
		winPending = false;
		return w;
	}

	/** Bumps on every change of what {@link #times()} or {@link #floor()} return; cheap change detection for UIs. */
	public int version() {
		return version;
	}

	/** Changes whenever a run boundary passes (new run, requeue, leaving); lets UIs reset per-run layout. */
	public int runId() {
		return runId;
	}

	private void clear() {
		java.util.Arrays.fill(times, SplitTimes.UNKNOWN);
		java.util.Arrays.fill(armed, false);
		last = null;
		floor = Optional.empty();
		startSeen = false;
		finished = false;
		finishPending = false;
		winPending = false;
		version++;
		runId++;
	}

	/** The split has already happened in {@code s} (used when a run is first seen). */
	private static boolean passed(Split sp, DungeonState s) {
		return switch (sp) {
			case BLOOD_OPEN -> s.bloodOpened();
			case BLOOD_CLEARED -> s.bloodCleared();
			case BOSS -> s.phase() == RunPhase.BOSS || s.phase() == RunPhase.END;
			case STORM, GOLDOR, NECRON, WITHER_KING -> reached(sp.bossPhase(), s);
			case BONZO_AGAIN, SCARF, PROFESSOR, GUARDIFESSOR, THORN, LIVID, GIANTS, SADAN ->
					s.bossStep().isPresent() && s.bossStep().get().compareTo(sp.bossStep().orElseThrow()) >= 0;
			case END -> s.phase() == RunPhase.END;
		};
	}

	/** {@code s} shows the split happening now (given it hadn't before). */
	private static boolean happens(Split sp, DungeonState s) {
		return switch (sp) {
			case BLOOD_OPEN -> s.bloodOpened();
			case BLOOD_CLEARED -> s.bloodCleared();
			// A later boss speaking first means the entry itself was missed.
			case BOSS -> s.phase() == RunPhase.BOSS && s.bossStep().isEmpty()
					&& (s.bossPhase().isEmpty() || s.bossPhase().get() == BossPhase.MAXOR);
			case STORM, GOLDOR, NECRON, WITHER_KING -> s.phase() == RunPhase.BOSS && s.bossPhase().equals(sp.bossPhase());
			// Each is one line of its own, so unlike a phase it is never heard part-way into its part.
			case BONZO_AGAIN, SCARF, PROFESSOR, GUARDIFESSOR, THORN, LIVID, GIANTS, SADAN ->
					s.phase() == RunPhase.BOSS && s.bossStep().equals(sp.bossStep());
			case END -> s.phase() == RunPhase.END && s.won();
		};
	}

	/** The boss fight in {@code s} is at {@code phase} or past it. */
	private static boolean reached(Optional<BossPhase> phase, DungeonState s) {
		return s.bossPhase().isPresent() && phase.isPresent() && s.bossPhase().get().compareTo(phase.get()) >= 0;
	}
}
