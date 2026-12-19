package dev.dungeonkit.core.config;

import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.mobs.HighlightStyle;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.theme.ThemeProblem;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Each theme's own defaults (docs/DEFAULTS.md, Competitive column). Cryptlight's are the
 * registered defaults; another theme names only the settings it sets differently, as {@code feature} (its toggle) or
 * {@code feature.option}.
 *
 * <p>Switching theme changes none of them: it only offers them ({@link #offer}), and {@link #apply} takes them when the player
 * asks. A setting is taken only while it holds what some theme gives it by default: a value the player chose that no theme has
 * as its default (Terminal helper marking 2 panes) is theirs and stays. Two values both themes use can't be told apart from the
 * player's own choice; the offer names each change, so nothing happens unseen.
 */
public final class ThemeDefaults {
	private ThemeDefaults() {}

	/** What a theme sets differently from Cryptlight. Values are as the setting stores them (Boolean, Integer, enum). */
	static final Map<HudTheme, Map<String, Object>> OVERRIDES = Map.of(
			HudTheme.CRYPTLIGHT, Map.of(),
			// Vigil takes Cryptlight's: its quiet is in how it draws, not in fewer things (docs/DESIGN.md "Themes", Vigil).
			// Orbit is Cryptlight's structure in another material (docs/DESIGN.md "Orbit, the space theme"): nothing of its own.
			HudTheme.ORBIT, Map.of(),
			HudTheme.VIGIL, Map.of(),
			HudTheme.COMPETITIVE, ordered(
					"teammates.back_toast", false,
					"creeper_beams.pair_lines", false,
					"starred_mobs.panel", false,
					"starred_mobs.highlight_style", HighlightStyle.BOX,
					"terminal_helper.panes_ahead", 1,
					"terminal_progress.names", false,
					"screens.wordmark", false));

	/**
	 * One setting the theme would change.
	 *
	 * @param key   {@code feature} or {@code feature.option}
	 * @param label what the player calls it: "Starred mobs: Mobs panel"
	 * @param from  the value now, as {@code /dk set} shows it
	 * @param to    the theme's default, the same way
	 */
	public record Change(String key, String label, String from, String to) {}

	/** What {@code theme} sets differently from Cryptlight, in a fixed order: the {@code defaults} of its theme spec. */
	public static Map<String, Object> overrides(HudTheme theme) {
		return OVERRIDES.get(theme);
	}

	/** The keys {@code theme} sets differently from Cryptlight, in a fixed order. */
	public static List<String> keys(HudTheme theme) {
		return List.copyOf(OVERRIDES.get(theme).keySet());
	}

	/** {@code theme}'s default for {@code key}: its own, else the registered one. Empty for a setting not registered. */
	public static Optional<Object> defaultOf(Config config, HudTheme theme, String key) {
		return defaultOf(config, BuiltinThemes.of(theme), key);
	}

	/** {@code theme}'s default for {@code key} (a pack's too): its own as checked ({@link #check}), else the registered one. */
	public static Optional<Object> defaultOf(Config config, ThemeSpec theme, String key) {
		return defaultIn(config, check(config, theme).kept(), key);
	}

	private static Optional<Object> defaultIn(Config config, Map<String, Object> own, String key) {
		Object value = own.get(key);
		if (value != null) return Optional.of(value);
		return setting(config, key).map(Setting::registered);
	}

	/** What {@link #apply} would change for {@code theme} now; empty when nothing would. */
	public static List<Change> offer(Config config, HudTheme theme) {
		return offer(config, BuiltinThemes.of(theme));
	}

	/**
	 * What {@link #apply} would change for {@code theme} (a built-in or a pack) now; empty when nothing would. A setting counts
	 * as "some theme's default" when a built-in or {@code theme} itself has it as its default.
	 */
	public static List<Change> offer(Config config, ThemeSpec theme) {
		Map<String, Object> own = check(config, theme).kept();
		List<Change> out = new ArrayList<>();
		for (String key : allKeys(own)) {
			Optional<Setting> found = setting(config, key);
			if (found.isEmpty()) continue;
			Setting s = found.get();
			Object target = defaultIn(config, own, key).orElseThrow();
			Object now = s.value();
			if (now.equals(target) || !someThemesDefault(config, own, key, now)) continue;
			out.add(new Change(key, s.label(), s.format(now), s.format(target)));
		}
		return List.copyOf(out);
	}

	/** Takes {@code theme}'s defaults for what {@link #offer} names, with one save; returns those changes. */
	public static List<Change> apply(Config config, HudTheme theme) {
		return apply(config, BuiltinThemes.of(theme));
	}

	/** Takes {@code theme}'s defaults (a pack's too) for what {@link #offer} names, with one save; returns those changes. */
	public static List<Change> apply(Config config, ThemeSpec theme) {
		Map<String, Object> own = check(config, theme).kept();
		List<Change> changes = offer(config, theme);
		config.beginBatch();
		try {
			for (Change c : changes) setting(config, c.key()).orElseThrow().set(defaultIn(config, own, c.key()).orElseThrow());
		} finally {
			config.endBatch();
		}
		return changes;
	}

	/**
	 * {@code theme}'s own defaults checked against the settings that are registered (docs/DESIGN.md "Theme packs", {@code defaults}):
	 * each kept as the value the setting stores (a toggle's Boolean, a number in its range, a choice's enum, a colour's ARGB),
	 * or left out with a problem when no such setting exists or the value doesn't fit it. Built-ins come out unchanged.
	 */
	public static ThemeRegistry.CheckedDefaults check(Config config, ThemeSpec theme) {
		if (theme.builtIn()) return new ThemeRegistry.CheckedDefaults(theme.defaults(), List.of());
		Map<String, Object> kept = new LinkedHashMap<>();
		List<ThemeProblem> problems = new ArrayList<>();
		theme.defaults().forEach((key, raw) -> {
			String where = "defaults." + key;
			Optional<Setting> found = setting(config, key);
			if (found.isEmpty()) {
				problems.add(new ThemeProblem(theme.id(), where, "isn't a setting (as /dk set names it); left out"));
				return;
			}
			Object value = found.get().accept(raw);
			if (value == null) {
				problems.add(new ThemeProblem(theme.id(), where, "\"" + raw + "\" doesn't fit it (" + found.get().expects()
						+ "); left out"));
				return;
			}
			kept.put(key, value);
		});
		return new ThemeRegistry.CheckedDefaults(kept, problems);
	}

	private static boolean someThemesDefault(Config config, Map<String, Object> own, String key, Object value) {
		if (value.equals(defaultIn(config, own, key).orElse(null))) return true;
		for (HudTheme t : HudTheme.values()) {
			if (value.equals(defaultIn(config, OVERRIDES.get(t), key).orElse(null))) return true;
		}
		return false;
	}

	/** Every key some built-in or {@code own} overrides, each once, in theme then table order. */
	private static List<String> allKeys(Map<String, Object> own) {
		List<String> out = new ArrayList<>();
		for (HudTheme t : HudTheme.values()) {
			for (String k : OVERRIDES.get(t).keySet()) if (!out.contains(k)) out.add(k);
		}
		for (String k : own.keySet()) if (!out.contains(k)) out.add(k);
		return out;
	}

	/** A feature's toggle or one of its options, read and written alike. */
	private interface Setting {
		Object value();

		Object registered();

		void set(Object value);

		String label();

		String format(Object value);

		/** {@code raw} (as a theme file writes it) as this setting stores it, or {@code null} when it doesn't fit. */
		Object accept(Object raw);

		/** What {@link #accept} takes, for a problem's text. */
		String expects();
	}

	private static Optional<Setting> setting(Config config, String key) {
		int dot = key.indexOf('.');
		Optional<FeatureSettings> feature = config.feature(dot < 0 ? key : key.substring(0, dot));
		if (feature.isEmpty()) return Optional.empty();
		FeatureSettings f = feature.get();
		if (dot < 0) {
			return Optional.of(new Setting() {
				public Object value() {
					return f.enabled();
				}

				public Object registered() {
					return f.spec().enabledByDefault();
				}

				public void set(Object value) {
					f.setEnabled((Boolean) value);
				}

				public String label() {
					return f.spec().name();
				}

				public String format(Object value) {
					return (Boolean) value ? "on" : "off";
				}

				public Object accept(Object raw) {
					return raw instanceof Boolean b ? b : null;
				}

				public String expects() {
					return "true or false";
				}
			});
		}
		String option = key.substring(dot + 1);
		if (!f.options().has(option)) return Optional.empty();
		OptionSpec<?> spec = f.options().specOf(option);
		return Optional.of(new Setting() {
			public Object value() {
				return f.options().get(option);
			}

			public Object registered() {
				return spec.defaultValue();
			}

			public void set(Object value) {
				f.options().set(option, value);
			}

			public String label() {
				return f.spec().name() + ": " + spec.name();
			}

			public String format(Object value) {
				return formatUnchecked(spec, value) + spec.unit();
			}

			public Object accept(Object raw) {
				return acceptFor(spec, raw);
			}

			public String expects() {
				return switch (spec) {
					case OptionSpec.BoolOption b -> "true or false";
					case OptionSpec.IntOption i -> "a whole number from " + i.min() + " to " + i.max();
					case OptionSpec.EnumOption<?> e -> "one of " + java.util.Arrays.stream(e.type().getEnumConstants())
							.map(c -> c.name().toLowerCase(java.util.Locale.ROOT)).collect(java.util.stream.Collectors.joining(", "));
					case OptionSpec.ColourOption c -> "a colour, #RRGGBB or #AARRGGBB";
					case OptionSpec.ThemeOption t -> "nothing: a theme can't choose the theme";
				};
			}
		});
	}

	/** {@code raw} as {@code spec} stores it, or {@code null}: never clamped or swapped for the default, so a typo is a problem. */
	private static Object acceptFor(OptionSpec<?> spec, Object raw) {
		return switch (spec) {
			case OptionSpec.BoolOption b -> raw instanceof Boolean v ? v : null;
			case OptionSpec.IntOption i -> raw instanceof Integer v && v >= i.min() && v <= i.max() ? v : null;
			case OptionSpec.EnumOption<?> e -> {
				if (e.type().isInstance(raw)) yield raw;
				if (!(raw instanceof String s)) yield null;
				for (Enum<?> c : e.type().getEnumConstants()) {
					if (c.name().equalsIgnoreCase(s.strip())) yield c;
				}
				yield null;
			}
			case OptionSpec.ColourOption c -> raw instanceof Integer v ? v
					: raw instanceof String s ? dev.dungeonkit.core.text.HexColour.parse(s) : null;
			case OptionSpec.ThemeOption t -> null;
		};
	}

	@SuppressWarnings("unchecked")
	private static <T> String formatUnchecked(OptionSpec<T> spec, Object value) {
		return spec.format((T) value);
	}

	/** A map that keeps the order its pairs are written in. */
	private static Map<String, Object> ordered(Object... pairs) {
		Map<String, Object> out = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2) out.put((String) pairs[i], pairs[i + 1]);
		return java.util.Collections.unmodifiableMap(out);
	}
}
