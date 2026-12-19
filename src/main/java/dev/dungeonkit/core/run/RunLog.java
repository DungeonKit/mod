package dev.dungeonkit.core.run;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitMillis;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * The last {@link #KEEP} finished runs of each floor, for {@code /dk runs}. Each keeps its split times from the start,
 * so later features ("your slowest part") have them. Kept in {@code dungeonkit-runs.json}; what this version doesn't
 * know of the file (a newer version's keys, a floor it can't read) is written back unchanged. Client thread only.
 */
public final class RunLog {
	public static final int KEEP = 50;
	static final int VERSION = 1;
	private static final String FLOORS = "floors";

	/**
	 * One saved run. Unknown values are empty, never 0.
	 *
	 * @param date  when its score screen came, in milliseconds since 1970
	 * @param time  as {@link FinishedRun#time()}
	 * @param whole the run was seen from its start; otherwise the counts may be short
	 */
	public record Entry(long date, boolean won, OptionalLong time, OptionalInt score, Optional<String> rank,
			OptionalInt secrets, OptionalInt crypts, OptionalInt deaths, boolean whole, SplitTimes splits) {

		public static Entry of(FinishedRun r, long date) {
			return new Entry(date, r.won(), r.time(), r.score(), r.rank(), r.secrets(), r.crypts(), r.deaths(), r.whole(),
					r.splits());
		}

		/** Won with a known time: the runs that count for best and median. */
		boolean timedWin() {
			return won && time.isPresent();
		}
	}

	/** Oldest first, per floor code. */
	private final Map<String, List<Entry>> byFloor = new LinkedHashMap<>();
	/** Top-level keys and floors this version couldn't read, written back as they came. */
	private final JsonObject unknown = new JsonObject();
	private final JsonObject unknownFloors = new JsonObject();

	/**
	 * Saves a run that ended. {@code again} means the same run as the last one recorded, with something new: it replaces
	 * that entry and keeps its date. A run on an unknown floor isn't saved.
	 *
	 * @return whether anything changed, so whether the file needs writing
	 */
	public boolean record(FinishedRun run, long date, boolean again) {
		if (run.floor().isEmpty()) return false;
		List<Entry> runs = byFloor.computeIfAbsent(run.floor().get().code(), k -> new ArrayList<>());
		if (again && !runs.isEmpty()) {
			Entry next = Entry.of(run, runs.getLast().date());
			if (next.equals(runs.getLast())) return false;
			runs.set(runs.size() - 1, next);
			return true;
		}
		runs.add(Entry.of(run, date));
		while (runs.size() > KEEP) runs.removeFirst();
		return true;
	}

	/** Floors with saved runs, in the game's order (F before M, by number). */
	public List<Floor> floors() {
		return byFloor.entrySet().stream().filter(e -> !e.getValue().isEmpty())
				.map(e -> Floor.parse(e.getKey()).orElseThrow())
				.sorted(Comparator.comparing(Floor::master).thenComparingInt(Floor::number)).toList();
	}

	/** The floor's saved runs, newest first. */
	public List<Entry> runs(Floor floor) {
		List<Entry> runs = new ArrayList<>(byFloor.getOrDefault(floor.code(), List.of()));
		return runs.reversed();
	}

	/** How many saved runs on the floor were won with a known time. */
	public int timedWins(Floor floor) {
		return (int) byFloor.getOrDefault(floor.code(), List.of()).stream().filter(Entry::timedWin).count();
	}

	/** The fastest won run among the saved ones. */
	public OptionalLong best(Floor floor) {
		return byFloor.getOrDefault(floor.code(), List.of()).stream().filter(Entry::timedWin)
				.mapToLong(e -> e.time().getAsLong()).min();
	}

	/**
	 * The middle time of the saved won runs; between two, their mean. That is kept whole when both are, as a whole time
	 * means "known to the second" ({@link SplitMillis}).
	 */
	public OptionalLong median(Floor floor) {
		long[] t = byFloor.getOrDefault(floor.code(), List.of()).stream().filter(Entry::timedWin)
				.mapToLong(e -> e.time().getAsLong()).sorted().toArray();
		if (t.length == 0) return OptionalLong.empty();
		if (t.length % 2 == 1) return OptionalLong.of(t[t.length / 2]);
		long a = t[t.length / 2 - 1];
		long b = t[t.length / 2];
		long mean = a + (b - a) / 2;
		if (a % 1000 == 0 && b % 1000 == 0) mean = (a / 1000 + (b / 1000 - a / 1000 + 1) / 2) * 1000;
		return OptionalLong.of(mean);
	}

	public JsonObject toJson() {
		JsonObject root = unknown.deepCopy();
		root.addProperty("version", VERSION);
		JsonObject floors = unknownFloors.deepCopy();
		byFloor.forEach((code, runs) -> {
			JsonArray a = new JsonArray();
			for (Entry e : runs) a.add(toJson(e));
			if (!runs.isEmpty()) floors.add(code, a);
		});
		root.add(FLOORS, floors);
		return root;
	}

	private static JsonObject toJson(Entry e) {
		JsonObject o = new JsonObject();
		o.addProperty("date", e.date());
		o.addProperty("won", e.won());
		e.time().ifPresent(t -> o.addProperty("time", t));
		e.score().ifPresent(n -> o.addProperty("score", n));
		e.rank().ifPresent(r -> o.addProperty("rank", r));
		e.secrets().ifPresent(n -> o.addProperty("secrets", n));
		e.crypts().ifPresent(n -> o.addProperty("crypts", n));
		e.deaths().ifPresent(n -> o.addProperty("deaths", n));
		o.addProperty("whole", e.whole());
		JsonObject splits = new JsonObject();
		for (Split s : Split.values()) if (e.splits().known(s)) splits.addProperty(s.key(), e.splits().get(s));
		if (!splits.isEmpty()) o.add("splits", splits);
		return o;
	}

	/** Reads a log, skipping runs it can't make sense of. Never throws. */
	public static RunLog fromJson(JsonElement root) {
		RunLog log = new RunLog();
		if (root == null || !root.isJsonObject()) return log;
		for (Map.Entry<String, JsonElement> k : root.getAsJsonObject().entrySet()) {
			if (!k.getKey().equals("version") && !k.getKey().equals(FLOORS)) log.unknown.add(k.getKey(), k.getValue());
		}
		JsonElement floors = root.getAsJsonObject().get(FLOORS);
		if (floors == null || !floors.isJsonObject()) return log;
		for (Map.Entry<String, JsonElement> f : floors.getAsJsonObject().entrySet()) {
			Optional<Floor> floor = Floor.parse(f.getKey());
			if (floor.isEmpty() || !floor.get().code().equals(f.getKey()) || !f.getValue().isJsonArray()) {
				log.unknownFloors.add(f.getKey(), f.getValue());
				continue;
			}
			List<Entry> runs = new ArrayList<>();
			for (JsonElement e : f.getValue().getAsJsonArray()) entry(floor, e).ifPresent(runs::add);
			runs.sort(Comparator.comparingLong(Entry::date));
			while (runs.size() > KEEP) runs.removeFirst();
			if (!runs.isEmpty()) log.byFloor.put(f.getKey(), runs);
		}
		return log;
	}

	private static Optional<Entry> entry(Optional<Floor> floor, JsonElement json) {
		if (json == null || !json.isJsonObject()) return Optional.empty();
		JsonObject o = json.getAsJsonObject();
		OptionalLong date = number(o.get("date"));
		if (date.isEmpty() || !(o.get("won") instanceof JsonPrimitive won) || !won.isBoolean()) return Optional.empty();
		SplitTimes splits = SplitTimes.NONE;
		if (o.get("splits") instanceof JsonObject s) {
			for (Map.Entry<String, JsonElement> e : s.entrySet()) {
				Split split = Split.byKey(e.getKey());
				OptionalLong t = number(e.getValue());
				if (split != null && split.on(floor) && t.isPresent() && t.getAsLong() > 0) {
					splits = splits.with(split, t.getAsLong());
				}
			}
		}
		OptionalLong time = number(o.get("time"));
		return Optional.of(new Entry(date.getAsLong(), won.getAsBoolean(),
				time.isPresent() && time.getAsLong() > 0 ? time : OptionalLong.empty(), count(o.get("score")),
				o.get("rank") instanceof JsonPrimitive r && r.isString() && !r.getAsString().isBlank()
						? Optional.of(r.getAsString()) : Optional.empty(),
				count(o.get("secrets")), count(o.get("crypts")), count(o.get("deaths")),
				o.get("whole") instanceof JsonPrimitive w && w.isBoolean() && w.getAsBoolean(), splits));
	}

	/** A whole number of at least 0, or empty. */
	private static OptionalLong number(JsonElement e) {
		if (!(e instanceof JsonPrimitive p) || !p.isNumber()) return OptionalLong.empty();
		double d = p.getAsDouble();
		if (!(d >= 0) || d > Long.MAX_VALUE / 2.0 || d != Math.floor(d)) return OptionalLong.empty();
		return OptionalLong.of((long) d);
	}

	private static OptionalInt count(JsonElement e) {
		OptionalLong n = number(e);
		return n.isPresent() && n.getAsLong() <= Integer.MAX_VALUE ? OptionalInt.of((int) n.getAsLong())
				: OptionalInt.empty();
	}
}
