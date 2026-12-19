package dev.dungeonkit.ui.draw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.DotShape;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DrawGeometryTest {
	private static final int FILL = 0x11223344, BORDER = 0x55667788, C = 0x7F5EEAD4;

	/** Records every pixel each fill covers, counting overlaps. */
	private static final class Canvas implements DrawGeometry.FillSink {
		final Map<Long, Integer> colour = new HashMap<>();
		final Map<Long, Integer> hits = new HashMap<>();
		int fills;

		@Override
		public void fill(int x0, int y0, int x1, int y1, int argb) {
			fills++;
			for (int x = x0; x < x1; x++) {
				for (int y = y0; y < y1; y++) {
					long k = key(x, y);
					colour.put(k, argb);
					hits.merge(k, 1, Integer::sum);
				}
			}
		}

		Integer at(int x, int y) {
			return colour.get(key(x, y));
		}

		boolean noOverlap() {
			return hits.values().stream().allMatch(n -> n == 1);
		}

		static long key(int x, int y) {
			return ((long) x << 32) ^ (y & 0xFFFFFFFFL);
		}
	}

	// slot mark

	/** The item is at (10, 20), so the 18 px cell starts at (9, 19). */
	private static Canvas slotMark(int fill) {
		Canvas c = new Canvas();
		DrawGeometry.slotMark(c, 10, 20, fill, BORDER, C);
		return c;
	}

	@Test
	void slotMarkIsCutLikeEverySlabAndStaysInItsCell() {
		Canvas c = slotMark(FILL);
		int l = 9, t = 19, r = 26, b = 36;
		for (int i = 1; i <= 16; i++) {
			assertEquals(BORDER, c.at(l + i, t), "top " + i);
			assertEquals(BORDER, c.at(l + i, b), "bottom " + i);
			assertEquals(BORDER, c.at(l, t + i), "left " + i);
			assertEquals(BORDER, c.at(r, t + i), "right " + i);
		}
		for (int x : new int[] {l, r}) {
			for (int y : new int[] {t, b}) {
				int in = x == l ? 1 : -1, down = y == t ? 1 : -1;
				assertEquals(null, c.at(x, y), "corner cut by 1 px");
				assertEquals(BORDER, c.at(x + in, y));
				assertEquals(BORDER, c.at(x, y + down));
			}
		}
		assertEquals(18 * 18 - 4, c.colour.size(), "nothing outside the cell");
		assertEquals(FILL, c.at(18, 28));
	}

	@Test
	void theDarkLineFollowsTheOutlineButStaysOffTheStackCount() {
		Canvas c = slotMark(FILL);
		int last = SlotHighlight.ITEM - 1;
		for (int i = 1; i < last; i++) {
			assertEquals(C, c.at(10 + i, 20), "top " + i);
			assertEquals(C, c.at(10, 20 + i), "left " + i);
		}
		assertEquals(C, c.at(11, 21), "inside the cut corner");
		assertEquals(C, c.at(10 + last - 1, 21));
		assertEquals(C, c.at(11, 20 + last - 1));
		assertEquals(C, c.at(10 + last, 28), "right side, down to the count");
		assertEquals(C, c.at(13, 20 + last), "bottom, up to the count");
		// Vanilla draws the count from 9px down, right-aligned; "64" is 12px wide and ends on the item's last pixel.
		for (int x = 4; x <= last; x++) {
			for (int y = 9; y <= last; y++) assertTrue(!Integer.valueOf(C).equals(c.at(10 + x, 20 + y)), x + "," + y);
		}
		assertEquals(FILL, c.at(12, 22), "1px thick");
	}

	// world label

	@Test
	void labelPlateIsStoneAllRoundWithoutAFootInTheLabelsColour() {
		Canvas c = new Canvas();
		DrawGeometry.labelPlate(c, 6, FILL); // "1": 5 px and its gap, at (0, 0)
		// Vanilla draws the stone right behind the text itself, (-1, -1) .. (6, 9): nothing here may lie on that.
		for (int x = -1; x < 6; x++) {
			for (int y = -1; y < 9; y++) assertEquals(null, c.at(x, y), "left to the text's own background");
			assertEquals(FILL, c.at(x, -2), "stone on top, nothing lit");
			assertEquals(FILL, c.at(x, 9), "stone below, no line in the label's colour");
		}
		for (int y = -1; y < 9; y++) {
			assertEquals(FILL, c.at(-3, y));
			assertEquals(FILL, c.at(-2, y));
			assertEquals(FILL, c.at(6, y));
			assertEquals(FILL, c.at(7, y));
		}
		for (int x : new int[] {-3, 7}) {
			assertEquals(null, c.at(x, -2), "cut corner");
			assertEquals(null, c.at(x, 9), "cut corner");
		}
		assertEquals(null, c.at(-4, 3));
		assertEquals(null, c.at(8, 3));
		assertEquals(null, c.at(2, -3));
		assertEquals(null, c.at(2, 10));
		assertTrue(c.noOverlap(), "parts in one plane must not overlap: the game may draw them in any order");
	}

	@Test
	void theFlatLabelPlateIsARectangleAroundTheTextsOwnBackground() {
		Canvas c = new Canvas();
		DrawGeometry.flatLabelPlate(c, 6, FILL);
		for (int x = -4; x <= 8; x++) {
			for (int y = -3; y <= 10; y++) {
				boolean plate = x >= -3 && x < 8 && y >= -2 && y < 10, text = x >= -1 && x < 6 && y >= -1 && y < 9;
				assertEquals(plate && !text ? Integer.valueOf(FILL) : null, c.at(x, y), x + "," + y);
			}
		}
		assertTrue(c.noOverlap());
	}

	// slider

	@Test
	void sliderKnobStaysOnItsTrack() {
		Rect track = new Rect(100, 50, 40, 12);
		assertEquals(100, DrawGeometry.sliderKnobX(track, 0f));
		assertEquals(135, DrawGeometry.sliderKnobX(track, 1f), "5 px wide, ends with the track");
		assertEquals(118, DrawGeometry.sliderKnobX(track, 0.5f));
		assertEquals(135, DrawGeometry.sliderKnobX(track, 1.5f));
		assertEquals(new Rect(100, 53, 40, 5), DrawGeometry.sliderGroove(track), "in the middle, 3 px of it open");
	}

	// HUD editor: selection brackets and guides

	@Test
	void bracketsHoldTheFourCornersAndLeaveTheSidesOpen() {
		Canvas c = new Canvas();
		DrawGeometry.brackets(c, 10, 20, 60, 40, BORDER, FILL);
		int r = 69, b = 59;
		for (int i = 0; i < 8; i++) {
			assertEquals(BORDER, c.at(10 + i, 20), "top left, along " + i);
			assertEquals(BORDER, c.at(r - i, 21), "top right, 2 px thick " + i);
			assertEquals(BORDER, c.at(11, 20 + i), "top left, down " + i);
			assertEquals(FILL, c.at(10 + i, b), "bottom left " + i);
			assertEquals(FILL, c.at(r, b - i), "bottom right, up " + i);
		}
		for (int x = 18; x <= 61; x++) assertEquals(null, c.at(x, 20), "open top " + x);
		for (int y = 28; y <= 51; y++) assertEquals(null, c.at(10, y), "open side " + y);
		assertEquals(null, c.at(12, 22), "nothing over the element");
		assertEquals(4 * (8 * 2 + 6 * 2), c.colour.size());
		assertTrue(c.noOverlap());
	}

	/** An element at scale 0.5 is small: the arms get shorter, so it never looks like a closed frame. */
	@Test
	void bracketsOfASmallElementStayOpen() {
		Canvas c = new Canvas();
		DrawGeometry.brackets(c, 0, 0, 30, 15, BORDER, FILL);
		assertEquals(BORDER, c.at(4, 0));
		assertEquals(null, c.at(5, 0));
		assertEquals(null, c.at(0, 7), "open in the middle of the short side");
		assertTrue(c.noOverlap());
		Canvas none = new Canvas();
		DrawGeometry.brackets(none, 0, 0, 5, 40, BORDER, FILL);
		assertEquals(0, none.fills);
	}

	@Test
	void aGuideGlowsAndHasANotchAtBothEndsOfTheScreen() {
		Canvas v = new Canvas();
		DrawGeometry.guide(v, 100, 50, true, BORDER, FILL);
		for (int y = 0; y < 50; y++) assertEquals(BORDER, v.at(100, y), "line " + y);
		assertEquals(FILL, v.at(99, 25));
		assertEquals(FILL, v.at(101, 25));
		for (int end : new int[] {0, 49}) {
			int in = end == 0 ? 1 : -1;
			assertEquals(BORDER, v.at(98, end));
			assertEquals(BORDER, v.at(102, end));
			assertEquals(null, v.at(97, end));
			assertEquals(BORDER, v.at(99, end + in));
			assertEquals(null, v.at(98, end + in), "points inwards");
			assertEquals(FILL, v.at(99, end + 2 * in));
		}
		assertTrue(v.noOverlap());

		Canvas h = new Canvas();
		DrawGeometry.guide(h, 30, 80, false, BORDER, FILL);
		assertEquals(v.colour.size() + 30 * 3, h.colour.size(), "the same shape, longer");
		assertEquals(BORDER, h.at(79, 30));
		assertEquals(BORDER, h.at(0, 32));
		assertEquals(FILL, h.at(40, 29));
		assertTrue(h.noOverlap());
	}

	// rounded fill

	@Test
	void roundedFillCutsCornersWithoutOverlap() {
		Canvas c = new Canvas();
		DrawGeometry.roundedFill(c, 0, 0, 5, 3, FILL); // a 3px progress bar
		assertEquals(5 * 3 - 4, c.colour.size());
		assertEquals(null, c.at(0, 0));
		assertEquals(null, c.at(4, 2));
		assertEquals(FILL, c.at(0, 1));
		assertTrue(c.noOverlap());
	}

	@Test
	void roundedFillBelowThreeIsAPlainRectangleAndEmptyIsNothing() {
		Canvas c = new Canvas();
		DrawGeometry.roundedFill(c, 0, 0, 2, 3, FILL); // a bar's first 2 filled pixels
		assertEquals(6, c.colour.size());
		Canvas none = new Canvas();
		DrawGeometry.roundedFill(none, 0, 0, 0, 3, FILL);
		DrawGeometry.roundedFill(none, 0, 0, 4, 0, FILL);
		DrawGeometry.roundedFill(none, 0, 0, -1, 3, FILL);
		assertEquals(0, none.fills);
	}

	// progress bar

	private static final int TIP = 0xFFFFFFFF, TRACK = 0x1AFFFFFF;

	private static Canvas bar(int w, double fraction) {
		Canvas c = new Canvas();
		DrawGeometry.bar(c, 10, 20, w, 3, fraction, TIP, TRACK);
		return c;
	}

	/** How many pixels of the middle line are not track. */
	private static int filled(Canvas c, int w) {
		int n = 0;
		for (int x = 10; x < 10 + w; x++) if (c.at(x, 21) != TRACK) n++;
		return n;
	}

	@Test
	void barCutsItsFourCornersAtEveryFill() {
		for (double f : new double[] {0, 0.01, 0.1, 3 / 7.0, 0.99, 1}) {
			Canvas c = bar(90, f);
			assertEquals(90 * 3 - 4, c.colour.size(), "fraction " + f);
			assertTrue(c.noOverlap(), "fraction " + f);
			for (int x : new int[] {10, 99}) for (int y : new int[] {20, 22}) assertEquals(null, c.at(x, y));
		}
	}

	@Test
	void barFillsFromTheLeftInOneFlatColour() {
		Canvas c = bar(90, 0.5);
		assertEquals(45, filled(c, 90));
		assertEquals(TIP, c.at(10, 21));
		assertEquals(TIP, c.at(30, 21), "flat: no gradient");
		assertEquals(TIP, c.at(54, 21));
		assertEquals(TRACK, c.at(55, 21));
	}

	@Test
	void barShowsTheFirstBitAndIsFullOnlyWhenDone() {
		assertEquals(0, filled(bar(90, 0), 90));
		assertEquals(1, filled(bar(90, 0.001), 90));
		assertEquals(89, filled(bar(90, 0.999), 90));
		assertEquals(90, filled(bar(90, 1), 90));
	}

	// slab

	@Test
	void slabCutsItsCornersByOnePixelLikeTheGamesTooltip() {
		Canvas c = new Canvas();
		DrawGeometry.slab(c, 10, 20, 12, 9, FILL, BORDER);
		for (int x : new int[] {10, 21}) {
			for (int y : new int[] {20, 28}) assertEquals(null, c.at(x, y), x + "," + y);
		}
		assertEquals(12 * 9 - 4, c.colour.size(), "every other pixel");
		assertTrue(c.noOverlap(), "one border, nothing laid over it");
		assertEquals(BORDER, c.at(11, 20));
		assertEquals(BORDER, c.at(10, 21));
		assertEquals(BORDER, c.at(20, 28));
		assertEquals(BORDER, c.at(21, 27));
		assertEquals(FILL, c.at(11, 21), "the fill starts right inside the border: nothing lit");
		assertEquals(FILL, c.at(20, 27), "and ends there: nothing shaded");
	}

	/** The game keeps an object for every fill, also for one that can't be seen. */
	@Test
	void whatIsTransparentIsNotDrawn() {
		Canvas frame = new Canvas();
		DrawGeometry.slab(frame, 0, 0, 12, 9, 0, BORDER);
		assertEquals(4, frame.fills, "a frame is its edge and nothing else");
		Canvas gone = new Canvas();
		DrawGeometry.slab(gone, 0, 0, 12, 9, 0x00112233, 0x00445566);
		DrawGeometry.guide(gone, 5, 40, false, 0x00112233, 0);
		assertEquals(0, gone.fills);
	}

	@Test
	void aSquareSlabIsAWholeFrameWithoutOverlap() {
		Canvas c = new Canvas();
		DrawGeometry.slab(c, 10, 20, 12, 9, FILL, BORDER, true);
		assertEquals(12 * 9, c.colour.size(), "every pixel, the corners too");
		assertTrue(c.noOverlap());
		for (int x : new int[] {10, 21}) {
			for (int y : new int[] {20, 28}) assertEquals(BORDER, c.at(x, y), "corner " + x + "," + y);
		}
		assertEquals(FILL, c.at(11, 21));
		assertEquals(FILL, c.at(20, 27));
		Canvas cut = new Canvas();
		DrawGeometry.slab(cut, 10, 20, 12, 9, FILL, BORDER, false);
		Canvas plain = new Canvas();
		DrawGeometry.slab(plain, 10, 20, 12, 9, FILL, BORDER);
		assertEquals(plain.colour, cut.colour, "not square is the cut slab");
		Canvas small = new Canvas();
		DrawGeometry.slab(small, 0, 0, 2, 9, FILL, BORDER, true);
		assertEquals(0, small.fills);
	}

	@Test
	void aSolidRuleIsOneLine() {
		Canvas c = new Canvas();
		DrawGeometry.rule(c, 11, 31, 5, C, false);
		assertEquals(1, c.fills);
		assertEquals(20, c.colour.size());
		assertEquals(C, c.at(11, 5));
		assertEquals(C, c.at(30, 5));
	}

	@Test
	void aDottedRuleIsAPixelOnAPixelOffWithAGapAtBothEnds() {
		Canvas c = new Canvas();
		DrawGeometry.rule(c, 11, 31, 5, C, true);
		assertEquals(null, c.at(11, 5), "a gap next to the start");
		assertEquals(C, c.at(12, 5), "the first dot one pixel in");
		assertEquals(null, c.at(13, 5));
		assertEquals(C, c.at(14, 5));
		assertEquals(null, c.at(30, 5), "a gap at the end");
		for (int x = 11; x < 31; x++) assertEquals((x - 12) % 2 == 0 && x < 30 ? C : null, c.at(x, 5), "x " + x);
		assertEquals(9, c.colour.size(), "whole pixels, one row");
		assertTrue(c.noOverlap());
		Canvas none = new Canvas();
		DrawGeometry.rule(none, 11, 31, 5, 0x00FFFFFF, true);
		DrawGeometry.rule(none, 11, 11, 5, C, true);
		DrawGeometry.rule(none, 11, 12, 5, C, true);
		assertEquals(0, none.fills, "nothing for a clear colour or no room");
	}

	@Test
	void slabTooSmallForItsCornersDrawsNothing() {
		Canvas c = new Canvas();
		DrawGeometry.slab(c, 0, 0, 2, 20, FILL, BORDER);
		DrawGeometry.slab(c, 0, 0, 20, 2, FILL, BORDER);
		assertEquals(0, c.fills);
	}

	@Test
	void theUnitStandsOnTheBigNumbersBaseline() {
		assertEquals(22 + 2 * 7, DrawGeometry.heroUnitY(22) + 7, "7 px from a line's top to its baseline, twice that at 2x");
	}

	// layout helpers

	@Test
	void dotAndNotePositions() {
		assertEquals(102, DrawGeometry.dotY(100)); // (10 - 1 - 4) / 2 = 2: centred on the 9px glyph cell
		assertEquals(100 - 20 - Theme.NOTE_GAP - 15, DrawGeometry.noteX(100, 20, 15));
	}

	/** The card is its text with 5 px above and below (6 at the sides), with or without a body; no sigil sets its height. */
	@Test
	void toastPartsAreCentredInTheCard() {
		assertEquals(28, DrawGeometry.toastHeight(true));
		assertEquals(18, DrawGeometry.toastHeight(false));
		assertEquals(5, DrawGeometry.toastTitleY(true), "two lines of 9 px with 1 px between them");
		assertEquals(5, DrawGeometry.toastTitleY(false));
		assertEquals(Theme.PAD_X, Toasts.TEXT_X, "the text starts at the padding, nothing before it");
	}

	@Test
	void alertTitleIsCentredOnItsLineWhenItIsSmaller() {
		assertEquals(100, DrawGeometry.alertTitleY(100, Theme.DISPLAY_SCALE));
		assertEquals(104, DrawGeometry.alertTitleY(100, 1f), "8 px of text in the room of 16");
	}

	@Test
	void theTooltipOfAFocusedControlNeverLiesOnItOrItsBrackets() {
		Rect top = new Rect(300, 20, 60, 18), foot = new Rect(300, 210, 60, 18);
		int out = dev.dungeonkit.ui.SelectionFrame.OUT;
		assertTrue(DrawGeometry.tooltipY(top, 30, 240) >= top.bottom() + out);
		assertTrue(DrawGeometry.tooltipY(foot, 30, 240) + 30 <= foot.y() - out, "no room below");
		assertEquals(300, DrawGeometry.tooltipX(top, 80, 400), "in line with it");
		assertEquals(360 - 200, DrawGeometry.tooltipX(top, 200, 400), "in line with its right edge when the left one runs out");
		assertEquals(0, DrawGeometry.tooltipX(top, 500, 400));
	}

	@Test
	void theTooltipOfAFocusedSwitchAtTheWindowsRightEdgeStaysInTheWindow() {
		Rect window = new Rect(240, 10, 480, 520), toggle = new Rect(669, 50, 24, 10); // classic screen, GUI scale 2
		int w = 185;
		int x = DrawGeometry.tooltipX(toggle, w, window.right());
		assertEquals(toggle.right(), x + w, "ends with the switch");
		assertTrue(x >= window.x() && x + w <= window.right());
		Rect left = new Rect(260, 50, 24, 10);
		assertEquals(260, DrawGeometry.tooltipX(left, w, window.right()), "room enough: starts with it, as before");
	}

	@Test
	void tooltipFlipsAtScreenEdgesAndNeverGoesNegative() {
		assertEquals(50 + Theme.TOOLTIP_OFFSET, DrawGeometry.tooltipX(50, 100, 400));
		assertEquals(350 - Theme.TOOLTIP_OFFSET - 100, DrawGeometry.tooltipX(350, 100, 400), "flipped left");
		assertEquals(0, DrawGeometry.tooltipX(60, 300, 320), "wider than both sides: pinned to the left edge");
		assertEquals(392 - 100, DrawGeometry.tooltipX(392 - 100 - Theme.TOOLTIP_OFFSET, 100, 400),
				"exactly fitting stays on the right");
		assertEquals(20 + Theme.TOOLTIP_OFFSET, DrawGeometry.tooltipY(20, 30, 240));
		assertEquals(230 - Theme.TOOLTIP_OFFSET - 30, DrawGeometry.tooltipY(230, 30, 240), "flipped above");
		assertEquals(0, DrawGeometry.tooltipY(5, 300, 240));
	}

	@Test
	void switchKnobTravelsTheTrackAndClamps() {
		Rect track = new Rect(100, 50, 22, 10);
		assertEquals(6, DrawGeometry.knobSize(track), "clear of the slab's shade line");
		assertEquals(102, DrawGeometry.knobX(track, 0f), "off: left inset");
		assertEquals(114, DrawGeometry.knobX(track, 1f), "on: right edge minus inset");
		assertEquals(108, DrawGeometry.knobX(track, 0.5f));
		assertEquals(102, DrawGeometry.knobX(track, -0.3f), "never leaves the track");
		assertEquals(114, DrawGeometry.knobX(track, 1.4f));
		Rect tiny = new Rect(0, 0, 3, 10);
		assertEquals(DrawGeometry.KNOB_INSET, DrawGeometry.knobX(tiny, 1f), "no travel when the knob fills it");
	}

	// row dots

	/** The dot's pixels as a 4x4 picture, '#' for set; at (10, 20). */
	private static String dot(DotShape shape) {
		Canvas c = new Canvas();
		DrawGeometry.dot(c, 10, 20, shape, C);
		assertTrue(c.noOverlap(), shape + " overlaps itself");
		StringBuilder b = new StringBuilder();
		for (int y = 19; y <= 24; y++) {
			for (int x = 9; x <= 14; x++) b.append(c.at(x, y) == null ? '.' : '#');
			b.append('\n');
		}
		return b.toString();
	}

	@Test
	void aSolidDotIsTheWholeSquare() {
		assertEquals("""
				......
				.####.
				.####.
				.####.
				.####.
				......
				""", dot(DotShape.SOLID));
	}

	@Test
	void aRingIsHollowLikeAnOutlinedBox() {
		assertEquals("""
				......
				.####.
				.#..#.
				.#..#.
				.####.
				......
				""", dot(DotShape.RING));
	}

	@Test
	void aBandedDotHasItsSidesAndABarAcrossTheMiddle() {
		assertEquals("""
				......
				.#..#.
				.####.
				.####.
				.#..#.
				......
				""", dot(DotShape.BAND));
	}

	@Test
	void anInvisibleDotDrawsNothing() {
		Canvas c = new Canvas();
		for (DotShape s : DotShape.values()) DrawGeometry.dot(c, 0, 0, s, 0x00FFFFFF);
		assertEquals(0, c.fills);
	}
}
