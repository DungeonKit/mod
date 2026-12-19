package dev.dungeonkit.ui;

/**
 * A number that eases to each new target (docs/DESIGN.md "Motion": values count up or down, bars fill). Retargeting mid-flight
 * starts from wherever the value is now, so there is no jump. With Reduce motion on, the value is always the target.
 * Allocation-free.
 */
public final class Tween {
	private final UiPrefs prefs;
	private final int durationMs;
	private double from;
	private double to;
	private long start;

	public Tween(UiPrefs prefs, int durationMs, double initial) {
		this.prefs = prefs;
		this.durationMs = durationMs;
		this.from = initial;
		this.to = initial;
	}

	public Tween(UiPrefs prefs, double initial) {
		this(prefs, Theme.MOTION_MOVE_MS, initial);
	}

	/** Eases from the current value to {@code target}. Setting the same target again changes nothing. */
	public void target(double target, long nowMs) {
		if (target == to) return;
		from = value(nowMs);
		to = target;
		start = nowMs;
	}

	/** Jumps straight to {@code value} (new run, preview data, reset). */
	public void snap(double value) {
		from = value;
		to = value;
	}

	public double target() {
		return to;
	}

	/** The displayed value at {@code nowMs}. */
	public double value(long nowMs) {
		if (from == to || prefs.reduceMotion()) return to;
		float e = Motion.eased(nowMs - start, durationMs);
		if (e >= 1f) {
			from = to;
			return to;
		}
		return from + (to - from) * e;
	}

	/** Eases to 1 while {@code on} and back to 0 after; returns the displayed value (switches, hover). */
	public float towards(boolean on, long nowMs) {
		target(on ? 1 : 0, nowMs);
		return (float) value(nowMs);
	}

	/** Still moving at {@code nowMs}. */
	public boolean animating(long nowMs) {
		return value(nowMs) != to;
	}
}
