package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.text.TimeFormat;

/**
 * Split times come from two clocks: our own ({@link RunClock}), good to a tenth, and the sidebar's whole seconds when
 * ours has no start or has drifted. Both are kept as plain milliseconds, so that the file of bests stays readable for
 * every version: <b>a multiple of 1000 is a whole-second time</b>, anything else is exact. {@link #exact} moves an
 * exact time that happens to fall on a second by 1 ms, which no display shows.
 *
 * <p>Two times are compared in the coarser of their units, so a best saved in whole seconds never makes an equal run
 * look up to a second slower, and no tenth is shown that wasn't measured (docs/DESIGN.md "Type and spacing").
 */
public final class SplitMillis {
	private static final long SECOND = 1000;
	private static final long TENTH = 100;

	private SplitMillis() {}

	/** {@code millis} marked as exact. */
	static long exact(long millis) {
		return millis % SECOND == 0 ? millis + 1 : millis;
	}

	/** Known to the second only. Zero, the run's start, is as good as the time it is compared with. */
	static boolean whole(long millis) {
		return millis != 0 && millis % SECOND == 0;
	}

	/** {@code a - b} as the two are shown: in tenths, or in whole seconds if either is. */
	static long minus(long a, long b) {
		if (whole(a) || whole(b)) return (Math.floorDiv(a, SECOND) - Math.floorDiv(b, SECOND)) * SECOND;
		if (b == 0) return a;
		return exact((Math.floorDiv(a, TENTH) - Math.floorDiv(b, TENTH)) * TENTH);
	}

	/** {@code a + b} in the same units as {@link #minus}; an exact sum that falls on a second stays marked as exact. */
	static long plus(long a, long b) {
		if (whole(a) || whole(b)) return (a / SECOND + b / SECOND) * SECOND;
		return exact((a / TENTH + b / TENTH) * TENTH);
	}

	/** Whether {@code time} beats {@code best}. Within the same second it can't be told if either is whole. */
	static boolean beats(long time, long best) {
		return whole(time) || whole(best) ? time / SECOND < best / SECOND : time < best;
	}

	/** {@code 4:07.3}, or {@code 4:07} for a whole-second time. */
	public static String text(long millis) {
		return millis % SECOND == 0 ? TimeFormat.seconds(millis / SECOND) : TimeFormat.clock(millis);
	}

	/**
	 * {@code +3.4}, or {@code +3} if it is in whole seconds. From a minute up the tenth is dropped ({@code +1:02}): it
	 * says nothing there, and the column stays five characters wide.
	 */
	public static String delta(long millis) {
		long tenths = (Math.abs(millis) + TENTH / 2) / TENTH;
		if (millis % SECOND != 0 && tenths < 600) return TimeFormat.delta(millis);
		return TimeFormat.deltaSeconds(millis < 0 ? -(tenths / 10) : tenths / 10);
	}

	/** Whether a delta reads as level with the best or ahead of it. */
	public static boolean ahead(long delta) {
		return delta < TENTH / 2;
	}
}
