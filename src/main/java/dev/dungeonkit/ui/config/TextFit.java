package dev.dungeonkit.ui.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Fitting text into a width: ellipsis for one line, greedy word wrap for several. Pure Java, measured by a function. */
public final class TextFit {
	public static final String ELLIPSIS = "…";

	private TextFit() {}

	/** {@code s} if it fits in {@code maxW}, else the longest prefix that fits with "…" after it ("" if nothing fits). */
	public static String ellipsize(String s, int maxW, ToIntFunction<String> width) {
		if (s == null || s.isEmpty() || width.applyAsInt(s) <= maxW) return s == null ? "" : s;
		int ew = width.applyAsInt(ELLIPSIS);
		if (ew > maxW) return "";
		int end = s.length();
		while (end > 0 && width.applyAsInt(s.substring(0, end)) + ew > maxW) end--;
		return s.substring(0, end).stripTrailing() + ELLIPSIS;
	}

	/** Greedy word wrap at spaces; a single word wider than {@code maxW} is ellipsized. Never returns an empty list. */
	public static List<String> wrap(String s, int maxW, ToIntFunction<String> width) {
		List<String> lines = new ArrayList<>();
		if (s == null || s.isBlank()) {
			lines.add("");
			return lines;
		}
		StringBuilder line = new StringBuilder();
		for (String word : s.strip().split("\\s+")) {
			if (line.isEmpty()) {
				line.append(word);
			} else if (width.applyAsInt(line + " " + word) <= maxW) {
				line.append(' ').append(word);
			} else {
				lines.add(ellipsize(line.toString(), maxW, width));
				line.setLength(0);
				line.append(word);
			}
		}
		lines.add(ellipsize(line.toString(), maxW, width));
		return lines;
	}
}
