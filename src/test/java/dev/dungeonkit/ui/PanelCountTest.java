package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** Count-up values on panel rows (docs/DESIGN.md "Motion", "Principles"). */
class PanelCountTest {
	private static final UiPrefs NORMAL = UiPrefs.fixed(false, false);
	private static final ToIntFunction<String> SIX = s -> s.length() * 6;
	private static final int MS = Theme.MOTION_MOVE_MS;

	private static Panel panel(UiPrefs motion) {
		Panel p = new Panel(SIX);
		if (motion != null) p.motion(motion);
		return p;
	}

	/** One rebuild + layout at {@code now}, like a feature's live() on a state change. */
	private static Panel.Row build(Panel p, long now, int n, String prefix, String suffix) {
		p.now(now).clearRows();
		Panel.Row r = p.row("Crypts", null).count(n, prefix, suffix);
		p.layout();
		return r;
	}

	/** A frame with no new state: only time moves. */
	private static String frame(Panel p, long now) {
		p.now(now).layout();
		return p.rowAt(0).shownValue();
	}

	@Test
	void firstValueShowsAtOnce() {
		Panel p = panel(NORMAL);
		assertEquals("7", build(p, 0, 7, "", "").shownValue());
		assertFalse(p.counting());
	}

	@Test
	void changeCountsUpWithEaseOutAndLandsExactly() {
		Panel p = panel(NORMAL);
		build(p, 0, 0, "", "%");
		frame(p, 1_000); // it was on screen all the time
		build(p, 1_000, 100, "", "%");
		assertEquals("0%", frame(p, 1_000));
		assertTrue(p.counting());
		int mid = Integer.parseInt(frame(p, 1_000 + MS / 2).replace("%", ""));
		assertTrue(mid > 50 && mid < 100, "ease-out is past half way at half time: " + mid);
		assertEquals("100%", frame(p, 1_000 + MS));
		assertFalse(p.counting());
	}

	/** Hidden or switched off in between: the old number may be another run's. */
	@Test
	void aPanelThatWasAwayJumps() {
		Panel p = panel(NORMAL);
		build(p, 0, 0, "", "");
		assertEquals("0", build(p, Panel.AWAY_MS, 100, "", "").shownValue(), "a slow frame is not away");
		frame(p, 1_000);
		assertEquals("7", build(p, 1_001 + Panel.AWAY_MS, 7, "", "").shownValue());
		assertFalse(p.counting());
	}

	@Test
	void countsDownToo() {
		Panel p = panel(NORMAL);
		build(p, 0, 10, "", "");
		build(p, 0, 4, "", "");
		int mid = Integer.parseInt(frame(p, MS / 4));
		assertTrue(mid < 10 && mid > 4, "between: " + mid);
		assertEquals("4", frame(p, MS));
	}

	@Test
	void widthIsReservedForTheFinalTextFromTheFirstFrame() {
		Panel p = panel(NORMAL);
		build(p, 0, 9, "", "/38");
		int before = p.width();
		build(p, 0, 120, "", "/38"); // "9/38" → "120/38": the final text is wider
		int w = p.width();
		assertTrue(w > before);
		for (long t = 0; t <= MS; t += 10) {
			frame(p, t);
			assertEquals(w, p.width(), "no width change while counting, t=" + t);
		}
		assertEquals("120/38", p.rowAt(0).shownValue());
	}

	@Test
	void reduceMotionJumps() {
		Panel p = panel(UiPrefs.fixed(true, false));
		build(p, 0, 1, "", "");
		assertEquals("5", build(p, 0, 5, "", "").shownValue());
		assertFalse(p.counting());
	}

	@Test
	void withoutMotionValuesJump() {
		Panel p = panel(null);
		build(p, 0, 1, "", "");
		assertEquals("5", build(p, 0, 5, "", "").shownValue());
	}

	@Test
	void unknownThenKnownJumps() {
		Panel p = panel(NORMAL);
		build(p, 0, 3, "", "");
		p.now(0).clearRows();
		p.row("Crypts", null); // unknown this build
		p.layout();
		assertEquals(Theme.UNKNOWN, p.rowAt(0).shownValue());
		assertEquals("9", build(p, 0, 9, "", "").shownValue());
	}

	/** A row that was gone for a while has no old number on screen that it could count from. */
	@Test
	void aRowThatComesBackJumps() {
		Panel p = panel(NORMAL);
		build(p, 0, 3, "", "");
		p.now(0).clearRows().layout();
		assertEquals("9", build(p, 0, 9, "", "").shownValue());
		assertFalse(p.counting());
	}

	@Test
	void anotherLabelJumps() {
		Panel p = panel(NORMAL);
		p.now(0).clearRows();
		p.row("To S", null).count(12, "", "");
		p.layout();
		p.now(0).clearRows();
		p.row("To S+", null).count(22, "", "");
		p.layout();
		assertEquals("22", p.rowAt(0).shownValue(), "a different subject isn't a value that moved");
	}

	@Test
	void resetWidthMakesTheNextValuesJump() {
		Panel p = panel(NORMAL);
		build(p, 0, 3, "", "");
		p.resetWidth(); // new run
		assertEquals("0", build(p, 0, 0, "", "").shownValue());
		build(p, 0, 2, "", ""); // after that, changes count again
		assertTrue(p.counting());
	}

	@Test
	void rebuildWithTheSameNumberDoesNotRestart() {
		Panel p = panel(NORMAL);
		build(p, 0, 0, "", "");
		build(p, 0, 10, "", "");
		frame(p, MS / 2);
		String mid = p.rowAt(0).shownValue();
		build(p, MS / 2, 10, "", ""); // e.g. the colourblind pref flipped: same target
		assertEquals(mid, p.rowAt(0).shownValue());
		assertEquals("10", frame(p, MS));
	}

	@Test
	void retargetMidFlightStartsFromTheShownValue() {
		Panel p = panel(NORMAL);
		build(p, 0, 0, "", "");
		build(p, 0, 100, "", "");
		int mid = Integer.parseInt(frame(p, MS / 2));
		build(p, MS / 2, 0, "", "");
		assertEquals(mid, Integer.parseInt(p.rowAt(0).shownValue()), "no jump on retarget");
	}

	@Test
	void prefixAndColourComeFromTheFinalValue() {
		Panel p = panel(NORMAL);
		build(p, 0, 4, "", "").valueColour(Theme.WARNING);
		Panel.Row r = build(p, 0, 5, "▲ ", "").valueColour(Theme.SUCCESS_CB);
		frame(p, 1);
		assertTrue(r.shownValue().startsWith("▲ "));
		assertEquals(Theme.SUCCESS_CB, r.shownColour());
	}

	@Test
	void settledFramesAllocateAndMeasureNothing() {
		AtomicInteger measured = new AtomicInteger();
		Panel p = new Panel(s -> {
			measured.incrementAndGet();
			return s.length() * 6;
		}).motion(NORMAL);
		build(p, 0, 1, "", "");
		build(p, 0, 9, "", "");
		frame(p, MS);
		String settled = p.rowAt(0).shownValue();
		int m = measured.get();
		for (int t = 1; t <= 100; t++) frame(p, MS + t);
		assertEquals(m, measured.get());
		assertSame(settled, p.rowAt(0).shownValue(), "same string instance every settled frame");
	}

	@Test
	void eachInBetweenNumberIsBuiltOnce() {
		AtomicInteger measured = new AtomicInteger();
		Panel p = new Panel(s -> {
			measured.incrementAndGet();
			return s.length() * 6;
		}).motion(NORMAL);
		build(p, 0, 0, "", "");
		build(p, 0, 3, "", "");
		int m = measured.get();
		for (int t = 0; t <= MS; t++) frame(p, t); // 201 frames, at most 4 distinct numbers
		assertTrue(measured.get() - m <= 4, "re-measured only when the number changed: " + (measured.get() - m));
	}

	@Test
	void plainValueCancelsCounting() {
		Panel p = panel(NORMAL);
		build(p, 0, 0, "", "");
		build(p, 0, 10, "", "");
		p.rowAt(0).value("Done");
		assertEquals("Done", frame(p, MS / 2));
	}
	// Header status count-up ("278 S", "4/5 alive")

	private static Panel header(Panel p, long now, int n, String suffix) {
		p.now(now).headerCount("Score", n, "", suffix, Theme.TEXT_PRIMARY).clearRows();
		return p.layout();
	}

	private static String headerFrame(Panel p, long now) {
		return p.now(now).layout().status();
	}

	@Test
	void headerFirstValueShowsAtOnce() {
		Panel p = panel(NORMAL);
		assertEquals("278 S", header(p, 0, 278, " S").status());
		assertFalse(p.counting());
	}

	@Test
	void headerCountsAndLandsExactly() {
		Panel p = panel(NORMAL);
		header(p, 0, 200, " A");
		header(p, 1_000, 300, " S+");
		assertEquals("200 S+", headerFrame(p, 1_000));
		assertTrue(p.counting());
		int mid = Integer.parseInt(headerFrame(p, 1_000 + MS / 2).replace(" S+", ""));
		assertTrue(mid > 250 && mid < 300, "ease-out past half way: " + mid);
		assertEquals("300 S+", headerFrame(p, 1_000 + MS));
		assertFalse(p.counting());
	}

	@Test
	void headerWidthIsReservedForTheFinalText() {
		Panel p = panel(NORMAL);
		header(p, 0, 9, "/5 alive");
		header(p, 0, 100, "/5 alive"); // wider final text
		int w = p.width();
		for (long t = 0; t <= MS; t += 10) {
			headerFrame(p, t);
			assertEquals(w, p.width(), "no width change while counting, t=" + t);
			assertTrue(p.statusWidth() <= w, "status never wider than reserved");
		}
	}

	@Test
	void headerUnknownThenKnownJumps() {
		Panel p = panel(NORMAL);
		header(p, 0, 100, " C");
		p.now(0).header("Score", Theme.UNKNOWN, Theme.TEXT_MUTED).layout();
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals("250 A", header(p, 0, 250, " A").status());
		assertFalse(p.counting());
	}

	@Test
	void headerReduceMotionAndNoMotionJump() {
		Panel reduced = panel(UiPrefs.fixed(true, false));
		header(reduced, 0, 1, "");
		assertEquals("5", header(reduced, 0, 5, "").status());
		Panel none = panel(null);
		header(none, 0, 1, "");
		assertEquals("5", header(none, 0, 5, "").status());
	}

	@Test
	void headerNewRunJumps() {
		Panel p = panel(NORMAL);
		header(p, 0, 290, " S");
		p.resetWidth();
		assertEquals("0 D", header(p, 0, 0, " D").status());
		assertFalse(p.counting());
	}

	@Test
	void headerAnotherTitleJumps() {
		Panel p = panel(NORMAL);
		p.now(0).headerCount("Party", 5, "", "/5 alive", Theme.TEXT_SECONDARY).layout();
		p.now(0).headerCount("Score", 270, "", " S", Theme.TEXT_PRIMARY).layout();
		assertEquals("270 S", p.status());
	}

	@Test
	void headerSettledFramesMeasureNothing() {
		AtomicInteger measured = new AtomicInteger();
		Panel p = new Panel(s -> {
			measured.incrementAndGet();
			return s.length() * 6;
		}).motion(NORMAL);
		header(p, 0, 4, "/5 alive");
		header(p, 0, 3, "/5 alive");
		headerFrame(p, MS);
		String settled = p.status();
		int m = measured.get();
		for (int t = 1; t <= 100; t++) headerFrame(p, MS + t);
		assertEquals(m, measured.get());
		assertSame(settled, p.status());
	}

	@Test
	void aReservedValueKeepsTheWidthWhenItArrives() {
		Panel p = panel(null);
		p.row("Steve", "Carrying").reserve("Still carrying").dot(Theme.CLASS_MAGE);
		int w = p.layout().width();
		p.clearRows().row("Steve", "Still carrying").dot(Theme.CLASS_MAGE);
		assertEquals(w, p.layout().width());
		p.resetWidth();
		p.clearRows().row("Steve", "Carrying").dot(Theme.CLASS_MAGE);
		assertTrue(p.layout().width() < w, "the next build of the row reserves nothing");
	}
}
