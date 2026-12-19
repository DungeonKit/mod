package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A panel grows and shrinks by frame time when rows come and go (docs/DESIGN.md "Motion"). */
class PanelHeightTest {
	private static final int MS = Theme.MOTION_MOVE_MS;
	private static final int ROW = Theme.LINE_HEIGHT + Theme.ROW_GAP;
	/** The whole height with one row: sigil, lintel and seam, then the row in its padding. */
	private static final int ONE = 19 + Theme.LINE_HEIGHT + Theme.PAD_Y;

	private static Panel panel(boolean reduceMotion) {
		return new Panel(s -> s.length() * 6).header("Rows", null, 0).motion(UiPrefs.fixed(reduceMotion, false));
	}

	private static int build(Panel p, long now, int rows) {
		p.now(now).clearRows();
		for (int i = 0; i < rows; i++) p.row("Label", "Value");
		return p.layout().height();
	}

	private static int at(Panel p, long now) {
		return p.now(now).layout().height();
	}

	@Test
	void theFirstLayoutHasItsFullHeightAtOnce() {
		Panel p = panel(false);
		assertEquals(ONE + ROW, build(p, 0, 2));
		assertEquals(1f, p.rowShown(1));
	}

	@Test
	void growsWithTimeAndLands() {
		Panel p = panel(false);
		build(p, 1_000, 1);
		assertEquals(ONE, build(p, 1_010, 2));
		int mid = at(p, 1_010 + MS / 4);
		assertTrue(mid > ONE && mid < ONE + ROW, "on its way: " + mid);
		assertEquals(mid, build(p, 1_010 + MS / 4, 2), "a rebuild restarts nothing");
		assertEquals(ONE + ROW, at(p, 1_010 + MS));
	}

	@Test
	void shrinksWithTime() {
		Panel p = panel(false);
		build(p, 1_000, 3);
		assertEquals(ONE + 2 * ROW, build(p, 1_010, 1));
		int mid = at(p, 1_010 + MS / 4);
		assertTrue(mid < ONE + 2 * ROW && mid > ONE, "on its way: " + mid);
		assertEquals(1f, p.rowShown(0), "what stays is not touched");
		assertEquals(ONE, at(p, 1_010 + MS));
	}

	/** Text is 9 px high with its descender, so a row may only be seen while the stone reaches below that. */
	@Test
	void aNewRowIsNeverSeenBelowTheStone() {
		Panel p = panel(false);
		build(p, 1_000, 1);
		build(p, 1_010, 3);
		assertEquals(0f, p.rowShown(1));
		float before = 0f;
		for (int t = 0; t <= MS; t++) {
			int h = at(p, 1_010 + t);
			assertEquals(1f, p.rowShown(0));
			for (int i = 1; i < 3; i++) {
				if (p.rowShown(i) > 0f) assertTrue(p.rowY(i) + 9 <= h, "row " + i + " after " + t + " ms");
			}
			assertTrue(p.rowShown(1) >= before && p.rowShown(1) >= p.rowShown(2), "fades in, from the top");
			before = p.rowShown(1);
		}
		assertEquals(1f, p.rowShown(2));
	}

	@Test
	void reduceMotionAndAPanelWithoutMotionJump() {
		Panel p = panel(true);
		build(p, 1_000, 1);
		assertEquals(ONE + ROW, build(p, 1_010, 2));
		assertEquals(1f, p.rowShown(1));
		p = new Panel(s -> s.length() * 6).header("Rows", null, 0);
		build(p, 1_000, 1);
		assertEquals(ONE + ROW, build(p, 1_010, 2));
	}

	@Test
	void newContentJumps() {
		Panel p = panel(false);
		build(p, 1_000, 1);
		p.resetWidth();
		assertEquals(ONE + ROW, build(p, 1_010, 2));
	}

	@Test
	void aPanelThatWasHiddenComesBackAtItsHeight() {
		Panel p = panel(false);
		build(p, 1_000, 3);
		assertEquals(ONE, build(p, 1_001 + Panel.AWAY_MS, 1));
	}

	@Test
	void aSlowFrameStillMoves() {
		Panel p = panel(false);
		build(p, 1_000, 1);
		assertEquals(ONE, build(p, 1_000 + Panel.AWAY_MS, 2));
	}

	/** The spot is chosen by all the rows there will be, in either look. */
	@Test
	void theRoomIsThatOfAllRowsToCome() {
		for (Look look : java.util.List.of(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)) {
			for (boolean hero : new boolean[] {false, true}) {
				for (boolean implied : new boolean[] {false, true}) {
					Panel p = new Panel(s -> s.length() * 6).header("Rows", null, 0).keepRows(3, hero);
					if (implied) p.titleImplied();
					int room = p.layout(look).roomHeight();
					assertTrue(p.height() < room);
					p.clearRows();
					if (hero) p.hero("12", null);
					for (int i = 0; i < 3; i++) p.row("Label", "Value");
					assertEquals(room, p.layout(look).height(), look + " " + hero + " " + implied);
					assertEquals(room, p.roomHeight());
					p.row("One more", "Value");
					assertEquals(p.layout(look).height(), p.roomHeight(), "never less than it has");
				}
			}
		}
		Panel p = panel(true);
		assertEquals(build(p, 0, 2), p.roomHeight());
	}

	/** The number is 18 px high with its shadow. */
	@Test
	void theBigNumberIsNeverSeenBelowTheStone() {
		Panel p = panel(false);
		p.now(1_000).clearRows();
		p.layout();
		p.now(1_010).clearRows();
		p.hero("120", null);
		p.row("Label", "Value");
		p.layout();
		assertEquals(0f, p.heroShown());
		for (int t = 0; t <= MS; t++) {
			int h = at(p, 1_010 + t);
			if (p.heroShown() > 0f) assertTrue(p.heroY() + Theme.HERO_HEIGHT <= h, "after " + t + " ms");
		}
		assertEquals(1f, p.heroShown());
	}

	/** A title the rows make needless is all there is without them. */
	@Test
	void aPlainPanelWithoutRowsHasItsTitle() {
		Panel p = new Panel(s -> s.length() * 6).header("Splits", "F7", Theme.TEXT_SECONDARY).titleImplied();
		java.util.List<String> texts = new java.util.ArrayList<>();
		p.layout(Look.COMPETITIVE).texts((t, x, y, c) -> texts.add(t));
		assertEquals(java.util.List.of("Splits:", "F7"), texts);
		texts.clear();
		p.row("Boss", "3:40");
		p.layout(Look.COMPETITIVE).texts((t, x, y, c) -> texts.add(t));
		assertEquals(java.util.List.of("Boss:", "3:40"), texts);
	}
}
