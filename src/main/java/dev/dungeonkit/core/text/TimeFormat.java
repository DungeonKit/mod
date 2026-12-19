package dev.dungeonkit.core.text;

/**
 * Time strings per docs/DESIGN.md "Type and spacing": {@code m:ss.t} under an hour ({@code 4:07.3}), {@code h:mm:ss.t} from an hour up,
 * and signed deltas ({@code -1.2}, {@code +3.4}). Built with a {@link StringBuilder}, no {@code String.format}, so it is
 * cheap enough to call when a value changes; renderers still cache the result rather than calling it every frame.
 *
 * <p>Rounding: a running clock <b>truncates</b> to the tenth (a timer never shows time that hasn't passed yet, so
 * 59.95 s reads {@code 0:59.9}); a delta <b>rounds half away from zero</b> to the tenth (it is a comparison, not a
 * clock). A delta that rounds to zero is {@code 0.0}, unsigned.
 */
public final class TimeFormat {
	private TimeFormat() {}

	/** {@code m:ss.t} / {@code h:mm:ss.t}; negative values get a leading {@code -}. */
	public static String clock(long millis) {
		StringBuilder b = new StringBuilder(10);
		if (millis < 0) {
			b.append('-');
			millis = -millis;
		}
		long tenths = millis / 100;
		appendHms(b, tenths / 10);
		return b.append('.').append(tenths % 10).toString();
	}

	/** {@code m:ss} / {@code h:mm:ss} for whole seconds (the scoreboard's "Time Elapsed" has no tenths). */
	public static String seconds(long seconds) {
		StringBuilder b = new StringBuilder(8);
		if (seconds < 0) {
			b.append('-');
			seconds = -seconds;
		}
		appendHms(b, seconds);
		return b.toString();
	}

	/**
	 * Signed delta in seconds with one decimal: {@code -1.2}, {@code +3.4}, {@code 0.0}. From a minute up the
	 * magnitude uses clock form ({@code +1:02.5}) so a big gap stays readable.
	 */
	public static String delta(long millis) {
		long tenths = (Math.abs(millis) + 50) / 100;
		if (tenths == 0) return "0.0";
		StringBuilder b = new StringBuilder(10).append(millis < 0 ? '-' : '+');
		long secs = tenths / 10;
		if (secs >= 60) appendHms(b, secs);
		else b.append(secs);
		return b.append('.').append(tenths % 10).toString();
	}

	/**
	 * Signed delta between two whole-second times: {@code -3}, {@code +1:02}, {@code 0}. No decimal, because neither
	 * time had one: {@code -3.0} would claim a precision the scoreboard's clock doesn't have.
	 */
	public static String deltaSeconds(long seconds) {
		if (seconds == 0) return "0";
		StringBuilder b = new StringBuilder(8).append(seconds < 0 ? '-' : '+');
		long abs = Math.abs(seconds);
		if (abs >= 60) appendHms(b, abs);
		else b.append(abs);
		return b.toString();
	}

	private static void appendHms(StringBuilder b, long totalSeconds) {
		long h = totalSeconds / 3600, m = (totalSeconds / 60) % 60, s = totalSeconds % 60;
		if (h > 0) {
			b.append(h).append(':');
			if (m < 10) b.append('0');
		}
		b.append(m).append(':');
		if (s < 10) b.append('0');
		b.append(s);
	}
}
