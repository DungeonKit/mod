package dev.dungeonkit.core.alerts;

import java.util.EnumMap;
import java.util.Map;

/**
 * docs/DESIGN.md "Sound": the same sound never plays more than once per {@link #MIN_GAP_MS}. One gate per sound player, and all
 * features share one player, so two alerts of one severity within that time make one sound.
 */
public final class SoundGate {
	public static final long MIN_GAP_MS = 1_000;

	private final Map<Severity, Long> last = new EnumMap<>(Severity.class);

	/** Whether {@code severity}'s sound may play at {@code nowMs}; if so, records it as played. */
	public boolean allow(Severity severity, long nowMs) {
		Long prev = last.get(severity);
		if (prev != null && nowMs - prev < MIN_GAP_MS && nowMs >= prev) return false;
		last.put(severity, nowMs);
		return true;
	}
}
