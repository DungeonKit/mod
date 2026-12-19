package dev.dungeonkit.core.terminal.practice;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.dungeonkit.core.terminal.TerminalKind;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalLong;

/**
 * The best practice time per terminal kind, in milliseconds ({@code config/dungeonkit-practice.json}, in the style of the
 * split bests: {@code {"version": 1, "bests": {"order": 4210}}}, keyed by {@link Practice#word}).
 */
public final class PracticeBests {
	static final int VERSION = 1;
	private final Map<TerminalKind, Long> bests = new EnumMap<>(TerminalKind.class);

	public OptionalLong best(TerminalKind kind) {
		Long ms = bests.get(kind);
		return ms == null ? OptionalLong.empty() : OptionalLong.of(ms);
	}

	/**
	 * A solved terminal's time. Returns whether it beat the best (the first time on a kind does); a time of 0 or less is no
	 * time and is not kept.
	 */
	public boolean record(TerminalKind kind, long ms) {
		if (ms <= 0) return false;
		Long old = bests.get(kind);
		if (old != null && old <= ms) return false;
		bests.put(kind, ms);
		return true;
	}

	public JsonObject toJson() {
		JsonObject times = new JsonObject();
		bests.forEach((kind, ms) -> times.addProperty(Practice.word(kind), ms));
		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.add("bests", times);
		return root;
	}

	/** Reads bests, skipping anything malformed. Never throws. */
	public static PracticeBests fromJson(JsonElement root) {
		PracticeBests out = new PracticeBests();
		if (root == null || !root.isJsonObject()) return out;
		JsonElement times = root.getAsJsonObject().get("bests");
		if (times == null || !times.isJsonObject()) return out;
		for (Map.Entry<String, JsonElement> e : times.getAsJsonObject().entrySet()) {
			Practice.kind(e.getKey()).ifPresent(kind -> {
				try {
					long ms = e.getValue().getAsLong();
					if (ms > 0) out.bests.put(kind, ms);
				} catch (RuntimeException ignored) {
					// Not a number: that kind has no best.
				}
			});
		}
		return out;
	}
}
