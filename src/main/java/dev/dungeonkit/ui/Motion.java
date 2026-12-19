package dev.dungeonkit.ui;

/**
 * Easing maths for docs/DESIGN.md "Motion". Every animation is a function of a time in milliseconds that the caller passes in
 * (frame time on the render path, never a tick counter), so the same code is exact in tests.
 */
public final class Motion {
	private Motion() {}

	/** Ease-out cubic: fast start, gentle stop. {@code t} is clamped to 0..1. */
	public static float easeOutCubic(float t) {
		float u = 1f - Math.clamp(t, 0f, 1f);
		return 1f - u * u * u;
	}

	/** How far through an animation of {@code durationMs} we are after {@code elapsedMs}, clamped to 0..1. */
	public static float progress(long elapsedMs, int durationMs) {
		if (durationMs <= 0 || elapsedMs >= durationMs) return 1f;
		if (elapsedMs <= 0) return 0f;
		return (float) elapsedMs / durationMs;
	}

	/** {@link #easeOutCubic} of {@link #progress}. */
	public static float eased(long elapsedMs, int durationMs) {
		return easeOutCubic(progress(elapsedMs, durationMs));
	}

	/**
	 * How far something that appears is still from its place {@code elapsedMs} into an entrance of {@code durationMs}:
	 * {@code distance} at the start, eased out to 0 and never past it (docs/DESIGN.md "Motion": nothing overshoots).
	 */
	public static float approach(long elapsedMs, float distance, int durationMs) {
		return distance * (1f - eased(elapsedMs, durationMs));
	}
}
