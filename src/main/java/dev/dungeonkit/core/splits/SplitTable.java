package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * A run's splits next to the bests they are compared with: one row per split the floor has, in milliseconds as
 * shown ({@link SplitMillis}: exact, or in whole seconds).
 *
 * <p>The "most lost" row is where the delta grew most since the split before it. That is the loss the player can read
 * off the delta column. The difference of two best times is no segment: they can come from different runs, so nobody
 * ever ran it, and it can even be negative. {@link SplitBests} keeps the best segments of their own.
 */
public record SplitTable(List<Row> rows) {
	/**
	 * One split.
	 *
	 * @param time run time at the split
	 * @param delta {@code time} minus the best (negative: ahead); empty when either is unknown
	 * @param segment time since the split before it (the run's start for the first one); empty when either is unknown,
	 *     because a segment across a missed split would blame this one for both
	 * @param mostLost this split lost the most time; at most one row, none when nothing was lost
	 */
	public record Row(Split split, OptionalLong time, OptionalLong delta, OptionalLong segment, boolean mostLost) {
		private Row marked() {
			return new Row(split, time, delta, segment, true);
		}
	}

	/** Where the run lost the most time against the best, and how much: how far the delta grew at that split. */
	public record Loss(Split split, long millis) {}

	/** The smallest loss the columns show. */
	private static final long SHOWN_MS = 100;

	public SplitTable {
		rows = List.copyOf(rows);
	}

	public static SplitTable of(Optional<Floor> floor, SplitTimes times, SplitTimes best) {
		List<Row> rows = new ArrayList<>();
		OptionalLong lastTime = OptionalLong.of(0), lastDelta = OptionalLong.of(0); // the start: 0:00 in every run
		long mostLost = 0;
		int mostLostRow = -1;
		for (Split s : Split.all()) {
			if (!s.on(floor)) continue;
			// A part of a floor 1 to 6 fight that has neither a time nor a best: its line was never heard, so no row.
			if (s.bossStep().isPresent() && times.get(s) == SplitTimes.UNKNOWN && best.get(s) == SplitTimes.UNKNOWN) continue;
			OptionalLong time = known(times.get(s));
			OptionalLong delta = minus(time, known(best.get(s)));
			OptionalLong segment = minus(time, lastTime);
			if (segment.isPresent() && segment.getAsLong() < 0) segment = OptionalLong.empty(); // came in out of order
			OptionalLong lost = minus(delta, lastDelta);
			if (segment.isPresent() && lost.isPresent() && lost.getAsLong() >= SHOWN_MS
					&& lost.getAsLong() > mostLost) {
				mostLost = lost.getAsLong();
				mostLostRow = rows.size();
			}
			rows.add(new Row(s, time, delta, segment, false));
			lastTime = time;
			lastDelta = delta;
		}
		if (mostLostRow >= 0) rows.set(mostLostRow, rows.get(mostLostRow).marked());
		return new SplitTable(rows);
	}

	/**
	 * The rows that can have a time by {@code phase}, in order: none before the run starts, while clearing those up to the boss, then
	 * all. End comes earlier if it can say where the run is {@code heading}. A row with a time is always in it, whatever the phase.
	 */
	public List<Row> shown(RunPhase phase, boolean heading) {
		if (phase == RunPhase.BOSS || phase == RunPhase.END) return rows;
		boolean clearing = phase == RunPhase.CLEARING;
		return rows.stream().filter(r -> r.time().isPresent()
				|| clearing && (r.split().compareTo(Split.BOSS) <= 0 || heading && r.split() == Split.END)).toList();
	}

	/** The marked row's loss; empty when nothing was lost or nothing could be compared. */
	public Optional<Loss> loss() {
		OptionalLong before = OptionalLong.of(0);
		for (Row r : rows) {
			if (r.mostLost()) return Optional.of(new Loss(r.split(), minus(r.delta(), before).getAsLong()));
			before = r.delta();
		}
		return Optional.empty();
	}

	private static OptionalLong known(long millis) {
		return millis == SplitTimes.UNKNOWN ? OptionalLong.empty() : OptionalLong.of(millis);
	}

	private static OptionalLong minus(OptionalLong a, OptionalLong b) {
		return a.isPresent() && b.isPresent() ? OptionalLong.of(SplitMillis.minus(a.getAsLong(), b.getAsLong()))
				: OptionalLong.empty();
	}
}
