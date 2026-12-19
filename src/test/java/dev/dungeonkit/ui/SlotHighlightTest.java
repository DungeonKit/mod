package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SlotHighlightTest {
	@Test
	void onlyTheFirstRankIsFilled() {
		SlotHighlight now = SlotHighlight.ranked(5, 0, Theme.INFO);
		assertEquals(new SlotHighlight(5, Theme.INFO, Theme.tint(Theme.INFO)), now);
		assertTrue(now.filled());
		assertFalse(SlotHighlight.ranked(5, 1, Theme.INFO).filled());
		assertFalse(SlotHighlight.ranked(5, 2, Theme.INFO).filled());
	}

	@Test
	void countedSlotsAreFilledAndSayTheirClicks() {
		SlotHighlight left = SlotHighlight.counted(5, 2, Theme.INFO), right = SlotHighlight.counted(6, -1, Theme.INFO);
		assertEquals("2", left.label());
		assertEquals("-1", right.label(), "the sign says which button, not a colour");
		assertTrue(left.filled());
		assertTrue(right.filled());
		assertNull(SlotHighlight.ranked(5, 0, Theme.INFO).label());
	}

	@Test
	void theLabelStaysOnTheItemAndClearOfTheStackCount() {
		int widest = 12; // "-2" in the vanilla font, its trailing pixel included
		assertTrue(SlotHighlight.labelPlateWidth(widest) <= SlotHighlight.ITEM);
		assertTrue(SlotHighlight.LABEL_PLATE_HEIGHT <= 9, "vanilla draws the count from 9px down");
	}

	@Test
	void laterRanksAreFainterInTheSameColour() {
		int next = SlotHighlight.ranked(5, 1, Theme.INFO).outline(), later = SlotHighlight.ranked(5, 2, Theme.INFO).outline();
		assertEquals(Theme.rgb(Theme.INFO), Theme.rgb(next));
		assertEquals(Theme.rgb(Theme.INFO), Theme.rgb(later));
		assertTrue(next >>> 24 > later >>> 24);
		assertTrue(Theme.INFO >>> 24 > next >>> 24);
	}

	/** Average colours of the 26.3 stained glass textures over a slot's grey, measured in game. */
	private static final int[] PANES = {0xC0C0C0, 0xAE8563, 0x9D6EAE, 0x7A91AE, 0xB4B463, 0x85A957, 0xBA8597, 0x8F8F8F,
			0xA8A8A8, 0x6E8591, 0x85689D, 0x636E9D, 0x7A6E63, 0x7A8563, 0x916363, 0x747474};

	private static final int RED_PANE = 0x916363;
	/** The slot's own colour, under the outline: the pane ends inside it. */
	private static final int SLOT_GREY = 0x8B8B8B;

	@Test
	void theMarkToClickNowStandsOutOnEveryPane() {
		SlotHighlight now = SlotHighlight.ranked(5, 0, Theme.INFO);
		for (int pane : PANES) {
			int line = Contrast.over(now.line(), pane);
			assertTrue(Contrast.ratio(Theme.INFO, line) >= 3, "outline against its dark line on " + Integer.toHexString(pane));
		}
		assertNotEquals(0, SlotHighlight.counted(5, 2, Theme.INFO).line());
	}

	/** Only "Click in order" has next and later, and its open panes are red. */
	@Test
	void nextAndLaterShowOnARedPaneEachQuieterThanTheOneBefore() {
		double now = outlineOnItsLine(0, RED_PANE), next = outlineOnItsLine(1, RED_PANE),
				later = outlineOnItsLine(2, RED_PANE);
		assertTrue(next >= 3, "next: " + next);
		assertTrue(later >= 2.4, "later: " + later);
		assertTrue(now >= 1.4 * next && next >= 1.4 * later, now + ", " + next + ", " + later);
	}

	private static double outlineOnItsLine(int rank, int pane) {
		SlotHighlight h = SlotHighlight.ranked(5, rank, Theme.INFO);
		return Contrast.ratio(Contrast.over(h.outline(), SLOT_GREY), Contrast.over(h.line(), pane));
	}

	@Test
	void aClickCountIsReadableOnEveryPane() {
		SlotHighlight h = SlotHighlight.counted(5, 2, Theme.INFO);
		for (int pane : PANES) {
			int plate = Contrast.over(Theme.BG_PANEL, Contrast.over(h.fill(), pane));
			assertTrue(Contrast.ratio(Theme.TEXT_PRIMARY, plate) >= 4.5, "label on " + Integer.toHexString(pane));
		}
	}
}
