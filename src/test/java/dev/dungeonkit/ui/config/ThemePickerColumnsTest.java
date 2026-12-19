package dev.dungeonkit.ui.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.ui.Theme;
import org.junit.jupiter.api.Test;

/** How many samples stand side by side: all that fit, in rows as even as they can be (four themes stand 2 × 2, not 3 + 1). */
class ThemePickerColumnsTest {
	private static final int NEED = 100;

	/** Room for exactly {@code n} samples of {@link #NEED} px in a row. */
	private static int roomFor(int n) {
		return n * NEED + (n - 1) * Theme.SECTION_GAP;
	}

	@Test
	void allInARowWhenTheyFit() {
		assertEquals(4, ThemePicker.columns(4, NEED, roomFor(4)));
		assertEquals(3, ThemePicker.columns(3, NEED, roomFor(3)));
	}

	@Test
	void evenRowsWhenTheyDoNot() {
		assertEquals(2, ThemePicker.columns(4, NEED, roomFor(3)), "2 × 2, not 3 + 1");
		assertEquals(2, ThemePicker.columns(4, NEED, roomFor(2)));
		assertEquals(3, ThemePicker.columns(5, NEED, roomFor(4)), "3 + 2, not 4 + 1");
		assertEquals(3, ThemePicker.columns(6, NEED, roomFor(5)), "3 + 3");
		assertEquals(3, ThemePicker.columns(3, NEED, roomFor(3) + 40));
	}

	@Test
	void oneWhenNothingElseFits() {
		assertEquals(1, ThemePicker.columns(4, NEED, NEED));
		assertEquals(1, ThemePicker.columns(4, NEED, NEED / 2));
		assertEquals(1, ThemePicker.columns(1, NEED, roomFor(3)));
	}
}
