package dev.dungeonkit.ui;

/**
 * How a screen opens and closes (docs/DESIGN.md "Motion"): it fades in and rises {@link Theme#MOTION_SLIDE} px within
 * {@link Theme#MOTION_OPEN_MS}, starting with the first frame that is drawn. Once per screen. Closed, it
 * sinks and fades the same way back, faster. Instant with Reduce motion.
 */
public final class Entrance {
	private final UiPrefs prefs;
	private static final long NEVER = Long.MIN_VALUE;
	private long start = NEVER;
	private long left = NEVER;
	private float openWhenLeft;

	public Entrance(UiPrefs prefs) {
		this.prefs = prefs;
	}

	/** 0 (invisible) to 1 (open), eased; also the screen's opacity. Back to 0 after {@link #leave}. */
	public float progress(long nowMs) {
		if (left != NEVER) return gone(nowMs) ? 0f : openWhenLeft * (1f - Motion.eased(nowMs - left, Theme.MOTION_ENTER_MS));
		if (start == NEVER) start = nowMs;
		return prefs.reduceMotion() ? 1f : Motion.eased(nowMs - start, Theme.MOTION_OPEN_MS);
	}

	/** The screen was closed: from now on {@link #progress} falls to 0 within {@link Theme#MOTION_ENTER_MS}. */
	public void leave(long nowMs) {
		openWhenLeft = progress(nowMs);
		left = nowMs;
	}

	/** Nothing is left of the closed screen. */
	public boolean gone(long nowMs) {
		return left != NEVER && (prefs.reduceMotion() || nowMs - left >= Theme.MOTION_ENTER_MS);
	}

	/** How far below its place the screen is at {@code progress}. */
	public static int offset(float progress) {
		return Math.round((1f - progress) * Theme.MOTION_SLIDE);
	}
}
