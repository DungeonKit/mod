package dev.dungeonkit.core.splits;

import java.util.Arrays;

/**
 * Immutable time (ms from run start, exact or in whole seconds: {@link SplitMillis}) per {@link Split};
 * {@link #UNKNOWN} where there is none.
 */
public final class SplitTimes {
	public static final long UNKNOWN = -1;
	public static final SplitTimes NONE = new SplitTimes(new long[0]);

	private final long[] millis;

	private SplitTimes(long[] millis) {
		this.millis = millis;
	}

	/** Copies {@code millis} (indexed by {@link Split#ordinal()}); missing or negative entries are unknown. */
	public static SplitTimes of(long[] millis) {
		long[] m = new long[Split.all().length];
		for (int i = 0; i < m.length; i++) m[i] = i < millis.length && millis[i] >= 0 ? millis[i] : UNKNOWN;
		return new SplitTimes(m);
	}

	/** A copy with {@code s} at {@code ms} (negative: unknown). */
	public SplitTimes with(Split s, long ms) {
		long[] m = copy();
		m[s.ordinal()] = ms >= 0 ? ms : UNKNOWN;
		return new SplitTimes(m);
	}

	public boolean known(Split s) {
		return get(s) != UNKNOWN;
	}

	/** Time at {@code s}, or {@link #UNKNOWN}. */
	public long get(Split s) {
		int i = s.ordinal();
		return i < millis.length ? millis[i] : UNKNOWN;
	}

	public boolean isEmpty() {
		for (long m : millis) if (m != UNKNOWN) return false;
		return true;
	}

	long[] copy() {
		return SplitTimes.of(millis).millis;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof SplitTimes t && Arrays.equals(copy(), t.copy());
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(copy());
	}

	@Override
	public String toString() {
		StringBuilder b = new StringBuilder("SplitTimes{");
		for (Split s : Split.all()) b.append(s.key()).append('=').append(get(s)).append(' ');
		return b.append('}').toString();
	}
}
