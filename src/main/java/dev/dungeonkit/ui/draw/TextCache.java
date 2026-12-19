package dev.dungeonkit.ui.draw;

import java.util.HashMap;
import java.util.function.Function;

/**
 * Remembers what a string turned into (vanilla's visual-order character sequence, in the game), so a HUD that draws
 * the same text every frame converts it once instead of once per frame. Keyed by string value, so equal strings built
 * separately still hit. Bounded: when {@link #capacity} is reached the cache starts over, so per-frame-changing text
 * (a ticking timer) can never grow it without limit. Everything is dropped when the {@code context} object changes
 * (in the game: the language instance, replaced when the language or resource packs reload). A lookup that hits
 * allocates nothing. Render thread only, not thread-safe.
 */
public final class TextCache<V> {
	private final int capacity;
	private final Function<String, V> convert;
	private final HashMap<String, V> entries;
	private Object context;
	private int conversions;

	public TextCache(int capacity, Function<String, V> convert) {
		if (capacity < 1) throw new IllegalArgumentException("capacity < 1: " + capacity);
		this.capacity = capacity;
		this.convert = convert;
		this.entries = new HashMap<>(capacity * 2);
	}

	/** The converted form of {@code s} under {@code context}; {@code null} for {@code null}. */
	public V get(String s, Object context) {
		if (s == null) return null;
		if (context != this.context) {
			entries.clear();
			this.context = context;
		}
		V v = entries.get(s);
		if (v == null) {
			if (entries.size() >= capacity) entries.clear();
			v = convert.apply(s);
			conversions++;
			entries.put(s, v);
		}
		return v;
	}

	public int size() {
		return entries.size();
	}

	public int capacity() {
		return capacity;
	}

	/** How many times the converter ran (for tests and debugging). */
	public int conversions() {
		return conversions;
	}
}
