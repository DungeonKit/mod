package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.text.RepeatFilter;
import org.junit.jupiter.api.Test;

class RepeatFilterTest {
	private final RepeatFilter filter = new RepeatFilter();

	@Test
	void firstOccurrenceIsShown() {
		assertTrue(filter.admit("[DK] Blood opened", 0));
	}

	@Test
	void identicalTextInsideWindowCollapses() {
		assertTrue(filter.admit("a", 1_000));
		assertFalse(filter.admit("a", 1_000));
		assertFalse(filter.admit("a", 2_999));
	}

	@Test
	void identicalTextAtWindowEdgeIsShownAgain() {
		assertTrue(filter.admit("a", 1_000));
		assertTrue(filter.admit("a", 3_000));
	}

	@Test
	void differentTextIsNeverCollapsed() {
		assertTrue(filter.admit("a", 0));
		assertTrue(filter.admit("b", 0));
		assertTrue(filter.admit("A", 0));
	}

	@Test
	void droppedRepeatDoesNotExtendWindow() {
		assertTrue(filter.admit("a", 0));
		assertFalse(filter.admit("a", 1_500));
		assertTrue(filter.admit("a", 2_000));
	}

	@Test
	void oldEntriesArePruned() {
		filter.admit("a", 0);
		filter.admit("b", 100);
		filter.admit("c", 5_000);
		assertEquals(1, filter.tracked());
	}

	@Test
	void zeroWindowShowsEverything() {
		RepeatFilter off = new RepeatFilter(0);
		assertTrue(off.admit("a", 0));
		assertTrue(off.admit("a", 0));
	}

	@Test
	void negativeWindowRejected() {
		assertThrows(IllegalArgumentException.class, () -> new RepeatFilter(-1));
	}
}
