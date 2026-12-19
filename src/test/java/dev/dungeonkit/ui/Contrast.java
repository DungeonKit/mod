package dev.dungeonkit.ui;

/** Colour arithmetic for tests that check whether something can be read. */
final class Contrast {
	private Contrast() {}

	/** {@code argb} drawn over an opaque colour. */
	static int over(int argb, int rgb) {
		double a = (argb >>> 24) / 255.0;
		int out = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			out |= (int) Math.round((argb >> shift & 0xFF) * a + (rgb >> shift & 0xFF) * (1 - a)) << shift;
		}
		return out;
	}

	/** WCAG contrast ratio of two opaque colours, 1 to 21. */
	static double ratio(int a, int b) {
		double x = luminance(a), y = luminance(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}

	/** Straight distance in RGB, 0 to 441: rough, but enough to catch two tokens that look alike. */
	static double distance(int a, int b) {
		double sum = 0;
		for (int shift = 0; shift <= 16; shift += 8) sum += Math.pow((a >> shift & 0xFF) - (b >> shift & 0xFF), 2);
		return Math.sqrt(sum);
	}

	static double luminance(int rgb) {
		return 0.2126 * linear(rgb >> 16 & 0xFF) + 0.7152 * linear(rgb >> 8 & 0xFF) + 0.0722 * linear(rgb & 0xFF);
	}

	private static double linear(int channel) {
		double v = channel / 255.0;
		return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
	}
}
