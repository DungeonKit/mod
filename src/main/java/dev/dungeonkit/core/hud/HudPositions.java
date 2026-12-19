package dev.dungeonkit.core.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Saved HUD element positions, keyed by element id. Only moved elements are stored; anything absent uses its default.
 * Entries for elements that aren't registered (a feature removed, or not loaded yet) are kept untouched so they survive
 * a save. Stored in the config file under {@code "hud"}:
 * <pre>{"run_overview": {"anchor": "TOP_RIGHT", "x": 4, "y": 4, "scale": 1.0, "small": true}}</pre>
 * {@code "small"} is written only when true.
 * A malformed entry is dropped (the element falls back to its default), never thrown.
 */
public final class HudPositions {
	static final String ANCHOR = "anchor";
	static final String X = "x";
	static final String Y = "y";
	static final String SCALE = "scale";
	static final String SMALL = "small";
	/** Offsets further than this from their anchor are nonsense (hand-edited file); clamp them. */
	static final int MAX_OFFSET = 100_000;

	private final Map<String, HudPosition> saved = new LinkedHashMap<>();
	private final Runnable onChange;

	public HudPositions(Runnable onChange) {
		this.onChange = onChange;
	}

	/** The saved position, or empty when the element is at its default. */
	public Optional<HudPosition> get(String id) {
		return Optional.ofNullable(saved.get(id));
	}

	/** The saved position, or {@code fallback} (the element's default). */
	public HudPosition getOr(String id, HudPosition fallback) {
		HudPosition p = saved.get(id);
		return p != null ? p : fallback;
	}

	/** Everything saved, in insertion order. */
	public Map<String, HudPosition> all() {
		return Collections.unmodifiableMap(saved);
	}

	/**
	 * Applies an editor session in one go: each id maps to its new position, or to {@code null} to go back to the
	 * default. Ids not in {@code changes} are untouched. Listeners fire once, and only if something changed.
	 */
	public void apply(Map<String, HudPosition> changes) {
		boolean changed = false;
		for (Map.Entry<String, HudPosition> e : changes.entrySet()) {
			HudPosition old = e.getValue() == null ? saved.remove(e.getKey()) : saved.put(e.getKey(), e.getValue());
			changed |= !Objects.equals(old, e.getValue());
		}
		if (changed) onChange.run();
	}

	/** Every element back to its default. */
	public void resetAll() {
		if (saved.isEmpty()) return;
		saved.clear();
		onChange.run();
	}

	/** Replaces everything from the file's {@code "hud"} object ({@code null} or not an object = nothing saved). */
	public void readSilently(JsonElement json) {
		saved.clear();
		if (json == null || !json.isJsonObject()) return;
		for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
			HudPosition p = parse(e.getValue());
			if (p != null) saved.put(e.getKey(), p);
		}
	}

	public JsonObject toJson() {
		JsonObject out = new JsonObject();
		for (Map.Entry<String, HudPosition> e : saved.entrySet()) {
			HudPosition p = e.getValue();
			JsonObject o = new JsonObject();
			o.addProperty(ANCHOR, p.anchor().name());
			o.addProperty(X, p.x());
			o.addProperty(Y, p.y());
			o.addProperty(SCALE, p.scale());
			if (p.small()) o.addProperty(SMALL, true);
			out.add(e.getKey(), o);
		}
		return out;
	}

	static HudPosition parse(JsonElement json) {
		if (json == null || !json.isJsonObject()) return null;
		JsonObject o = json.getAsJsonObject();
		HudAnchor anchor = anchor(o.get(ANCHOR));
		Integer x = number(o.get(X));
		Integer y = number(o.get(Y));
		if (anchor == null || x == null || y == null) return null;
		JsonElement s = o.get(SCALE);
		float scale = isNumber(s) ? s.getAsFloat() : HudScale.DEFAULT;
		JsonElement small = o.get(SMALL);
		return new HudPosition(anchor, x, y, scale,
				small instanceof JsonPrimitive b && b.isBoolean() && b.getAsBoolean());
	}

	private static HudAnchor anchor(JsonElement e) {
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
		try {
			return HudAnchor.valueOf(e.getAsString().trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException bad) {
			return null;
		}
	}

	private static Integer number(JsonElement e) {
		if (!isNumber(e)) return null;
		double d = e.getAsDouble();
		if (Double.isNaN(d)) return null;
		return (int) Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, Math.round(d)));
	}

	private static boolean isNumber(JsonElement e) {
		return e instanceof JsonPrimitive p && p.isNumber();
	}
}
