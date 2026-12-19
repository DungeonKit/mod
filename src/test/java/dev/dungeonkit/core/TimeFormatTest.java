package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.text.TimeFormat;
import org.junit.jupiter.api.Test;

class TimeFormatTest {
	@Test
	void clockUnderAnHour() {
		assertEquals("0:00.0", TimeFormat.clock(0));
		assertEquals("0:00.0", TimeFormat.clock(99));
		assertEquals("0:00.1", TimeFormat.clock(100));
		assertEquals("4:07.3", TimeFormat.clock(247_300));
		assertEquals("59:59.9", TimeFormat.clock(3_599_999));
	}

	@Test
	void clockTruncatesSoItNeverRunsAhead() {
		assertEquals("0:59.9", TimeFormat.clock(59_950));
		assertEquals("0:59.9", TimeFormat.clock(59_999));
		assertEquals("1:00.0", TimeFormat.clock(60_000));
	}

	@Test
	void clockFromAnHourUp() {
		assertEquals("1:00:00.0", TimeFormat.clock(3_600_000));
		assertEquals("1:02:03.4", TimeFormat.clock(3_723_400));
		assertEquals("12:00:09.0", TimeFormat.clock(43_209_000));
	}

	@Test
	void clockNegative() {
		assertEquals("-0:01.5", TimeFormat.clock(-1_500));
	}

	@Test
	void wholeSeconds() {
		assertEquals("0:00", TimeFormat.seconds(0));
		assertEquals("0:59", TimeFormat.seconds(59));
		assertEquals("4:07", TimeFormat.seconds(247));
		assertEquals("1:00:00", TimeFormat.seconds(3600));
		assertEquals("1:01:01", TimeFormat.seconds(3661));
		assertEquals("-0:05", TimeFormat.seconds(-5));
	}

	@Test
	void deltaIsSignedAndRounded() {
		assertEquals("-1.2", TimeFormat.delta(-1_200));
		assertEquals("+3.4", TimeFormat.delta(3_400));
		assertEquals("+0.1", TimeFormat.delta(50));
		assertEquals("-0.1", TimeFormat.delta(-50));
		assertEquals("+1:00.0", TimeFormat.delta(59_950));
		assertEquals("+59.9", TimeFormat.delta(59_940));
	}

	@Test
	void deltaZeroIsUnsigned() {
		assertEquals("0.0", TimeFormat.delta(0));
		assertEquals("0.0", TimeFormat.delta(49));
		assertEquals("0.0", TimeFormat.delta(-49));
	}

	@Test
	void deltaFromAMinuteUsesClockForm() {
		assertEquals("+1:02.5", TimeFormat.delta(62_500));
		assertEquals("-2:00.0", TimeFormat.delta(-120_000));
		assertEquals("+1:00:00.0", TimeFormat.delta(3_600_000));
	}

	@Test
	void wholeSecondDeltasHaveNoDecimal() {
		assertEquals("0", TimeFormat.deltaSeconds(0));
		assertEquals("-3", TimeFormat.deltaSeconds(-3));
		assertEquals("+59", TimeFormat.deltaSeconds(59));
		assertEquals("+1:00", TimeFormat.deltaSeconds(60));
		assertEquals("-2:05", TimeFormat.deltaSeconds(-125));
	}
}
