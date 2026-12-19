package dev.dungeonkit.core.puzzle.blaze;

import dev.dungeonkit.core.text.Text;
import java.util.Optional;

/**
 * Reads a Higher or Lower blaze's health from the name tag floating over it, e.g. {@code [Lv15] Blaze 1,234/1,234❤}
 * (format unverified). Formatting codes are stripped; numbers may use commas, a decimal
 * point and a {@code k} or {@code M} suffix. A name with one number ({@code Blaze 900❤}) is read as current = max.
 * No regex: this runs for every named armor stand in a scan.
 */
public final class BlazeName {
	private BlazeName() {}

	/** Health from a name tag; {@code max} is what the kill order is sorted by (it doesn't drop as the blaze is hit). */
	public record Health(long current, long max) {}

	public static Optional<Health> parse(String raw) {
		String s = Text.cleanLine(raw);
		int blaze = indexOfIgnoreCase(s, "blaze");
		if (blaze < 0) return Optional.empty();
		int heart = s.lastIndexOf('❤');
		if (heart < blaze) return Optional.empty();
		// The health is the last word before the heart: "1,234/1,234" or "900".
		int start = s.lastIndexOf(' ', heart - 1) + 1;
		if (start <= blaze) return Optional.empty();
		String word = s.substring(start, heart);
		int slash = word.indexOf('/');
		long current, max;
		if (slash < 0) {
			current = number(word);
			max = current;
		} else {
			current = number(word.substring(0, slash));
			max = number(word.substring(slash + 1));
		}
		if (current < 0 || max <= 0) return Optional.empty();
		return Optional.of(new Health(current, max));
	}

	/** Health with thousands commas, as Hypixel writes it: 1234 → "1,234". Call when it changes, not per frame. */
	public static String format(long n) {
		String digits = Long.toString(Math.abs(n));
		StringBuilder out = new StringBuilder(digits.length() + digits.length() / 3 + 1);
		if (n < 0) out.append('-');
		for (int i = 0; i < digits.length(); i++) {
			if (i > 0 && (digits.length() - i) % 3 == 0) out.append(',');
			out.append(digits.charAt(i));
		}
		return out.toString();
	}

	/** "1,234" → 1234, "1.5k" → 1500, "2M" → 2000000; -1 when it isn't a number. */
	public static long number(String w) {
		if (w.isEmpty()) return -1;
		long scale = 1;
		char last = w.charAt(w.length() - 1);
		if (last == 'k' || last == 'K') scale = 1_000;
		else if (last == 'm' || last == 'M') scale = 1_000_000;
		if (scale != 1) w = w.substring(0, w.length() - 1);
		long whole = 0;
		long frac = 0;
		long fracScale = 1;
		boolean digits = false;
		boolean point = false;
		for (int i = 0; i < w.length(); i++) {
			char c = w.charAt(i);
			if (c == ',') {
				if (point) return -1;
				continue;
			}
			if (c == '.') {
				if (point) return -1;
				point = true;
				continue;
			}
			if (c < '0' || c > '9') return -1;
			digits = true;
			if (point) {
				if (fracScale < 1_000_000) {
					frac = frac * 10 + (c - '0');
					fracScale *= 10;
				}
			} else {
				whole = whole * 10 + (c - '0');
				if (whole > 1_000_000_000_000L) return -1;
			}
		}
		if (!digits) return -1;
		return whole * scale + frac * scale / fracScale;
	}

	private static int indexOfIgnoreCase(String s, String needle) {
		int n = needle.length();
		for (int i = 0; i + n <= s.length(); i++) {
			if (s.regionMatches(true, i, needle, 0, n)) return i;
		}
		return -1;
	}
}
