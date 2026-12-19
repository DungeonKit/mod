package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A progress bar as a row of a panel (docs/DESIGN.md "Components"). */
class PanelBarTest {
	private static final int MS = Theme.MOTION_MOVE_MS;

	private static Panel panel(boolean reduceMotion) {
		return new Panel(s -> s.length() * 6).header("Bar", null, 0).motion(UiPrefs.fixed(reduceMotion, false));
	}

	private static void build(Panel p, long now, double fraction) {
		p.now(now).clearRows();
		p.bar(fraction, Theme.ACCENT);
		p.row("Label", "Value");
		p.layout();
	}

	private static double at(Panel p, long now) {
		return p.now(now).layout().rowAt(0).barFill();
	}

	@Test
	void takesLessHeightThanALineAndNoWidth() {
		Panel p = panel(false);
		p.row("Label", "Value");
		int width = p.layout().width(), height = p.height(), first = p.rowY(0);
		p.resetWidth();
		build(p, 0, 0.5);
		assertTrue(p.rowAt(0).isBar());
		assertFalse(p.rowAt(1).isBar());
		assertEquals(width, p.width());
		assertEquals(first, p.rowY(0));
		int room = Theme.BAR_HEIGHT + 2 * Theme.ROW_GAP;
		assertEquals(first + room, p.rowY(1));
		assertEquals(height + room, p.height());
	}

	@Test
	void aBarAloneEndsThePanelBelowIt() {
		Panel p = panel(false);
		p.bar(1, Theme.ACCENT);
		p.layout();
		assertEquals(p.rowY(0) + Theme.BAR_HEIGHT + Theme.ROW_GAP + Theme.PAD_Y, p.height());
	}

	@Test
	void theFillMovesWithTimeAndLands() {
		Panel p = panel(false);
		build(p, 0, 0.2);
		assertEquals(0.2, at(p, 0), "the first one is there at once");
		assertFalse(p.counting());
		at(p, 1_000); // it was on screen all the time
		build(p, 1_000, 0.8);
		assertEquals(0.2, at(p, 1_000), 1e-6);
		assertTrue(p.counting());
		double mid = at(p, 1_000 + MS / 2);
		assertTrue(mid > 0.5 && mid < 0.8, "eases out: " + mid);
		build(p, 1_000 + MS / 2, 0.8);
		assertEquals(mid, p.rowAt(0).barFill(), 1e-6, "a rebuild restarts nothing");
		assertEquals(0.8, at(p, 1_000 + MS));
		assertFalse(p.counting());
	}

	@Test
	void reduceMotionAndResetJump() {
		Panel p = panel(true);
		build(p, 0, 0.2);
		build(p, 10, 0.8);
		assertEquals(0.8, at(p, 10));
		p = panel(false);
		build(p, 0, 0.2);
		p.resetWidth();
		build(p, 10, 0.8);
		assertEquals(0.8, at(p, 10));
	}

	@Test
	void aBarThatWasGoneStartsWhereItIs() {
		Panel p = panel(false);
		build(p, 0, 0.2);
		p.clearRows();
		p.layout();
		build(p, 10, 0.8);
		assertEquals(0.8, at(p, 10));
		p.clearRows();
		p.row("Text", "here");
		p.layout();
		build(p, 20, 0.1);
		assertEquals(0.1, at(p, 20));
	}

	@Test
	void aFractionOutsideTheBarIsClamped() {
		Panel p = panel(false);
		assertEquals(1, p.bar(1.5, Theme.ACCENT).barFill());
		assertEquals(0, p.bar(-1, Theme.ACCENT).barFill());
	}
}
