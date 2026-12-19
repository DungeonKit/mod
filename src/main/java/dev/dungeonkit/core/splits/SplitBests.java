package dev.dungeonkit.core.splits;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.dungeonkit.core.model.Floor;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Best times per floor: the fastest time ever seen at each {@link Split} (End is the best full run), and the fastest
 * <em>segment</em> up to each split from the one before it. Both are updated only from won runs whose start was seen: a lost
 * run may have been quick because it left out what a won one needs, and then its segments are nothing to aim for. JSON shape:
 * {@code {"version":1,"floors":{"F7":{"blood_open":61000,"end":312000,"s_plus":250000,"segments":{"blood_open":61000}}}}};
 * files from before segments were kept have none. {@code s_plus} is the earliest run time a won run's score estimate reached S+
 * ({@link SPlusMoment}), kept beside the splits like the segments; {@code s} the same for S. Junk, unknown floors/splits and non-positive times are ignored when reading.
 */
public final class SplitBests {
	static final int VERSION = 1;
	/** Beside the split keys of a floor, so no split may ever be called that. */
	private static final String SEGMENTS = "segments";
	/** Beside the split keys of a floor, as {@link #SEGMENTS}. */
	static final String S_PLUS = "s_plus";
	/** Beside the split keys of a floor, as {@link #SEGMENTS}. */
	static final String S = "s";
	/** Two splits closer than the tenth that is shown happened at one moment: that is no segment. */
	private static final long SHORTEST_SEGMENT_MS = 100;

	/**
	 * All that is kept for one floor: the best time at each split, and of the segment that ends there, and the earliest S+
	 * and S ({@link SplitTimes#UNKNOWN} for none).
	 */
	public record Saved(SplitTimes times, SplitTimes segments, long sPlus, long s) {
		private static final Saved NOTHING = new Saved(SplitTimes.NONE, SplitTimes.NONE);

		public Saved(SplitTimes times, SplitTimes segments) {
			this(times, segments, SplitTimes.UNKNOWN);
		}

		public Saved(SplitTimes times, SplitTimes segments, long sPlus) {
			this(times, segments, sPlus, SplitTimes.UNKNOWN);
		}

		private boolean isEmpty() {
			return times.isEmpty() && segments.isEmpty() && sPlus == SplitTimes.UNKNOWN && s == SplitTimes.UNKNOWN;
		}
	}

	private final Map<String, Saved> byFloor = new TreeMap<>();

	/** Best times for {@code floor} (all unknown if none yet). */
	public SplitTimes of(Floor floor) {
		return saved(floor).times();
	}

	/** Best times and segments for {@code floor} (all unknown if none yet). */
	public Saved saved(Floor floor) {
		return byFloor.getOrDefault(floor.code(), Saved.NOTHING);
	}

	/**
	 * Folds a won run's times and segments in. Returns which splits improved (empty when nothing did); End being among
	 * them means a new best full run. An exact time in the same second as a best known in whole seconds takes its place, so
	 * the next run has a tenth to compare with, but is no improvement: which of the two was faster can't be told.
	 */
	public EnumSet<Split> record(Floor floor, SplitTimes run) {
		return record(floor, run, SplitTimes.UNKNOWN);
	}

	/** {@link #record(Floor, SplitTimes)} with the run time its estimate first reached S+ ({@link SplitTimes#UNKNOWN}: none). */
	public EnumSet<Split> record(Floor floor, SplitTimes run, long sPlus) {
		return record(floor, run, sPlus, SplitTimes.UNKNOWN);
	}

	/** {@link #record(Floor, SplitTimes, long)} with the run time it first reached S too ({@link SplitTimes#UNKNOWN}: none). */
	public EnumSet<Split> record(Floor floor, SplitTimes run, long sPlus, long s) {
		return fold(floor, new Saved(run, segments(floor, run), sPlus, s));
	}

	/** The earliest run time a won run on {@code floor} had S+, or {@link SplitTimes#UNKNOWN}. */
	public long sPlus(Floor floor) {
		return saved(floor).sPlus();
	}

	/** The earliest run time a won run on {@code floor} had S, or {@link SplitTimes#UNKNOWN}. */
	public long s(Floor floor) {
		return saved(floor).s();
	}

	/**
	 * Puts back what {@link #saved} gave, where nothing faster was set since. Not the same as {@link #record}: the best
	 * times can come from different runs, and what lies between two of them is no segment.
	 */
	public void restore(Floor floor, Saved old) {
		fold(floor, old);
	}

	private EnumSet<Split> fold(Floor floor, Saved more) {
		Saved old = saved(floor);
		EnumSet<Split> improved = EnumSet.noneOf(Split.class);
		Saved now = new Saved(faster(old.times(), more.times(), improved),
				faster(old.segments(), more.segments(), EnumSet.noneOf(Split.class)), earlier(old.sPlus(), more.sPlus()), earlier(old.s(), more.s()));
		if (!now.isEmpty()) byFloor.put(floor.code(), now);
		return improved;
	}

	/** The faster of both for each split; adds the ones where {@code more} was faster to {@code improved}. */
	private static SplitTimes faster(SplitTimes old, SplitTimes more, EnumSet<Split> improved) {
		long[] b = old.copy();
		for (Split s : Split.all()) {
			long t = more.get(s);
			if (t <= 0) continue; // unknown, or a 0:00 that can't be a real split
			long best = b[s.ordinal()];
			if (best == SplitTimes.UNKNOWN || SplitMillis.beats(t, best)) {
				b[s.ordinal()] = t;
				improved.add(s);
			} else if (SplitMillis.whole(best) && t / 1000 == best / 1000) {
				b[s.ordinal()] = t;
			}
		}
		return SplitTimes.of(b);
	}

	/** The earlier of two moments, as {@link #faster} for one split. */
	private static long earlier(long old, long more) {
		if (more <= 0) return old;
		if (old == SplitTimes.UNKNOWN || SplitMillis.beats(more, old)) return more;
		return SplitMillis.whole(old) && more / 1000 == old / 1000 ? more : old;
	}

	/** A run's segments as the table shows them: none across a missed split, none that came in out of order. */
	private static SplitTimes segments(Floor floor, SplitTimes run) {
		SplitTimes segments = SplitTimes.NONE;
		for (SplitTable.Row row : SplitTable.of(Optional.of(floor), run, SplitTimes.NONE).rows()) {
			long t = row.segment().orElse(SplitTimes.UNKNOWN);
			if (t >= SHORTEST_SEGMENT_MS) segments = segments.with(row.split(), t);
		}
		return segments;
	}

	/**
	 * The run that the best segments make together, or {@link SplitTimes#UNKNOWN} while a segment of the floor has none. Never
	 * slower than the best run, whose own segments may be missing (a split wasn't seen, or it is from before they were kept).
	 */
	public long possible(Floor floor) {
		long sum = segmentsAfter(null, floor);
		long best = of(floor).get(Split.END);
		return sum != SplitTimes.UNKNOWN && best != SplitTimes.UNKNOWN && SplitMillis.beats(best, sum) ? best : sum;
	}

	/**
	 * The quickest boss fight the best segments make, from entering the boss room to the end, or {@link SplitTimes#UNKNOWN} while
	 * one of them is missing. On floor 7 its phases can come from different runs, so nobody may have been that fast yet. Not End
	 * minus Boss of {@link #of}: the best entry is often from another run than the best End, and that makes the fight too long.
	 */
	public long fight(Floor floor) {
		return Split.BOSS.on(Optional.of(floor)) ? segmentsAfter(Split.BOSS, floor) : SplitTimes.UNKNOWN;
	}

	/**
	 * Where a run is heading that had its last split, {@code since}, at {@code at} ({@code null} and 0: the run's start), if
	 * the rest goes as well as it ever did.
	 */
	public Projection projection(Floor floor, Split since, long at) {
		return Projection.of(saved(floor).segments(), floor, since, at);
	}

	private long segmentsAfter(Split start, Floor floor) {
		return sumAfter(saved(floor).segments(), start, floor);
	}

	/**
	 * The {@code segments} of {@code floor} after {@code start} ({@code null}: the run's start) added up, unknown if one is. A
	 * {@link Split#bossStep() boss part} without a segment is left out: no run had its row ({@link SplitTable#of}), so the segment
	 * after it runs from the row before (bests from before those rows were kept: End's from the entry).
	 */
	static long sumAfter(SplitTimes segments, Split start, Floor floor) {
		Optional<Floor> on = Optional.of(floor);
		long sum = 0;
		for (Split s : Split.all()) {
			if (!s.on(on) || (start != null && s.compareTo(start) <= 0)) continue;
			if (s.bossStep().isPresent() && !segments.known(s)) continue;
			if (!segments.known(s)) return SplitTimes.UNKNOWN;
			sum = SplitMillis.plus(sum, segments.get(s));
		}
		return sum;
	}

	/** Floors with any best: normal ones first, then Master Mode, each in order. */
	public List<Floor> floors() {
		return byFloor.keySet().stream().flatMap(code -> Floor.parse(code).stream()).toList();
	}

	/** Forgets one floor's bests. Returns whether there were any. */
	public boolean clear(Floor floor) {
		return byFloor.remove(floor.code()) != null;
	}

	public JsonObject toJson() {
		JsonObject floors = new JsonObject();
		byFloor.forEach((code, saved) -> {
			JsonObject o = toJson(saved.times());
			if (saved.sPlus() != SplitTimes.UNKNOWN) o.addProperty(S_PLUS, saved.sPlus());
			if (saved.s() != SplitTimes.UNKNOWN) o.addProperty(S, saved.s());
			if (!saved.segments().isEmpty()) o.add(SEGMENTS, toJson(saved.segments()));
			floors.add(code, o);
		});
		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.add("floors", floors);
		return root;
	}

	private static JsonObject toJson(SplitTimes times) {
		JsonObject o = new JsonObject();
		for (Split s : Split.all()) if (times.known(s)) o.addProperty(s.key(), times.get(s));
		return o;
	}

	/** Reads bests, skipping anything malformed. Never throws. */
	public static SplitBests fromJson(JsonElement root) {
		SplitBests bests = new SplitBests();
		if (root == null || !root.isJsonObject()) return bests;
		JsonElement floors = root.getAsJsonObject().get("floors");
		if (floors == null || !floors.isJsonObject()) return bests;
		for (Map.Entry<String, JsonElement> f : floors.getAsJsonObject().entrySet()) {
			Optional<Floor> floor = Floor.parse(f.getKey());
			if (floor.isEmpty() || !f.getValue().isJsonObject()) continue;
			JsonObject o = f.getValue().getAsJsonObject();
			Saved saved = new Saved(times(floor, o), times(floor, o.get(SEGMENTS)), millis(o.get(S_PLUS)),
					millis(o.get(S)));
			if (!saved.isEmpty()) bests.byFloor.put(floor.get().code(), saved);
		}
		return bests;
	}

	private static SplitTimes times(Optional<Floor> floor, JsonElement json) {
		SplitTimes times = SplitTimes.NONE;
		if (json == null || !json.isJsonObject()) return times;
		for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
			Split s = Split.byKey(e.getKey());
			long t = millis(e.getValue());
			if (s != null && s.on(floor) && t > 0) times = times.with(s, t);
		}
		return times;
	}

	private static long millis(JsonElement e) {
		if (!(e instanceof JsonPrimitive p) || !p.isNumber()) return SplitTimes.UNKNOWN;
		double d = p.getAsDouble();
		if (!(d > 0) || d > Long.MAX_VALUE / 2.0) return SplitTimes.UNKNOWN; // also rejects NaN
		return (long) d;
	}
}
