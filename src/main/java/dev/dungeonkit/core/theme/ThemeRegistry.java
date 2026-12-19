package dev.dungeonkit.core.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Every theme that can be picked: the three built-ins first, then the packs that were read ({@link ThemePacks}), in the picker's
 * order (docs/DESIGN.md "Theme packs"). Also what was wrong with each pack, and the packs that were left out. Immutable; a reload makes
 * a new one and {@link #install}s it.
 *
 * <p>An id that isn't here (a pack that was removed or is broken) is drawn as {@link BuiltinThemes#DEFAULT} by {@link #byId};
 * the config keeps the id, so the pack comes back when it is fixed.
 */
public final class ThemeRegistry {
	/** Only the built-ins: what there is before the packs are read, and in tests. */
	public static final ThemeRegistry BUILT_IN = new ThemeRegistry(List.of(), Map.of(), List.of());

	private static volatile ThemeRegistry installed = BUILT_IN;

	private final List<ThemeSpec> themes;
	private final Map<String, ThemeSpec> byId;
	private final Map<String, List<ThemeProblem>> problems;
	private final List<ThemeProblem> leftOut;
	private final Map<String, Set<String>> images;

	/**
	 * @param packs    resolved packs in the order they were found; an id of a built-in or one given twice is skipped
	 * @param problems each pack's problems (its file's and its chain's), by id
	 * @param leftOut  why packs were left out
	 */
	public ThemeRegistry(List<ThemeSpec> packs, Map<String, List<ThemeProblem>> problems, List<ThemeProblem> leftOut) {
		this(packs, problems, leftOut, Map.of());
	}

	/** @param images each pack's pictures that can be used, by id: {@code pack.png} and {@code textures/sigils/<name>.png} */
	public ThemeRegistry(List<ThemeSpec> packs, Map<String, List<ThemeProblem>> problems, List<ThemeProblem> leftOut,
			Map<String, Set<String>> images) {
		Map<String, ThemeSpec> ids = new LinkedHashMap<>();
		for (ThemeSpec t : BuiltinThemes.ALL) ids.put(t.id(), t);
		for (ThemeSpec t : packs) ids.putIfAbsent(t.id(), t);
		this.byId = Collections.unmodifiableMap(ids);
		this.themes = List.copyOf(ids.values());
		Map<String, List<ThemeProblem>> p = new LinkedHashMap<>();
		problems.forEach((k, v) -> {
			if (ids.containsKey(k) && !v.isEmpty()) p.put(k, List.copyOf(v));
		});
		this.problems = Collections.unmodifiableMap(p);
		this.leftOut = List.copyOf(leftOut);
		Map<String, Set<String>> im = new LinkedHashMap<>();
		images.forEach((k, v) -> {
			if (ids.containsKey(k) && !ids.get(k).builtIn() && !v.isEmpty()) im.put(k, Set.copyOf(v));
		});
		this.images = Collections.unmodifiableMap(im);
	}

	/** The registry the game draws from now. */
	public static ThemeRegistry installed() {
		return installed;
	}

	/** Makes {@code registry} the one the game draws from; the look follows on the next frame. */
	public static void install(ThemeRegistry registry) {
		installed = java.util.Objects.requireNonNull(registry);
	}

	/** Every theme, built-ins first, in the picker's order. */
	public List<ThemeSpec> themes() {
		return themes;
	}

	/** Their ids, in the same order: what {@code /dk set theme} offers. */
	public List<String> ids() {
		return List.copyOf(byId.keySet());
	}

	/** The theme with {@code id} (any case), if it is installed. */
	public Optional<ThemeSpec> find(String id) {
		return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id.toLowerCase(Locale.ROOT)));
	}

	/** The theme to draw for {@code id}: the installed one, else {@link BuiltinThemes#DEFAULT}. */
	public ThemeSpec byId(String id) {
		return find(id).orElse(BuiltinThemes.CRYPTLIGHT);
	}

	/** What was wrong with pack {@code id}; it can still be used. Empty for a built-in and a clean pack. */
	public List<ThemeProblem> problems(String id) {
		return problems.getOrDefault(id, List.of());
	}

	/** The pictures of pack {@code id} that can be used, by path in the pack; empty for a built-in. */
	public Set<String> images(String id) {
		return images.getOrDefault(id, Set.of());
	}

	/** Every pack's usable pictures, by id. */
	public Map<String, Set<String>> images() {
		return images;
	}

	/** Pack {@code id} has a {@code pack.png} that can be shown. */
	public boolean hasIcon(String id) {
		return images(id).contains(ThemePacks.PACK_PNG);
	}

	/** The packs that couldn't be used, with why. */
	public List<ThemeProblem> leftOut() {
		return leftOut;
	}

	/** Every problem: the packs' in order, then the left-out ones. For the log. */
	public List<ThemeProblem> allProblems() {
		List<ThemeProblem> out = new ArrayList<>();
		problems.values().forEach(out::addAll);
		out.addAll(leftOut);
		return out;
	}

	/**
	 * The built-in {@code spec} ends at: itself for a built-in, else up its parents (a pack's {@code parent} is the theme it really
	 * took its values from). Cryptlight when a parent isn't here any more.
	 */
	public ThemeSpec root(ThemeSpec spec) {
		ThemeSpec at = spec;
		for (int i = 0; i <= themes.size() && !at.builtIn(); i++) {
			ThemeSpec up = byId.get(at.parent());
			if (up == null) return BuiltinThemes.CRYPTLIGHT;
			at = up;
		}
		return at.builtIn() ? at : BuiltinThemes.CRYPTLIGHT;
	}

	/** A theme's own defaults after they were checked against the registered settings: what stays, and what was wrong. */
	public record CheckedDefaults(Map<String, Object> kept, List<ThemeProblem> problems) {
		public CheckedDefaults {
			kept = Collections.unmodifiableMap(new LinkedHashMap<>(kept));
			problems = List.copyOf(problems);
		}
	}

	/**
	 * This registry with each pack's defaults checked by {@code check} (the settings are registered only after the packs are
	 * read): a pack keeps what passed, and what didn't is one more problem on it. Built-ins are left as they are.
	 */
	public ThemeRegistry withCheckedDefaults(java.util.function.Function<ThemeSpec, CheckedDefaults> check) {
		List<ThemeSpec> packs = new ArrayList<>();
		Map<String, List<ThemeProblem>> all = new LinkedHashMap<>(problems);
		for (ThemeSpec p : packs()) {
			CheckedDefaults c = check.apply(p);
			packs.add(p.withDefaults(c.kept()));
			if (!c.problems().isEmpty()) {
				List<ThemeProblem> list = new ArrayList<>(all.getOrDefault(p.id(), List.of()));
				list.addAll(c.problems());
				all.put(p.id(), list);
			}
		}
		return new ThemeRegistry(packs, all, leftOut, images);
	}

	/** The packs alone, without the built-ins. */
	public List<ThemeSpec> packs() {
		return themes.subList(BuiltinThemes.ALL.size(), themes.size());
	}
}
