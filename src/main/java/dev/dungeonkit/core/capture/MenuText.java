package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What in a menu's text is a player's name, and what a player wrote, so neither ends up in a capture. */
final class MenuText {
	private static final String LEFT_OUT = "(left out: written by a player)";
	/** A group in Party Finder: "Steve's Party" (from memory). */
	private static final Pattern PARTY = Pattern.compile("^(?<name>\\w{1,16})'s? Party$");
	// Ported from NoammAddons (CC0): features/impl/dungeon/PartyFinder.kt
	private static final Pattern PARTY_MEMBER = Pattern.compile(
			"^(?<name>\\w{1,16}):?\\s+(?:Archer|Tank|Berserk|Healer|Mage)\\s*\\(\\d+\\)$");
	/** A group's note, which can go on over several lines up to a blank one (from memory). */
	private static final Pattern NOTE = Pattern.compile("^(?:Group )?Note:.*");
	/** The item that sets your own group's note and shows it. */
	private static final Pattern NOTE_ITEM = Pattern.compile("^Set Group Note$");

	private MenuText() {}

	/** Passes on every player name that a title, an item name or a line of lore gives away by its form. */
	static void names(String raw, Consumer<String> out) {
		CaptureChat.names(raw, out);
		String line = Text.cleanLine(raw);
		for (Pattern p : new Pattern[] {PARTY, PARTY_MEMBER}) {
			Matcher m = p.matcher(line);
			if (m.matches()) out.accept(m.group("name"));
		}
	}

	/** The item's lore without what players wrote. */
	static List<String> lore(MenuSlot item) {
		if (NOTE_ITEM.matcher(Text.cleanLine(item.name())).matches()) return List.of(LEFT_OUT);
		List<String> out = new ArrayList<>(item.lore().size());
		boolean note = false;
		for (String raw : item.lore()) {
			String line = Text.cleanLine(raw);
			if (line.isEmpty()) note = false;
			if (note) continue;
			note = NOTE.matcher(line).matches();
			out.add(note ? "Note: " + LEFT_OUT : raw);
		}
		return out;
	}
}
