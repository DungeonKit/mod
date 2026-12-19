package dev.dungeonkit.core.splits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SplitMillisTest {
	@Test
	void anExactTimeIsNeverTakenForAWholeOne() {
		for (long ms : new long[] {0, 1, 999, 1_000, 61_000, 61_250}) {
			long exact = SplitMillis.exact(ms);
			assertFalse(SplitMillis.whole(exact), ms + "");
			assertTrue(exact - ms <= 1 && exact >= ms, ms + "");
		}
		assertTrue(SplitMillis.whole(61_000));
		assertFalse(SplitMillis.whole(0), "the start");
	}

	@Test
	void differencesMatchWhatIsShown() {
		assertEquals(-400, SplitMillis.minus(61_940, 62_350));
		assertEquals(1, SplitMillis.minus(61_940, 61_910), "level, and still exact");
		assertEquals(2_001, SplitMillis.minus(64_010, 62_090));
		assertEquals(2_000, SplitMillis.minus(64_010, 62_000), "one whole side: seconds");
		assertEquals(0, SplitMillis.minus(62_000, 62_900));
		assertEquals(62_900, SplitMillis.minus(62_900, 0), "from the start nothing is lost");
		assertEquals(62_000, SplitMillis.minus(62_000, 0));
	}

	@Test
	void textHasATenthOnlyWhenItWasMeasured() {
		assertEquals("4:07", SplitMillis.text(247_000));
		assertEquals("4:07.0", SplitMillis.text(247_001));
		assertEquals("4:07.3", SplitMillis.text(247_390));
		assertEquals("1:02:03.4", SplitMillis.text(3_723_400));
	}

	@Test
	void deltasDropTheTenthFromAMinuteUp() {
		assertEquals("+3", SplitMillis.delta(3_000));
		assertEquals("-3", SplitMillis.delta(-3_000));
		assertEquals("0", SplitMillis.delta(0));
		assertEquals("0.0", SplitMillis.delta(1));
		assertEquals("+3.4", SplitMillis.delta(3_400));
		assertEquals("-2.0", SplitMillis.delta(-1_999));
		assertEquals("+59.9", SplitMillis.delta(59_900));
		assertEquals("+1:00", SplitMillis.delta(60_001));
		assertEquals("-1:00", SplitMillis.delta(-59_999), "exact -60.0");
		assertEquals("+1:02", SplitMillis.delta(62_500));
		assertEquals("-1:02", SplitMillis.delta(-62_000));
	}

	@Test
	void levelCountsAsAhead() {
		assertTrue(SplitMillis.ahead(0));
		assertTrue(SplitMillis.ahead(1));
		assertTrue(SplitMillis.ahead(-100));
		assertFalse(SplitMillis.ahead(100));
		assertFalse(SplitMillis.ahead(1_000));
	}
}
