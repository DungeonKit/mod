package dev.dungeonkit.core.target;

import java.util.Locale;

/**
 * Health as the card writes it: short, like Hypixel's tags ({@code 950}, {@code 12.5k}, {@code 1.2M}, {@code 1B}); one
 * decimal under 100 of a unit, none above, and a trailing {@code .0} dropped. Called when the target changes, not per frame.
 */
public final class HealthText {
	private HealthText() {}

	public static String of(long n) {
		if (n < 0) return "?";
		if (n < 1_000) return Long.toString(n);
		if (n < 1_000_000) return scaled(n, 1_000, "k");
		if (n < 1_000_000_000) return scaled(n, 1_000_000, "M");
		return scaled(n, 1_000_000_000, "B");
	}

	/** {@code current/max} when both are known, {@code current} alone otherwise, {@code ?} when unknown. */
	public static String of(Target t) {
		if (!t.healthKnown()) return "?";
		if (t.max() > 0) return of(t.health()) + "/" + of(t.max());
		return of(t.health());
	}

	private static String scaled(long n, long unit, String suffix) {
		double v = n / (double) unit;
		if (v >= 100) return (long) Math.floor(v) + suffix;
		double tenths = Math.floor(v * 10) / 10;
		String s = String.format(Locale.ROOT, "%.1f", tenths);
		if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
		return s + suffix;
	}
}
