package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Screens open with a fade and a 2 px rise in 160 ms (docs/DESIGN.md "Motion"). */
class EntranceTest {
	@Test
	void aScreenFadesInAndRisesFromItsFirstFrame() {
		Entrance e = new Entrance(UiPrefs.fixed(false, false));
		assertEquals(0f, e.progress(5_000), "starts when it is first drawn");
		assertEquals(Theme.MOTION_SLIDE, Entrance.offset(0f));
		assertEquals(2, Entrance.offset(0f), "at most 2 px");
		float mid = e.progress(5_080);
		assertTrue(mid > 0.5f && mid < 1f, "eased out: " + mid);
		assertEquals(1f, e.progress(5_160));
		assertEquals(0, Entrance.offset(1f));
		assertEquals(1f, e.progress(9_000), "once only: coming back from the HUD editor doesn't replay it");
	}

	@Test
	void reduceMotionOpensAtOnce() {
		Entrance e = new Entrance(UiPrefs.fixed(true, false));
		assertEquals(1f, e.progress(0));
	}

	@Test
	void aClosedScreenFadesOutFasterThanItOpened() {
		Entrance e = new Entrance(UiPrefs.fixed(false, false));
		e.progress(0);
		assertFalse(e.gone(1_000));
		e.leave(1_000);
		assertEquals(1f, e.progress(1_000), "starts from what was there");
		float mid = e.progress(1_060);
		assertTrue(mid > 0f && mid < 0.5f, "gives the view back early: " + mid);
		assertFalse(e.gone(1_119));
		assertTrue(e.gone(1_120));
		assertEquals(0f, e.progress(1_120));
	}

	@Test
	void closedWhileStillOpeningItGoesOnFromThere() {
		Entrance e = new Entrance(UiPrefs.fixed(false, false));
		e.progress(0);
		float open = e.progress(40);
		e.leave(40);
		assertEquals(open, e.progress(40), 1e-6f, "no jump to full");
		assertTrue(e.progress(60) < open);
	}

	@Test
	void reduceMotionClosesAtOnce() {
		Entrance e = new Entrance(UiPrefs.fixed(true, false));
		e.progress(0);
		assertFalse(e.gone(499), "not before it is closed");
		e.leave(500);
		assertTrue(e.gone(500));
		assertEquals(0f, e.progress(500));
	}
}
