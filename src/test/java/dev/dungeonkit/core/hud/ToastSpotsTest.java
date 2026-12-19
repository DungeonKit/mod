package dev.dungeonkit.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToastSpotsTest {
	private final ToastSpots spots = new ToastSpots();

	@Test
	void anEmptyScreenHasThemBelowTheEffectIcons() {
		spots.begin(480, 270);
		assertEquals(56, spots.find(126, 28));
		assertEquals(480 - 4 - 126, spots.left(126));
	}

	@Test
	void goesBelowPanelsInTheWayInAnyOrderAndIgnoresOthers() {
		spots.begin(640, 360);
		spots.panel(500, 130, 140, 50); // reached only after the next one
		spots.panel(480, 24, 160, 100);
		spots.panel(4, 4, 400, 300); // left of the toast
		assertEquals(184, spots.find(126, 28));
	}

	@Test
	void keepsFourPixelsToWhatIsBelow() {
		spots.begin(640, 360);
		spots.panel(500, 88, 140, 20);
		assertEquals(56, spots.find(126, 28), "ends at 84, 4 px above");
		spots.begin(640, 360);
		spots.panel(500, 87, 140, 20);
		assertEquals(111, spots.find(126, 28));
	}

	@Test
	void takesAGapBetweenToasts() {
		spots.begin(640, 360);
		spots.toast(510, 56, 126, 28);
		spots.toast(510, 120, 126, 28);
		assertEquals(88, spots.find(126, 28));
		assertEquals(152, spots.find(126, 29));
	}

	@Test
	void neverOnTheHotbarOrTheChat() {
		spots.begin(480, 270);
		spots.panel(290, 24, 190, 208);
		assertTrue(spots.fits(142, 28), "just right of the hotbar, 4 px above the edge");
		assertEquals(236, spots.find(142, 28));
		assertFalse(spots.fits(143, 28), "would reach the hotbar's margin");
		assertFalse(spots.fits(142, 31), "would reach the screen's edge");
		spots.begin(400, 270);
		spots.panel(260, 24, 140, 90);
		assertFalse(spots.fits(126, 28), "only the chat is left in a narrow window");
	}

	@Test
	void withoutAFreeSpotPanelsGiveWayButOtherToastsDont() {
		spots.begin(480, 270);
		spots.panel(300, 4, 180, 262);
		assertEquals(56, spots.find(126, 28));
		spots.toast(350, 56, 126, 28);
		assertEquals(88, spots.find(126, 28));
	}

	@Test
	void holdsMoreThanItsFirstArrays() {
		spots.begin(640, 600);
		for (int i = 0; i < 40; i++) spots.panel(600, 50 + i * 10, 40, 10);
		assertEquals(454, spots.find(126, 28));
	}
}
