package dev.dungeonkit.core.text;

/**
 * Plain-string helpers for Hypixel text. No Minecraft types: callers pass {@code getString()} output.
 */
public final class Text {
	private Text() {}

	/** Removes legacy {@code §x} formatting codes. A trailing lone {@code §} is dropped too. */
	public static String stripFormatting(String s) {
		if (s == null || s.isEmpty()) return "";
		if (s.indexOf('§') < 0) return s;
		StringBuilder out = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§') {
				i++; // skip the code character as well
				continue;
			}
			out.append(c);
		}
		return out.toString();
	}

	/**
	 * Cleans a line of game text: strips formatting, then drops the junk Hypixel inserts to keep team names unique
	 * (emoji outside the Basic Multilingual Plane, variation selectors, zero-width characters), and trims.
	 * Ordinary symbols such as ❤ ✔ ✖ ☠ ■ are kept because parsers rely on them, and the newer stat glyphs become
	 * the old symbols ({@link #oldGlyph}), so parsers only ever see one form.
	 */
	public static String cleanLine(String s) {
		String stripped = stripFormatting(s);
		StringBuilder out = new StringBuilder(stripped.length());
		for (int i = 0; i < stripped.length(); ) {
			int cp = stripped.codePointAt(i);
			i += Character.charCount(cp);
			if (isJunk(cp)) continue;
			out.appendCodePoint(oldGlyph(cp));
		}
		return out.toString().strip();
	}

	/**
	 * Hypixel writes stats with the old symbols or with private-use characters, by the player's font setting. Other
	 * dungeon mods accept both in the action bar; whether other texts change too is not confirmed.
	 */
	private static int oldGlyph(int cp) {
		return switch (cp) {
			case 0xE010 -> '❤'; // health
			case 0xE003 -> '✎'; // mana
			case 0xE008 -> '❈'; // defence
			case 0xE017 -> 'ʬ'; // overflow mana
			case 0xE028 -> '♨'; // vitality
			default -> cp;
		};
	}

	private static boolean isJunk(int cp) {
		if (Character.isSupplementaryCodePoint(cp)) return true; // emoji such as 🎂 👾 🔮
		if (cp >= 0xFE00 && cp <= 0xFE0F) return true; // variation selectors
		if (cp == 0x200B || cp == 0x200C || cp == 0x200D || cp == 0x2060 || cp == 0xFEFF) return true; // zero-width
		return cp == 0x26BD || cp == 0x26C3; // ⚽ ⛃ are BMP but used only as team-name filler
	}
}
