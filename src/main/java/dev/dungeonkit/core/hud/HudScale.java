package dev.dungeonkit.core.hud;

import java.util.ArrayList;
import java.util.List;

/**
 * How large the HUD is drawn (docs/DESIGN.md "Screens"): the global "HUD scale" times the element's own scale, each 0.5× to 2.0×.
 *
 * <p>The font is pixel art, so text is sharp only where one of its pixels is a whole number of real ones: where GUI scale
 * times global scale times own scale is whole. At GUI scale 4 that is every quarter, at 3 every third, at 2 every half. The
 * slider and the wheel stop only there. Any other value stays as it is once it is saved ({@code /dk set hudScale 70}, another
 * GUI scale since), and is drawn that way, until the player changes it.
 */
public final class HudScale {
	private HudScale() {}

	public static final float MIN = 0.5f;
	public static final float MAX = 2.0f;
	public static final float DEFAULT = 1.0f;

	/** How far from a whole number of pixels still counts as whole: float noise, far below what can be seen. */
	private static final double NOISE = 1e-3;

	/** Clamped into range. Nothing is rounded: a third has to stay one. */
	public static float clamp(float scale) {
		return Float.isNaN(scale) ? DEFAULT : Math.clamp(scale, MIN, MAX);
	}

	// The element's own scale

	/**
	 * One scroll: the own scale {@code notches} sharp sizes on (positive = bigger), for an element drawn at {@code scale} times
	 * {@code global} at this GUI scale. Fractional notches (trackpads) round to whole steps, at least one. Where no sharp
	 * size is left in that direction it is {@code scale} itself.
	 */
	public static float step(float scale, double notches, float global, int guiScale) {
		scale = clamp(scale);
		if (notches == 0 || Double.isNaN(notches)) return scale;
		long steps = Math.max(1, Math.round(Math.abs(notches)));
		float unit = global * Math.max(1, guiScale); // real pixels per font pixel at own scale 1
		long smallest = (long) Math.ceil(MIN * unit - NOISE), largest = (long) Math.floor(MAX * unit + NOISE);
		double now = scale * unit;
		if (notches > 0) {
			long pixels = Math.min(largest, (long) Math.floor(now + NOISE) + steps);
			return pixels > now + NOISE ? clamp(pixels / unit) : scale;
		}
		long pixels = Math.max(smallest, (long) Math.ceil(now - NOISE) - steps);
		return pixels < now - NOISE ? clamp(pixels / unit) : scale;
	}

	// The global scale, in whole percent

	/** Every sharp percentage from 50 to 200, rising; thirds and the like rounded ("67"). */
	public static List<Integer> sharpPercents(int guiScale) {
		int gui = Math.max(1, guiScale);
		List<Integer> out = new ArrayList<>();
		for (int pixels = (int) Math.ceil(MIN * gui); pixels <= MAX * gui; pixels++) out.add(percent(pixels, gui));
		return out;
	}

	private static int percent(int pixels, int gui) {
		return Math.round(100f * pixels / gui);
	}

	public static boolean isSharp(int percent, int guiScale) {
		return sharpPercents(guiScale).contains(percent);
	}

	/** The sharp percentage closest to {@code percent}. */
	public static int nearestSharp(int percent, int guiScale) {
		int best = 100;
		for (int p : sharpPercents(guiScale)) {
			if (Math.abs(p - percent) < Math.abs(best - percent)) best = p;
		}
		return best;
	}

	/**
	 * The first sharp percentage at least {@code |by|} away, up or down by the sign of {@code by}; else the last one in that
	 * direction, or {@code percent} itself if there is none.
	 */
	public static int stepPercent(int percent, int by, int guiScale) {
		List<Integer> sharp = sharpPercents(guiScale);
		if (by < 0) sharp = sharp.reversed();
		int found = percent;
		for (int p : sharp) {
			int away = by < 0 ? percent - p : p - percent;
			if (away <= 0) continue;
			found = p;
			if (away >= Math.abs(by)) break;
		}
		return found;
	}

	/** The factor to draw at for a percentage: 67% at GUI scale 3 stands for two thirds exactly. */
	public static float factor(int percent, int guiScale) {
		int gui = Math.max(1, guiScale);
		int pixels = Math.round(percent * gui / 100f);
		return percent(pixels, gui) == percent ? (float) pixels / gui : percent / 100f;
	}

	// Sizes and text

	/** On-screen size in whole pixels of something {@code base} pixels wide at {@code scale} (rounded up, never 0). */
	public static int size(int base, float scale) {
		if (base <= 0) return 0;
		return Math.max(1, (int) Math.ceil(base * scale - 1e-4f));
	}

	/** "1.0×" style label for the scale pill, with a second decimal where it needs one ("0.75×"). */
	public static String label(float scale) {
		int hundredths = Math.round(clamp(scale) * 100f);
		int rest = hundredths % 100;
		return hundredths / 100 + "." + (rest % 10 == 0 ? Integer.toString(rest / 10) : (rest < 10 ? "0" : "") + rest) + "×";
	}
}
