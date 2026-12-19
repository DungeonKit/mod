package dev.dungeonkit.core.theme;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns packs ({@link ThemeDraft}s) into whole themes: each takes what it doesn't set from its parent, up the {@code "extends"}
 * chain to a built-in (docs/DESIGN.md "Theme packs"). A chain that loops or names a theme that isn't there is reported and ends at
 * {@link BuiltinThemes#DEFAULT} instead; a pack named like a built-in is left out. Nothing here throws for a pack's sake.
 */
public final class ThemeResolver {
	private ThemeResolver() {}

	/** A pack made whole, and what was wrong on the way (its own file's problems come from {@link ThemeFile}). */
	public record Resolved(ThemeSpec spec, List<ThemeProblem> problems) {
		public Resolved {
			problems = List.copyOf(problems);
		}
	}

	/** What {@link #resolve} made: the packs that can be used, by id in the order given, and the ones left out with why. */
	public record Result(Map<String, Resolved> themes, List<ThemeProblem> leftOut) {
		public Result {
			themes = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(themes));
			leftOut = List.copyOf(leftOut);
		}
	}

	public static Result resolve(List<ThemeDraft> packs) {
		Map<String, ThemeDraft> byId = new LinkedHashMap<>();
		List<ThemeProblem> leftOut = new ArrayList<>();
		for (ThemeDraft d : packs) {
			if (BuiltinThemes.byId(d.id()).isPresent()) {
				leftOut.add(new ThemeProblem(d.id(), "theme.json",
						"is called like a built-in theme; rename its folder to use it"));
			} else if (byId.containsKey(d.id())) {
				leftOut.add(new ThemeProblem(d.id(), "theme.json",
						"is there twice (a folder and a .zip?); the first one is used"));
			} else {
				byId.put(d.id(), d);
			}
		}
		Map<String, Resolved> out = new LinkedHashMap<>();
		for (ThemeDraft d : byId.values()) out.put(d.id(), resolveOne(d, byId));
		return new Result(out, leftOut);
	}

	private static Resolved resolveOne(ThemeDraft pack, Map<String, ThemeDraft> byId) {
		List<ThemeProblem> problems = new ArrayList<>();
		// The chain from the pack up to (not including) the built-in it ends at.
		List<ThemeDraft> chain = new ArrayList<>();
		chain.add(pack);
		ThemeSpec root = null;
		while (root == null) {
			ThemeDraft last = chain.getLast();
			String parent = last.parent() == null ? BuiltinThemes.DEFAULT : last.parent();
			var builtIn = BuiltinThemes.byId(parent);
			if (builtIn.isPresent()) {
				root = builtIn.get();
			} else if (!byId.containsKey(parent)) {
				problems.add(new ThemeProblem(pack.id(), "extends", (last == pack ? "" : last.id() + " ")
						+ "extends \"" + parent + "\", which isn't installed; " + BuiltinThemes.DEFAULT + " is used in its place"));
				root = BuiltinThemes.byId(BuiltinThemes.DEFAULT).orElseThrow();
			} else if (chain.stream().anyMatch(d -> d.id().equals(parent))) {
				StringBuilder loop = new StringBuilder();
				for (ThemeDraft d : chain.subList(indexOf(chain, parent), chain.size())) loop.append(d.id()).append(" → ");
				problems.add(new ThemeProblem(pack.id(), "extends", "goes round in a circle (" + loop + parent + "); "
						+ BuiltinThemes.DEFAULT + " is used in its place"));
				root = BuiltinThemes.byId(BuiltinThemes.DEFAULT).orElseThrow();
			} else {
				chain.add(byId.get(parent));
			}
		}
		ThemeSpec spec = root;
		// Its parent is the theme it really took its values from: the default after a missing parent or a loop.
		for (ThemeDraft d : chain.reversed()) spec = over(d, spec);
		return new Resolved(spec, problems);
	}

	private static int indexOf(List<ThemeDraft> chain, String id) {
		for (int i = 0; i < chain.size(); i++) {
			if (chain.get(i).id().equals(id)) return i;
		}
		return -1;
	}

	/** {@code d}'s values where it has them, {@code base}'s elsewhere. The name never comes from the parent: a pack is called by its id. */
	static ThemeSpec over(ThemeDraft d, ThemeSpec base) {
		Map<ColourRole, Integer> colours = new EnumMap<>(base.colours());
		colours.putAll(d.colours());
		Map<String, Object> defaults = new LinkedHashMap<>(base.defaults());
		defaults.putAll(d.defaults());
		return new ThemeSpec(d.id(), or(d.name(), d.id()), or(d.description(), ""), base.id(), or(d.panel(), base.panel()),
				or(d.corner(), base.corner()), or(d.rule(), base.rule()), or(d.edge(), base.edge()), or(d.background(), base.background()),
				or(d.padX(), base.padX()), or(d.padY(), base.padY()), or(d.lineGap(), base.lineGap()),
				or(d.bigNumber(), base.bigNumber()), or(d.motion(), base.motion()),
				or(d.icons(), base.icons()), colours, defaults);
	}

	private static <T> T or(T value, T fallback) {
		return value != null ? value : fallback;
	}
}
