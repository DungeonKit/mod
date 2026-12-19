package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Replaces player names with Player1, Player2, ... in the order they were added. Only whole words in the same case
 * count; colour codes and filler symbols around or inside a name don't hide it. Ids become zeros.
 *
 * <p>A player named after a game word ("Storm") has that word replaced everywhere: a spoiled line beats a leaked name.
 */
final class NameMask {
	/** How Hypixel names the reader, who needs no mask. */
	static final String YOU = "You";
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
	/** "[M] Steve 20,481❤": a teammate's sidebar line, by class letter. Long names are cut short there. */
	private static final Pattern SIDEBAR_MEMBER = Pattern.compile("^\\[[HMBAT]\\] ([A-Za-z0-9_]{1,16})(?![A-Za-z0-9_])");
	/** What Hypixel may put between two letters: colour codes, emoji and zero-width characters. */
	private static final String FILLER = "(?:§.|[\\x{10000}-\\x{10FFFF}\\x{200B}-\\x{200D}\\x{2060}\\x{FEFF}])*+";

	/** A profile or player id, with or without dashes. */
	private static final Pattern ID = Pattern.compile(
			"(?<![A-Za-z0-9])\\p{XDigit}{8}(-?)\\p{XDigit}{4}\\1\\p{XDigit}{4}\\1\\p{XDigit}{4}\\1\\p{XDigit}{12}(?![A-Za-z0-9])");

	private final Set<String> names = new LinkedHashSet<>();
	private final Set<String> sidebarNames = new LinkedHashSet<>();
	private Map<String, String> replacements;
	private Pattern pattern;

	/**
	 * Whether an entry of the client's player list is a person: Hypixel also puts fake tab rows ("!A-a") and NPCs
	 * (UUID version 2) there.
	 */
	static boolean isPlayer(String name, int uuidVersion) {
		return uuidVersion != 2 && NAME.matcher(name).matches();
	}

	void add(String name) {
		if (name.equals(YOU) || !NAME.matcher(name).matches()) return;
		if (names.add(name)) pattern = null;
	}

	/** Takes the teammate's name from a sidebar line, if it is one. */
	void addSidebarLine(String raw) {
		Matcher m = SIDEBAR_MEMBER.matcher(Text.cleanLine(raw));
		if (m.find() && sidebarNames.add(m.group(1))) pattern = null;
	}

	boolean knows(String name) {
		return names.contains(name) || sidebarNames.contains(name);
	}

	String apply(String raw) {
		if (pattern == null) build();
		String noIds = ID.matcher(raw).replaceAll(m -> m.group().replaceAll("\\p{XDigit}", "0"));
		if (replacements.isEmpty()) return noIds;
		return pattern.matcher(noIds).replaceAll(m -> replacements.get(Text.cleanLine(m.group())));
	}

	private void build() {
		replacements = new LinkedHashMap<>();
		for (String name : names) replacements.put(name, "Player" + (replacements.size() + 1));
		int next = replacements.size() + 1;
		for (String shown : sidebarNames) {
			if (replacements.containsKey(shown)) continue;
			String full = names.stream().filter(n -> n.startsWith(shown)).findFirst().orElse(null);
			replacements.put(shown, full != null ? replacements.get(full) : "Player" + next++);
		}
		List<String> longestFirst = new ArrayList<>(replacements.keySet());
		longestFirst.sort(Comparator.comparingInt(String::length).reversed());
		// The letter of a colour code ("§bSteve") is not part of the word.
		pattern = Pattern.compile("(?:(?<![A-Za-z0-9_])|(?<=§.))(?:"
				+ longestFirst.stream().map(n -> String.join(FILLER, n.split(""))).collect(Collectors.joining("|"))
				+ ")(?![A-Za-z0-9_])");
	}
}
