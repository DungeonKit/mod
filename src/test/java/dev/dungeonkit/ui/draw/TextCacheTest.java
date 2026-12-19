package dev.dungeonkit.ui.draw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TextCacheTest {
	private static final Object LANG = new Object();

	private static TextCache<StringBuilder> cache(int capacity) {
		return new TextCache<>(capacity, StringBuilder::new); // a fresh object per conversion, so identity shows hits
	}

	@Test
	void sameTextEveryFrameConvertsOnce() {
		TextCache<StringBuilder> c = cache(8);
		StringBuilder first = c.get("Blood opened", LANG);
		for (int frame = 0; frame < 100; frame++) assertSame(first, c.get("Blood opened", LANG));
		assertEquals(1, c.conversions());
	}

	@Test
	void equalStringsBuiltSeparatelyShareOneEntry() {
		TextCache<StringBuilder> c = cache(8);
		StringBuilder a = c.get("1:23", LANG);
		String rebuilt = new StringBuilder("1:").append(23).toString();
		assertSame(a, c.get(rebuilt, LANG));
		assertEquals(1, c.conversions());
	}

	@Test
	void nullStaysNullWithoutConverting() {
		TextCache<StringBuilder> c = cache(8);
		assertNull(c.get(null, LANG));
		assertEquals(0, c.conversions());
		assertEquals(0, c.size());
	}

	@Test
	void ticklingTimerNeverGrowsPastCapacity() {
		TextCache<StringBuilder> c = cache(16);
		for (int tenth = 0; tenth < 1_000; tenth++) {
			c.get(tenth / 10 + "." + tenth % 10, LANG);
			assertTrue(c.size() <= c.capacity());
		}
		assertEquals(1_000, c.conversions());
		StringBuilder last = c.get("99.9", LANG);
		assertSame(last, c.get("99.9", LANG), "the newest entry survives the start-over");
	}

	@Test
	void languageChangeDropsEverything() {
		TextCache<StringBuilder> c = cache(8);
		StringBuilder before = c.get("Score", LANG);
		Object reloaded = new Object();
		StringBuilder after = c.get("Score", reloaded);
		assertTrue(before != after, "converted again under the new language");
		assertEquals(1, c.size());
		assertSame(after, c.get("Score", reloaded));
		assertEquals(2, c.conversions());
	}

	@Test
	void capacityMustBePositive() {
		assertThrows(IllegalArgumentException.class, () -> cache(0));
	}
}
