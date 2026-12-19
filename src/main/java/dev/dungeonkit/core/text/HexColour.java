package dev.dungeonkit.core.text;

/** Colours written as text: {@code #RRGGBB} (opaque) or {@code #AARRGGBB}, the {@code #} optional. Used by colour options and theme packs. */
public final class HexColour {
	private HexColour() {}

	/** The ARGB colour {@code s} names, or {@code null} if it isn't 6 or 8 hex digits. */
	public static Integer parse(String s) {
		if (s == null) return null;
		String hex = s.trim();
		if (hex.startsWith("#")) hex = hex.substring(1);
		if (hex.length() != 6 && hex.length() != 8) return null;
		// ASCII hex digits only: Long.parseLong would also take a sign ("-12345" read as a wrapped negative colour).
		for (int i = 0; i < hex.length(); i++) {
			if ("0123456789abcdefABCDEF".indexOf(hex.charAt(i)) < 0) return null;
		}
		long v = Long.parseLong(hex, 16);
		return hex.length() == 6 ? (int) (0xFF000000L | v) : (int) v;
	}

	/** {@code #RRGGBB} for an opaque colour, else {@code #AARRGGBB}: the shortest form {@link #parse} reads back. */
	public static String format(int argb) {
		return (argb >>> 24) == 0xFF ? String.format(java.util.Locale.ROOT, "#%06X", argb & 0xFFFFFF) : String.format(java.util.Locale.ROOT, "#%08X", argb);
	}
}
