package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.OptionSpec;
import java.util.Locale;

/**
 * How the settings search matches, shared by both front ends (the classic screen's cards and the ClickGUI's modules,
 * docs/DESIGN.md "ClickGUI"), so one query finds the same features in both.
 */
public final class SettingsSearch {
	private SettingsSearch() {
	}

	/** Lower-case text a feature is searched by: its name, description, category and every option's name and description. */
	public static String haystack(String title, String description, Category category, Iterable<OptionSpec<?>> specs) {
		StringBuilder hay = new StringBuilder(title).append('\n').append(description).append('\n')
				.append(category.label());
		for (OptionSpec<?> spec : specs) hay.append('\n').append(spec.name()).append('\n').append(spec.description());
		return hay.toString().toLowerCase(Locale.ROOT);
	}

	/** The query as it is matched: trimmed and lower case; empty = no search. */
	public static String normalise(String query) {
		return query.strip().toLowerCase(Locale.ROOT);
	}

	/** Whether a {@link #haystack} holds a {@link #normalise normalised} query (an empty one matches everything). */
	public static boolean matches(String haystack, String normalisedQuery) {
		return haystack.contains(normalisedQuery);
	}
}
