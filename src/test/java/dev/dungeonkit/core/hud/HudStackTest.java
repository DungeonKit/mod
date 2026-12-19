package dev.dungeonkit.core.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudStackTest {
	private static final int GAP = 6;

	private static int[] at(HudStack s, int w, int h) {
		s.place(w, h);
		return new int[] {s.x(), s.y()};
	}

	@Test
	void onlyTheUnmovedColumnPositionFlows() {
		assertTrue(HudStack.flows(HudStack.COLUMN));
		assertTrue(HudStack.flows(HudPosition.of(HudAnchor.TOP_LEFT, 4, 4)), "equal by value, e.g. read from a file");
		assertFalse(HudStack.flows(HudPosition.of(HudAnchor.TOP_LEFT, 4, 104)));
		assertTrue(HudStack.flows(HudStack.COLUMN.withScale(1.5f)), "scaled is not moved");
		assertFalse(HudStack.flows(HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4)));
	}

	@Test
	void stacksDownTheColumnWithTheGap() {
		HudStack s = new HudStack(GAP).begin(640, 360);
		assertEquals(4, at(s, 90, 94)[1]);
		assertEquals(4 + 94 + GAP, at(s, 80, 70)[1]);
		assertEquals(4, s.x());
	}

	@Test
	void wrapsToANewColumnBeforeReachingTheChat() {
		// GUI scale 3 on 1080p: 640×360, chat top at 230. Overview 94 + splits 70 fit; score (94) would end at 274.
		HudStack s = new HudStack(GAP).begin(640, 360);
		assertEquals(4, at(s, 90, 94)[1]);
		assertEquals(104, at(s, 100, 70)[1]);
		int[] score = at(s, 85, 94);
		assertEquals(4 + 100 + GAP, score[0], "right of the widest element in the first column");
		assertEquals(4, score[1], "back at the top");
		assertTrue(174 <= 360 - HudStack.CHAT_RESERVE);
	}

	@Test
	void anElementEndingExactlyAtTheChatStillFits() {
		HudStack s = new HudStack(GAP).begin(640, 360);
		at(s, 50, 100); // 4..104, next at 110
		int[] p = at(s, 50, 360 - HudStack.CHAT_RESERVE - 110);
		assertEquals(4, p[0]);
		assertEquals(110, p[1]);
	}

	@Test
	void tooTallForAnyColumnStillGoesAtTheTopOfOne() {
		HudStack s = new HudStack(GAP).begin(480, 140); // 10 px above the chat reserve
		int[] first = at(s, 60, 200);
		assertEquals(4, first[0]);
		assertEquals(4, first[1], "never wraps an empty column");
		int[] second = at(s, 60, 200);
		assertEquals(4 + 60 + GAP, second[0]);
		assertEquals(4, second[1]);
	}

	@Test
	void aColumnReachingUnderTheBossBarStartsBelowIt() {
		// 640 wide: boss bar spans x 229..411. Second column at x 162 would reach x 256.
		HudStack s = new HudStack(GAP).begin(640, 360);
		at(s, 152, 94);
		at(s, 152, 70);
		int[] p = at(s, 94, 94);
		assertEquals(162, p[0]);
		assertEquals(HudStack.BELOW_BOSS_BAR, p[1]);
		assertTrue(p[1] + 94 <= 360 - HudStack.CHAT_RESERVE, "still above the chat");
		// Clear of it (ends at x 229 exactly): starts at the top.
		HudStack t = new HudStack(GAP).begin(640, 360);
		at(t, 152, 94);
		at(t, 152, 70);
		assertEquals(4, at(t, 229 - 162, 94)[1]);
	}

	@Test
	void noRoomForANewColumnContinuesTheLastOnePastTheChat() {
		// 120×140: chat line at y 10. A second column at x 110 wouldn't fit a 100 px element.
		HudStack s = new HudStack(GAP).begin(120, 140);
		int[] first = at(s, 100, 50); // under the boss bar on so narrow a screen: y 24
		int[] p = at(s, 100, 50);
		assertEquals(4, p[0], "same column, never pinned on top of the first");
		assertEquals(first[1] + 50 + GAP, p[1]);
	}

	@Test
	void guiScale4FourthPanelGoesRightOfTheChat() {
		// 480×270: overview, splits and score each take a column; the party panel can't fit a fourth.
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 94, 94);
		at(s, 170, 74);
		int[] score = at(s, 94, 94);
		assertEquals(4 + 94 + GAP + 170 + GAP, score[0]);
		assertEquals(HudStack.BELOW_BOSS_BAR, score[1]);
		int[] party = at(s, 131, 82);
		assertTrue(party[0] >= HudStack.CHAT_WIDTH, "under the score panel it would cover the end of the chat lines");
		assertEquals(score[1] + 94 + GAP, party[1], "just below the score panel");
		assertTrue(party[0] + 131 <= 480 && party[1] + 82 <= 270, "on screen");
	}

	@Test
	void aPanelThatWouldCoverTheCrosshairMovesBesideIt() {
		// 480×270: crosshair at 240,135. A 106 px panel in the second column would end at y 130.
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 112, 94);
		int[] p = at(s, 164, 106);
		assertEquals(480 - HudStack.EDGE - 164, p[0], "too wide for right of the chat: at the screen's edge, so the middle stays free");
		assertEquals(HudStack.BELOW_BOSS_BAR, p[1]);
		int[] next = at(s, 94, 94);
		assertEquals(4 + 112 + GAP, next[0], "the gap it left is used by the next one that fits");
		assertEquals(HudStack.BELOW_BOSS_BAR, next[1]);
	}

	@Test
	void aPanelThatMovesAsideStandsRightOfTheChatIfItFits() {
		// M7 at GUI scale 4: too tall to end above the chat, so it must not stand over it.
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 104, 94);
		int[] splits = at(s, 140, 120);
		assertEquals(HudStack.CHAT_WIDTH, splits[0]);
		assertEquals(HudStack.BELOW_BOSS_BAR, splits[1], "below the effect icons");
		assertEquals(114, at(s, 96, 106)[0]);
		int[] party = at(s, 143, 84);
		assertEquals(240 + HudStack.HOTBAR_HALF_WIDTH, party[0], "right of the hotbar, which it is level with");
		assertEquals(135 + HudStack.CROSSHAIR_CLEARANCE, party[1], "the first spot below the splits, which end at 144");
		int[] fifth = at(s, 101, 48);
		assertEquals(114 + 96 + GAP, fifth[0], "in the room left in the middle");
		assertEquals(HudStack.BELOW_BOSS_BAR, fifth[1]);
	}

	@Test
	void aColumnRightOfTheBossBarLeavesRoomForTheEffectIcons() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 380, 400);
		at(s, 190, 230); // under the boss bar, 389..571
		int[] p = at(s, 100, 200);
		assertEquals(586, p[0], "right of the bar");
		assertEquals(HudStack.BELOW_BOSS_BAR, p[1]);
	}

	@Test
	void theNextPanelContinuesBelowOneThatMovedAside() {
		HudStack s = new HudStack(GAP).begin(640, 360);
		at(s, 200, 220);
		int[] moved = at(s, 160, 150); // at x 210 it would reach the crosshair
		assertEquals(640 / 2 + HudStack.CROSSHAIR_CLEARANCE, moved[0]);
		int[] next = at(s, 100, 40);
		assertEquals(moved[0], next[0]);
		assertEquals(moved[1] + 150 + GAP, next[1]);
	}

	@Test
	void theChatGivesWayBeforeTheHotbarDoes() {
		// 480×270, right half full down to the bottom: only the chat area is left.
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 200, 130);
		at(s, 200, 100);
		at(s, 140, 120);
		int[] p = at(s, 140, 60);
		assertTrue(p[0] < HudStack.CHAT_WIDTH, "in the chat area");
		assertTrue(p[1] + 60 <= 270 - HudStack.HOTBAR_RESERVE || p[0] + 140 <= 240 - HudStack.HOTBAR_HALF_WIDTH,
				"clear of the hotbar: " + p[0] + "," + p[1]);
	}

	@Test
	void longPlayerNamesStillCoverNothingButTheChat() {
		// 16-letter names at GUI scale 4: Teammates and Maxor crystals at their widest, splits as tall as on M7.
		int[][] sizes = {{112, 94}, {164, 118}, {94, 94}, {197, 82}, {179, 46}};
		HudStack s = new HudStack(GAP).begin(480, 270);
		for (int i = 0; i < sizes.length; i++) {
			int w = sizes[i][0], h = sizes[i][1];
			int[] p = at(s, w, h);
			String what = i + ": " + p[0] + "," + p[1];
			assertTrue(p[0] >= 0 && p[1] >= 0 && p[0] + w <= 480 && p[1] + h <= 270, "on screen " + what);
			assertTrue(p[1] + h <= 270 - 49 || p[0] >= 240 + 91 || p[0] + w <= 240 - 91, "hotbar " + what);
		}
	}

	@Test
	void whenNothingFitsThePanelStaysOnScreen() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		for (int i = 0; i < 40; i++) {
			int[] p = at(s, 150, 90);
			assertTrue(p[0] >= 0 && p[1] >= 0 && p[0] + 150 <= 480 && p[1] + 90 <= 270, i + ": " + p[0] + "," + p[1]);
		}
	}

	@Test
	void aNewColumnThatFitsExactlyStillWraps() {
		HudStack s = new HudStack(GAP).begin(4 + 100 + GAP + 100, 140);
		at(s, 100, 50);
		assertEquals(4 + 100 + GAP, at(s, 100, 50)[0]);
	}

	@Test
	void beginStartsOverEachFrame() {
		HudStack s = new HudStack(GAP).begin(640, 360);
		at(s, 90, 94);
		at(s, 90, 94);
		s.begin(640, 360);
		assertEquals(4, at(s, 90, 94)[1]);
		assertEquals(4, s.x());
	}

	@Test
	void guiScale4FitsThreeTallPanelsAboveTheChat() {
		// 1080p at GUI scale 4: 480×270, chat top at 140. Every panel must end above it.
		HudStack s = new HudStack(GAP).begin(480, 270);
		int[][] sizes = {{90, 94}, {100, 70}, {85, 94}};
		int right = 0;
		for (int[] size : sizes) {
			s.place(size[0], size[1]);
			assertTrue(s.y() + size[1] <= 270 - HudStack.CHAT_RESERVE, "ends above the chat");
			right = Math.max(right, s.x() + size[0]);
		}
		assertTrue(right <= 480);
	}

	// A bigger form for a while

	@Test
	void aBiggerFormStaysPutWhenThereIsRoom() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 112, 94);
		at(s, 164, 106);
		at(s, 94, 94);
		s.grow(1, 214, 106);
		assertEquals(4, s.x());
		assertEquals(104, s.y());
	}

	@Test
	void aBiggerFormThatWouldCoverANeighbourGoesBesideIt() {
		// GUI scale 3: score and party sit right of the splits, so the table has no room to its right.
		HudStack s = new HudStack(GAP).begin(640, 360);
		at(s, 112, 94);
		at(s, 164, 106);
		int[] score = at(s, 94, 94), party = at(s, 131, 82);
		s.grow(1, 214, 106);
		assertEquals(party[0] + 131 + GAP, s.x());
		assertEquals(score[1], s.y());
	}

	@Test
	void aBiggerFormMayUseItsOwnOldSpot() {
		// 4 px too tall for where it is; the leftmost free spot is right of the third panel, over part of its own old one.
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 112, 94);
		at(s, 164, 106);
		at(s, 94, 94);
		s.grow(1, 214, 106 + GAP + 4);
		assertEquals(4 + 94 + GAP, s.x());
		assertEquals(104, s.y());
	}

	@Test
	void aBiggerFormSlidesLeftRatherThanOffTheScreen() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 112, 94);
		assertEquals(480 - HudStack.EDGE - 164, at(s, 164, 106)[0]);
		s.grow(1, 230, 106);
		assertEquals(480 - HudStack.EDGE - 230, s.x(), "its right edge keeps the margin");
	}

	@Test
	void aBiggerFormLeavesTheChatWhenAnotherSpotIsFree() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 100, 300);
		at(s, 100, 90); // 310..400, chat from 410
		s.grow(1, 100, 110);
		assertTrue(s.y() + 110 <= 410 || s.x() >= HudStack.CHAT_WIDTH, s.x() + "," + s.y());
	}

	@Test
	void aBiggerFormWithNoFreeSpotStaysOnScreen() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 150, 90);
		at(s, 150, 90);
		s.grow(1, 470, 260);
		assertTrue(s.x() >= 0 && s.y() >= 0 && s.x() + 470 <= 480 && s.y() + 260 <= 270, s.x() + "," + s.y());
	}

	@Test
	void aBiggerFormInTheChatStaysPutWhenNoSpotIsClearOfIt() {
		HudStack s = new HudStack(GAP).begin(440, 270);
		at(s, 110, 200); // taller than the room above the chat
		s.grow(0, 115, 200);
		assertEquals(4, s.x(), "not to the rightmost spot, which is in the chat as well");
		assertEquals(4, s.y());
	}

	@Test
	void aBiggerFormWithoutRoomGoesOverTheChatRatherThanOverAPanel() {
		HudStack s = new HudStack(GAP).begin(440, 270);
		at(s, 110, 100);
		assertEquals(120, at(s, 110, 90)[0]);
		s.grow(0, 130, 120);
		assertEquals(440 - HudStack.EDGE - 130, s.x(), "the rightmost spot");
		assertEquals(HudStack.BELOW_BOSS_BAR, s.y());
	}

	@Test
	void twoBiggerFormsDontCoverEachOther() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 100, 100);
		at(s, 100, 100);
		s.grow(0, 100, 150); // too tall above the second one: below it
		assertEquals(4, s.x());
		assertEquals(216, s.y());
		s.grow(1, 100, 120); // where it is, it would now reach into the first
		assertTrue(s.x() >= 104 || s.y() + 120 <= 216 || s.y() >= 366, s.x() + "," + s.y());
	}

	/** GUI scale 4, floors 1 to 6: nothing is free for 170 px, and its own place is 148 px wide. */
	private static HudStack besideScore() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 100, 94);
		at(s, 148, 72);
		at(s, 96, 106);
		at(s, 146, 84);
		return s;
	}

	@Test
	void theNarrowFormIsTakenWhereOnlyItKeepsOffTheChat() {
		HudStack s = besideScore();
		assertTrue(s.grow(1, 170, 72, 146, 72));
		assertEquals(110, s.x());
		assertEquals(24, s.y());
	}

	/** Not to the first free spot, as if it had started from where the full one was tried. */
	@Test
	void theNarrowFormKeepsItsPlaceIfItFitsThere() {
		HudStack s = besideScore();
		assertTrue(s.grow(1, 170, 72, 146, 36)); // 4,104 is free for it, too
		assertEquals(110, s.x());
		assertEquals(24, s.y());
	}

	@Test
	void theFullFormIsTakenWhereItHasRoom() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		at(s, 100, 94);
		at(s, 148, 72);
		assertFalse(s.grow(1, 170, 72, 146, 72));
		assertEquals(4, s.x());
		assertEquals(104, s.y());
	}

	/** Then narrow has no advantage, and the full one stands where it would without it. */
	@Test
	void theFullFormIsTakenWhereNeitherKeepsOffTheChat() {
		HudStack alone = besideScore();
		alone.grow(1, 170, 72);
		HudStack s = besideScore();
		assertFalse(s.grow(1, 170, 72, 160, 72));
		assertEquals(alone.x(), s.x());
		assertEquals(alone.y(), s.y());
		assertThrows(IndexOutOfBoundsException.class, () -> s.grow(4, 10, 10, 5, 5));
	}

	@Test
	void onlyAPlacedElementCanGrow() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		at(s, 100, 50);
		assertThrows(IndexOutOfBoundsException.class, () -> s.grow(1, 10, 10));
		assertThrows(IndexOutOfBoundsException.class, () -> s.grow(-1, 10, 10));
	}

	// Room for later

	@Test
	void anElementGetsItsSpotByItsRoomAndTheNextOneFollowsItsEdge() {
		for (int h : new int[] {20, 50, 70}) {
			HudStack s = new HudStack(GAP).begin(640, 360);
			s.place(100, h, 70);
			assertEquals(4, s.y());
			assertEquals(74, s.roomEnd());
			assertEquals(4 + h + GAP, at(s, 80, 40)[1], "right below it");
			assertEquals(120, s.roomEnd(), "where it ends when all have grown");
			assertEquals(4 + h + GAP + 40 + GAP, at(s, 80, 40)[1], "and so does the one after that");
			int[] next = at(s, 80, 100);
			assertEquals(110, next[0], "a column is full by the room, not by the height");
			assertEquals(4, next[1]);
		}
	}

	@Test
	void whatStandsBelowTwoFollowsTheLowerOne() {
		// Right of the chat at GUI scale 4: one of 148 px alone in its column, and one below.
		HudStack s = new HudStack(GAP).begin(960, 540);
		s.place(100, 20, 200);
		s.place(60, 190, 190); // below it, up by 180
		assertEquals(30, s.y());
		s.place(60, 10, 10); // no room left: a new column
		assertEquals(110, s.x());
		assertEquals(4, s.y());
	}

	@Test
	void nothingFollowsIntoTheCrosshairOrTheBossBar() {
		// Two columns' worth of width, so that the second stands under the boss bar from y 24.
		HudStack s = new HudStack(GAP).begin(480, 400);
		s.place(300, 20, 202); // 24..226, under the boss bar
		assertEquals(24, s.y());
		s.place(300, 30, 30);
		assertEquals(212, s.y(), "below the crosshair, not at 50");
		assertEquals(262, s.roomEnd());
	}

	@Test
	void aBiggerFormDoesNotMoveWhatFollowed() {
		HudStack s = new HudStack(GAP).begin(960, 540);
		s.place(100, 70, 70);
		at(s, 80, 40);
		s.grow(0, 120, 70);
		assertEquals(4, s.y());
		assertEquals(74, s.roomEnd());
	}

	/** A one-line plain header ends at y 17: what is wider below it must not follow it under the boss bar. */
	@Test
	void nothingFollowsUnderTheBossBar() {
		HudStack s = new HudStack(GAP).begin(480, 400);
		s.place(100, 13, 200); // 4..204, left of the bar
		s.place(200, 30, 30); // reaches under it
		assertEquals(4, s.x());
		assertEquals(HudStack.BELOW_BOSS_BAR, s.y());
	}

	/** 21:9 at GUI scale 4 (640×270, chat top at 140): Splits on M7 is taller than a column; at x 110 it would end 4 px into the chat. */
	@Test
	void aColumnTopThatWouldReachIntoTheChatLooksForASpotClearOfIt() {
		HudStack s = new HudStack(GAP).begin(640, 270);
		assertArrayEquals(new int[] {4, 4}, at(s, 100, 94));
		assertArrayEquals(new int[] {HudStack.CHAT_WIDTH, HudStack.BELOW_BOSS_BAR}, at(s, 148, 120), "right of the chat, not on it");
		assertArrayEquals(new int[] {HudStack.CHAT_WIDTH + 148 + GAP, HudStack.BELOW_BOSS_BAR}, at(s, 96, 60), "the next column starts right of it");
	}

	/** A bigger form with no free spot anywhere isn't drawn over the others: the element keeps its usual size where it stands. */
	@Test
	void aBiggerFormWithNoFreeSpotKeepsTheUsualOne() {
		HudStack s = new HudStack(GAP).begin(480, 270);
		s.place(100, 50);
		s.place(100, 50);
		assertEquals(HudStack.Form.USUAL, s.growOrKeep(1, 470, 260, -1, -1));
		assertArrayEquals(new int[] {4, 4 + 50 + GAP}, new int[] {s.x(), s.y()});
		assertEquals(4 + 50 + GAP + 50, s.roomEnd());
		assertEquals(HudStack.Form.USUAL, s.growOrKeep(1, 470, 260, 300, 260), "nor the narrow one");
		assertArrayEquals(new int[] {4, 4 + 50 + GAP}, new int[] {s.x(), s.y()});
		assertEquals(HudStack.Form.NARROW, s.growOrKeep(1, 470, 260, 100, 60), "the narrow one fits below");
		assertEquals(HudStack.Form.FULL, s.growOrKeep(1, 100, 70, -1, -1));
		assertArrayEquals(new int[] {4, 4 + 50 + GAP}, new int[] {s.x(), s.y()}, "grows where it stands");
	}
}
