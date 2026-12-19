package dev.dungeonkit.core.parse;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The secrets of the room the player is in, from the action bar. Not the run's secrets: those are in the tab list
 * ({@link TabListParser}).
 *
 * @param found secrets found in this room, at most {@code total}
 * @param total secrets this room has; 0 for a room without any
 */
public record RoomSecrets(int found, int total) {
	/**
	 * "3/5 Secrets", or "Secrets: 3/5" just in case (the first is what other dungeon mods read), with anything around it. Health and mana are
	 * "n/m" pairs too, so a part of a longer number ("1,234/1,234 Secrets") doesn't count, nor do three digits.
	 */
	private static final Pattern COUNT = Pattern.compile(
			"(?<![\\d.,/])(\\d{1,2}) ?/ ?(\\d{1,2}) ?Secrets?\\b|\\bSecrets?:? (\\d{1,2}) ?/ ?(\\d{1,2})(?![\\d.,/])",
			Pattern.CASE_INSENSITIVE);

	/** The count in {@code plain}, an action bar text without formatting codes; empty when there is none. */
	public static Optional<RoomSecrets> parse(String plain) {
		Matcher m = COUNT.matcher(plain);
		if (!m.find()) return Optional.empty();
		int first = m.group(1) != null ? 1 : 3;
		int found = Integer.parseInt(m.group(first)), total = Integer.parseInt(m.group(first + 1));
		return found <= total ? Optional.of(new RoomSecrets(found, total)) : Optional.empty();
	}
}
