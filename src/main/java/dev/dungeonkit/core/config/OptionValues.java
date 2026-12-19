package dev.dungeonkit.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Current values for a fixed list of {@link OptionSpec}s. Every stored value is always valid (coerced on the way in). */
public final class OptionValues {
	private final Map<String, OptionSpec<?>> specs = new LinkedHashMap<>();
	private final List<OptionSpec<?>> specList;
	private final Map<String, Object> values = new LinkedHashMap<>();
	private final Runnable onChange;

	OptionValues(List<OptionSpec<?>> specs, Runnable onChange) {
		for (OptionSpec<?> spec : specs) {
			if (this.specs.putIfAbsent(spec.key(), spec) != null) {
				throw new IllegalArgumentException("Duplicate option key: " + spec.key());
			}
			values.put(spec.key(), spec.defaultValue());
		}
		this.specList = List.copyOf(specs);
		this.onChange = onChange;
	}

	public List<OptionSpec<?>> specs() {
		return specList;
	}

	/** An option is registered under {@code key}. */
	public boolean has(String key) {
		return specs.containsKey(key);
	}

	public Object get(String key) {
		spec(key);
		return values.get(key);
	}

	public boolean bool(String key) {
		return (Boolean) typed(key, OptionSpec.BoolOption.class);
	}

	/** Value of a range or colour option. */
	public int integer(String key) {
		Object v = get(key);
		if (!(v instanceof Integer i)) throw new IllegalArgumentException("Not an int option: " + key);
		return i;
	}

	/** The id of the chosen theme ({@link OptionSpec.ThemeOption}). */
	public String themeId(String key) {
		return (String) typed(key, OptionSpec.ThemeOption.class);
	}

	public <E extends Enum<E>> E choice(String key, Class<E> type) {
		return type.cast(typed(key, OptionSpec.EnumOption.class));
	}

	/** Sets an option; the value is coerced (clamped, or reset to default if unreadable). Returns the stored value. */
	public Object set(String key, Object raw) {
		Object coerced = spec(key).coerce(raw);
		Object old = values.put(key, coerced);
		if (!coerced.equals(old)) onChange.run();
		return coerced;
	}

	/** The spec registered under {@code key}. */
	public OptionSpec<?> specOf(String key) {
		return spec(key);
	}

	/** True when the option holds its default value. */
	public boolean isDefault(String key) {
		return spec(key).defaultValue().equals(values.get(key));
	}

	/** One option back to its default (notifies if it changed). */
	public void reset(String key) {
		set(key, spec(key).defaultValue());
	}

	/** Every option back to its default; the change listener fires once if anything changed. */
	public void reset() {
		if (resetSilently()) onChange.run();
	}

	/** True when every option holds its default value. */
	public boolean allDefault() {
		for (String key : specs.keySet()) {
			if (!isDefault(key)) return false;
		}
		return true;
	}

	/** Display form of an option's current value. */
	public String format(String key) {
		return formatUnchecked(spec(key), values.get(key));
	}

	@SuppressWarnings("unchecked")
	private static <T> String formatUnchecked(OptionSpec<T> spec, Object value) {
		return spec.format((T) value);
	}

	/** Back to defaults. Returns true if anything changed (the change listener fires once). */
	boolean resetSilently() {
		boolean changed = false;
		for (OptionSpec<?> spec : specs.values()) {
			Object old = values.put(spec.key(), spec.defaultValue());
			changed |= !spec.defaultValue().equals(old);
		}
		return changed;
	}

	/** Loads known keys from {@code json}; unknown keys are ignored, missing ones keep their current value. */
	void readSilently(JsonObject json) {
		for (OptionSpec<?> spec : specs.values()) {
			if (json.has(spec.key())) values.put(spec.key(), spec.fromJson(json.get(spec.key())));
		}
	}

	JsonObject toJson() {
		JsonObject out = new JsonObject();
		for (OptionSpec<?> spec : specs.values()) out.add(spec.key(), toJsonUnchecked(spec, values.get(spec.key())));
		return out;
	}

	@SuppressWarnings("unchecked")
	private static <T> JsonElement toJsonUnchecked(OptionSpec<T> spec, Object value) {
		return spec.toJson((T) value);
	}

	private OptionSpec<?> spec(String key) {
		OptionSpec<?> spec = specs.get(key);
		if (spec == null) throw new IllegalArgumentException("Unknown option: " + key);
		return spec;
	}

	private Object typed(String key, Class<?> specType) {
		OptionSpec<?> spec = spec(key);
		if (!specType.isInstance(spec)) throw new IllegalArgumentException("Wrong option type for " + key);
		return values.get(key);
	}
}
