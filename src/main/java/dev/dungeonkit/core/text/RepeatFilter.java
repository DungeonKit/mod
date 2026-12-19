package dev.dungeonkit.core.text;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Collapses identical chat output (docs/DESIGN.md "Chat line": identical messages within 2 s collapse). The first
 * occurrence is admitted; the same text again inside the window is dropped. A dropped repeat does not extend the
 * window, so something repeated every second still shows once per window. The clock is passed in, so this is
 * deterministic in tests. Not thread-safe: client thread only.
 */
public final class RepeatFilter {
	/** docs/DESIGN.md "Components". */
	public static final long DEFAULT_WINDOW_MS = 2_000;

	private final long windowMs;
	private final Map<String, Long> lastShown = new HashMap<>();

	public RepeatFilter() {
		this(DEFAULT_WINDOW_MS);
	}

	public RepeatFilter(long windowMs) {
		if (windowMs < 0) throw new IllegalArgumentException("windowMs < 0");
		this.windowMs = windowMs;
	}

	/** True if {@code text} should be shown at {@code nowMs} (a monotonic millisecond clock). */
	public boolean admit(String text, long nowMs) {
		prune(nowMs);
		Long last = lastShown.get(text);
		if (last != null && nowMs - last < windowMs) return false;
		lastShown.put(text, nowMs);
		return true;
	}

	/** Entries still inside the window (for tests). */
	public int tracked() {
		return lastShown.size();
	}

	private void prune(long nowMs) {
		for (Iterator<Long> it = lastShown.values().iterator(); it.hasNext(); ) {
			if (nowMs - it.next() >= windowMs) it.remove();
		}
	}
}
