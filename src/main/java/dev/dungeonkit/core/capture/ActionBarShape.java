package dev.dungeonkit.core.capture;

/**
 * What an action bar text looks like with its numbers left out, so "3/7 Secrets" and "4/9 Secrets" are one kind of line.
 * Takes the text without colour codes: a colour alone makes no new kind, and the digit of a code isn't a number.
 */
final class ActionBarShape {
	private ActionBarShape() {}

	/** {@code plain} with every number ("7", "1,234", "0.5") turned into one 0. Runs several times a second: no regex. */
	static String of(String plain) {
		int length = plain.length();
		StringBuilder out = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			char c = plain.charAt(i);
			if (!isDigit(c)) {
				out.append(c);
				continue;
			}
			out.append('0');
			while (i + 1 < length && (isDigit(plain.charAt(i + 1)) || separates(plain, i + 1))) i++;
		}
		return out.toString();
	}

	/** A comma or point with a digit after it. */
	private static boolean separates(String s, int at) {
		char c = s.charAt(at);
		return (c == ',' || c == '.') && at + 1 < s.length() && isDigit(s.charAt(at + 1));
	}

	private static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}
}
