package dev.dungeonkit.core.mobs;

import dev.dungeonkit.core.puzzle.blaze.BlazeName;
import dev.dungeonkit.core.text.Text;
import java.util.Locale;
import java.util.Optional;

/**
 * Reads the name tag Hypixel floats over a dungeon mob, e.g. {@code ✯ Zombie Commander 1.2M❤} or
 * {@code [Lv90] ✯ Skeleton Master 512k/1.2M❤} (format unverified). A tag is a match when
 * it carries the star {@code ✯}, or names a miniboss (those may come without a star). Formatting codes are stripped,
 * a level prefix in brackets is skipped, spacing is collapsed. Health is the word before the heart ({@code current} or
 * {@code current/max}, with {@code k}/{@code M} suffixes); missing health reads as unknown ({@code -1}). No regex: this
 * runs for every named armor stand in a scan.
 */
public final class StarredName {
	private StarredName() {}

	public static final char STAR = '✯';

	/** Minibosses, lower case (unverified list, from memory). */
	static final String[] MINIBOSSES = {"lost adventurer", "frozen adventurer", "shadow assassin",
			"angry archaeologist", "king midas"};

	/**
	 * A parsed tag. {@code health} is the current health, {@code -1} when the tag shows none; {@code max} the maximum when the
	 * tag writes {@code current/max}, else {@code -1}.
	 */
	public record Tag(MobKind kind, String name, long health, long max) {
		/** False once the tag reads 0 health (the mob is dying; its tag lingers a moment). */
		public boolean alive() {
			return health != 0;
		}
	}

	public static Optional<Tag> parse(String raw) {
		if (raw == null) return Optional.empty();
		String s = Text.cleanLine(raw);
		int star = s.indexOf(STAR);
		int from = star < 0 ? 0 : star + 1;
		int to = s.length();
		long health = -1;
		long max = -1;
		int heart = s.lastIndexOf('❤');
		if (heart >= from) {
			int start = s.lastIndexOf(' ', heart - 1) + 1;
			if (start < from) start = from;
			String word = s.substring(start, heart);
			int slash = word.indexOf('/');
			long current = BlazeName.number(slash < 0 ? word : word.substring(0, slash));
			if (current >= 0) {
				health = current;
				if (slash >= 0) {
					long m = BlazeName.number(word.substring(slash + 1));
					if (m > 0) max = m;
				}
				to = start;
			} else {
				to = heart;
			}
		}
		String name = name(s, from, to);
		if (name.isEmpty()) return Optional.empty();
		String lower = name.toLowerCase(Locale.ROOT);
		MobKind kind;
		if (isMiniboss(lower)) kind = MobKind.MINIBOSS;
		else if (star < 0) return Optional.empty();
		else if (lower.equals("fel") || lower.endsWith(" fel")) kind = MobKind.FEL;
		else kind = MobKind.STARRED;
		return Optional.of(new Tag(kind, name, health, max));
	}

	private static boolean isMiniboss(String lower) {
		for (String m : MINIBOSSES) {
			if (lower.contains(m)) return true;
		}
		return false;
	}

	/** Words of s[from, to) with bracketed tokens ("[Lv90]") and stray stars dropped, single-spaced. */
	private static String name(String s, int from, int to) {
		StringBuilder out = new StringBuilder(to - from);
		int i = from;
		while (i < to) {
			while (i < to && Character.isWhitespace(s.charAt(i))) i++;
			int start = i;
			while (i < to && !Character.isWhitespace(s.charAt(i))) i++;
			if (start == i) break;
			String word = s.substring(start, i);
			if (word.charAt(0) == '[' && word.charAt(word.length() - 1) == ']') continue;
			if (word.indexOf(STAR) >= 0) word = word.replace(String.valueOf(STAR), "");
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(word);
		}
		return out.toString();
	}
}
