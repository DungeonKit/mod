package dev.dungeonkit.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * One typed, named setting with a default. {@link #coerce} turns any stored value (from JSON or code) into a valid one:
 * the right type, inside its range, or the default when it can't be read.
 */
public sealed interface OptionSpec<T> {
	String key();

	String name();

	String description();

	T defaultValue();

	/** A valid value for {@code raw}: clamped into range, or the default if {@code raw} is the wrong shape. */
	T coerce(Object raw);

	/** Reads a JSON value; anything unreadable becomes the default. */
	T fromJson(JsonElement json);

	JsonElement toJson(T value);

	/** Short display form for chat lists ("on", "75", "Compact", "#5EEAD4"), without the unit. */
	String format(T value);

	/** Unit shown after the value in {@code text.muted} ("%", "s"), or "" (docs/DESIGN.md "Type and spacing"). */
	default String unit() {
		return "";
	}

	static BoolOption bool(String key, String name, String description, boolean defaultValue) {
		return new BoolOption(key, name, description, defaultValue);
	}

	static IntOption range(String key, String name, String description, int defaultValue, int min, int max) {
		return new IntOption(key, name, description, defaultValue, min, max, "");
	}

	/** Like {@link #range} with a unit shown after the value. */
	static IntOption range(String key, String name, String description, int defaultValue, int min, int max, String unit) {
		return new IntOption(key, name, description, defaultValue, min, max, unit);
	}

	static <E extends Enum<E>> EnumOption<E> choice(String key, String name, String description, E defaultValue) {
		return new EnumOption<>(key, name, description, defaultValue);
	}

	static ThemeOption theme(String key, String name, String description, String defaultId) {
		return new ThemeOption(key, name, description, defaultId);
	}

	static ColourOption colour(String key, String name, String description, int defaultArgb) {
		return new ColourOption(key, name, description, defaultArgb);
	}

	private static void requireKey(String key) {
		if (key == null || !key.matches("[a-zA-Z][a-zA-Z0-9_]*")) {
			throw new IllegalArgumentException("Option key must be an identifier: " + key);
		}
	}

	record BoolOption(String key, String name, String description, Boolean defaultValue) implements OptionSpec<Boolean> {
		public BoolOption {
			requireKey(key);
			Objects.requireNonNull(defaultValue);
		}

		@Override
		public Boolean coerce(Object raw) {
			return raw instanceof Boolean b ? b : defaultValue;
		}

		@Override
		public Boolean fromJson(JsonElement json) {
			if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) return json.getAsBoolean();
			return defaultValue;
		}

		@Override
		public JsonElement toJson(Boolean value) {
			return new JsonPrimitive(value);
		}

		@Override
		public String format(Boolean value) {
			return value ? "on" : "off";
		}
	}

	record IntOption(String key, String name, String description, Integer defaultValue, int min, int max, String unit)
			implements OptionSpec<Integer> {
		public IntOption {
			requireKey(key);
			unit = unit == null ? "" : unit;
			if (min > max) throw new IllegalArgumentException("min > max for " + key);
			if (defaultValue < min || defaultValue > max) {
				throw new IllegalArgumentException("Default out of range for " + key);
			}
		}

		@Override
		public Integer coerce(Object raw) {
			if (raw instanceof Number n) {
				double d = n.doubleValue();
				if (Double.isNaN(d)) return defaultValue;
				return (int) Math.max(min, Math.min(max, Math.round(d)));
			}
			return defaultValue;
		}

		@Override
		public Integer fromJson(JsonElement json) {
			if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
				return coerce(json.getAsDouble());
			}
			return defaultValue;
		}

		@Override
		public JsonElement toJson(Integer value) {
			return new JsonPrimitive(value);
		}

		@Override
		public String format(Integer value) {
			return Integer.toString(value);
		}
	}

	record EnumOption<E extends Enum<E>>(String key, String name, String description, E defaultValue)
			implements OptionSpec<E> {
		public EnumOption {
			requireKey(key);
			Objects.requireNonNull(defaultValue);
		}

		public Class<E> type() {
			return defaultValue.getDeclaringClass();
		}

		@Override
		public E coerce(Object raw) {
			if (type().isInstance(raw)) return type().cast(raw);
			if (raw instanceof String s) {
				for (E e : type().getEnumConstants()) {
					if (e.name().equalsIgnoreCase(s.trim())) return e;
				}
			}
			return defaultValue;
		}

		@Override
		public E fromJson(JsonElement json) {
			if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
				return coerce(json.getAsString());
			}
			return defaultValue;
		}

		@Override
		public JsonElement toJson(E value) {
			return new JsonPrimitive(value.name());
		}

		@Override
		public String format(E value) {
			String lower = value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
			return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
		}
	}

	/** ARGB colour, stored as {@code "#AARRGGBB"}; {@code "#RRGGBB"} is read as opaque. */
	record ColourOption(String key, String name, String description, Integer defaultValue) implements OptionSpec<Integer> {
		public ColourOption {
			requireKey(key);
			Objects.requireNonNull(defaultValue);
		}

		@Override
		public Integer coerce(Object raw) {
			if (raw instanceof Integer i) return i;
			if (raw instanceof String s) {
				Integer parsed = parseHex(s);
				if (parsed != null) return parsed;
			}
			return defaultValue;
		}

		@Override
		public Integer fromJson(JsonElement json) {
			if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
				return coerce(json.getAsString());
			}
			return defaultValue;
		}

		@Override
		public JsonElement toJson(Integer value) {
			return new JsonPrimitive(format(value));
		}

		@Override
		public String format(Integer value) {
			return String.format(Locale.ROOT, "#%08X", value);
		}

		static Integer parseHex(String s) {
			return dev.dungeonkit.core.text.HexColour.parse(s);
		}
	}

	/**
	 * The theme, saved as its id ({@code "cryptlight"}, a pack's {@code "ember"}; docs/DESIGN.md "Theme packs"). Reads the old enum
	 * names ({@code "CRYPTLIGHT"}) as the same theme. An id that isn't installed is kept as written as long as it could be a
	 * pack's, so a pack that is missing for a while comes back; anything else is the default. What is installed is asked of
	 * {@link ThemeRegistry#installed()}.
	 */
	record ThemeOption(String key, String name, String description, String defaultValue) implements OptionSpec<String> {
		public ThemeOption {
			requireKey(key);
			if (!ThemeFile.isId(defaultValue)) throw new IllegalArgumentException("Not a theme id: " + defaultValue);
		}

		@Override
		public String coerce(Object raw) {
			if (raw instanceof HudTheme t) return t.name().toLowerCase(Locale.ROOT);
			if (raw instanceof String s) {
				String id = s.strip().toLowerCase(Locale.ROOT);
				if (ThemeFile.isId(id)) return id;
			}
			return defaultValue;
		}

		@Override
		public String fromJson(JsonElement json) {
			if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
				return coerce(json.getAsString());
			}
			return defaultValue;
		}

		@Override
		public JsonElement toJson(String value) {
			return new JsonPrimitive(value);
		}

		/** The theme's name ("Cryptlight"), or the id of one that isn't installed. */
		@Override
		public String format(String value) {
			return ThemeRegistry.installed().find(value).map(ThemeSpec::name).orElse(value);
		}

		/** The installed themes' ids, in the picker's order. */
		public List<String> ids() {
			return ThemeRegistry.installed().ids();
		}
	}
}
