package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** What the HUD editor draws around the panels: header, marks, name tag. Text is 6 px a letter, vanilla's widest. */
class EditorChromeTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;
	private static final Rect PANEL = new Rect(100, 60, 110, 70);

	private final EditorChrome chrome = chrome(false, 480, 270);

	private static EditorChrome chrome(boolean reduceMotion, int w, int h) {
		EditorChrome c = new EditorChrome(UiPrefs.fixed(reduceMotion, false), WIDTH);
		c.layout(w, h);
		return c;
	}

	// Header

	/** 1080p at GUI scale 2, 3 and 4: the whole brand and the hint, side by side, centred. */
	@Test
	void theHeaderHasBrandAndHint() {
		for (int w : new int[] {960, 640, 480}) {
			EditorChrome c = chrome(false, w, 270);
			Rect h = c.header();
			assertTrue(c.wordmark() && c.hintShown(), "at " + w);
			assertEquals(8, h.y());
			assertEquals(Brand.HEIGHT, h.h());
			assertTrue(Math.abs(h.x() - (w - h.right())) <= 1, "centred: " + h);
			assertEquals(h.x() + Brand.TEXT_X + WIDTH.applyAsInt(Brand.DUNGEON) * 2, c.kitX());
			assertTrue(c.seamX() >= c.kitX() + WIDTH.applyAsInt(Brand.KIT) * 2 + Theme.PAD_Y, "the seam is clear of the wordmark");
			assertEquals(c.seamX() + 1 + Theme.PAD_X, c.hintX());
			for (boolean keys : new boolean[] {false, true}) {
				assertEquals(EditorChrome.HINT_LINES, EditorChrome.hints(keys).size());
				for (String line : EditorChrome.hints(keys)) {
					assertFalse(line.isBlank());
					assertTrue(c.hintX() + WIDTH.applyAsInt(line) + Theme.PAD_X <= h.right(), line);
				}
			}
			assertTrue(h.x() >= EditorChrome.MARGIN, "on screen at " + w);
		}
	}

	/** The smallest window the game has: the name gives way, the hint and the mark stay. */
	@Test
	void theWordmarkGivesWayInANarrowWindow() {
		EditorChrome c = chrome(false, 320, 240);
		assertFalse(c.wordmark());
		assertTrue(c.hintShown());
		assertTrue(c.header().x() >= EditorChrome.MARGIN && c.header().right() <= 320 - EditorChrome.MARGIN, "" + c.header());
		assertTrue(c.seamX() >= c.header().x() + Brand.MARK_X + Theme.SIGIL + Theme.PAD_Y, "the seam is clear of the mark");
	}

	/** A resource pack with a wide font: never wider than the screen. */
	@Test
	void theHintGivesWayWhenEvenThatIsTooWide() {
		EditorChrome c = new EditorChrome(UiPrefs.fixed(false, false), s -> s.length() * 9);
		c.layout(320, 240);
		assertFalse(c.hintShown());
		assertTrue(c.wordmark(), "there is room for the name then");
		assertTrue(c.header().x() >= EditorChrome.MARGIN);
	}

	@Test
	void theHeaderKeepsItsMarginAtEveryWidth() {
		for (int w = 320; w <= 960; w++) {
			Rect h = chrome(false, w, 270).header();
			assertTrue(h.x() >= EditorChrome.MARGIN && h.right() <= w - EditorChrome.MARGIN, "at " + w + ": " + h);
		}
	}

	@Test
	void theHintIsTwoLinesInTheMiddleOfTheHeader() {
		Rect h = chrome.header();
		assertEquals(2, EditorChrome.HINT_LINES);
		assertNotEquals(EditorChrome.hints(false), EditorChrome.hints(true));
		assertEquals(Theme.LINE_HEIGHT, chrome.hintY(1) - chrome.hintY(0));
		int above = chrome.hintY(0) - h.y(), below = h.bottom() - (chrome.hintY(1) + 8);
		assertEquals(above, below);
		assertTrue(above >= Theme.PAD_Y);
	}

	@Test
	void theHeaderIsLaidOutOncePerSize() {
		Rect h = chrome.header();
		chrome.layout(480, 270);
		assertSame(h, chrome.header());
		chrome.layout(640, 360);
		assertNotEquals(h, chrome.header());
	}

	/** The header can lie on a panel in the top left column: it lets you see the one you are working on. */
	@Test
	void theHeaderStepsAsideForAnElementUnderIt() {
		Rect h = chrome.header();
		assertTrue(chrome.covers(new Rect(h.x() - 50, h.y(), 51, 10)));
		assertFalse(chrome.covers(new Rect(h.x() - 50, h.y(), 50, 10)), "only beside it");
		assertFalse(chrome.covers(new Rect(h.right(), h.y(), 50, 10)), "only right of it");
		assertFalse(chrome.covers(new Rect(h.x(), h.bottom(), 50, 10)), "only below it");
		assertFalse(chrome.covers(null));

		assertEquals(1f, chrome.headerAlpha(false, 1_000));
		chrome.headerAlpha(true, 2_000);
		float mid = chrome.headerAlpha(true, 2_050);
		assertTrue(mid < 1f && mid > EditorChrome.ASIDE, "eases: " + mid);
		assertEquals(EditorChrome.ASIDE, chrome.headerAlpha(true, 3_000), 1e-6f);
		chrome.headerAlpha(false, 4_000);
		assertEquals(1f, chrome.headerAlpha(false, 5_000), "and comes back");
		assertEquals(EditorChrome.ASIDE, chrome(true, 480, 270).headerAlpha(true, 0), 1e-6f, "at once with Reduce motion");
	}

	/** At GUI scale 4 the header lies on the first column: it goes out of the way of whoever has begun to work. */
	@Test
	void theHeaderStepsAsideForWorkNearIt() {
		Rect h = chrome.header();
		HudEditor e = new HudEditor(List.of(box("under", h.x(), 10), box("away", 300, 200)), new HudPositions(() -> { }));
		e.frame(480, 270, 1f, 4);
		e.size("under", 60, 30);
		e.size("away", 60, 30);
		assertFalse(chrome.aside(e, 0), "open, with the hint to read");
		e.hover(h.x() + 1, 11);
		assertTrue(chrome.aside(e, 0), "the mouse is on the panel under it");
		e.hover(310, 210);
		assertFalse(chrome.aside(e, 0));
		e.press(310, 210);
		assertTrue(chrome.aside(e, 0), "something is selected and a panel is under it");
		e.drag(h.x() + 200, 210, false);
		e.release();
		e.press(200, 100); // nothing there
		assertFalse(chrome.aside(e, 0), "the selection is gone");
		e.hover(200, 100);
		e.selectNext(1);
		assertTrue(chrome.aside(e, 0), "selected by key");
	}

	/** At GUI scale 4 the header leaves the top row once its hint has had time to be read. */
	@Test
	void theHeaderStepsAsideOnAnyPanelOnceTheHintHadItsTime() {
		Rect h = chrome.header();
		HudEditor e = new HudEditor(List.of(box("under", h.x(), 10)), new HudPositions(() -> { }));
		e.frame(480, 270, 1f, 4);
		e.size("under", 60, 30);
		assertFalse(chrome.aside(e, 10_000), "the first frame: the hint is there to be read");
		assertFalse(chrome.aside(e, 10_000 + EditorChrome.HINT_READ_MS - 1));
		assertTrue(chrome.aside(e, 10_000 + EditorChrome.HINT_READ_MS), "read by now, and a panel is under it");
	}

	@Test
	void theHeaderStaysWhenNoPanelIsUnderIt() {
		HudEditor e = new HudEditor(List.of(box("away", 300, 200)), new HudPositions(() -> { }));
		e.frame(480, 270, 1f, 4);
		e.size("away", 60, 30);
		e.selectNext(1);
		assertFalse(chrome.aside(e, 0));
		assertFalse(chrome.aside(e, 60_000), "however long it is open");
	}

	private static HudElement box(String id, int x, int y) {
		return new HudElement() {
			@Override
			public String id() {
				return id;
			}

			@Override
			public String name() {
				return id;
			}

			@Override
			public HudPosition defaultPosition() {
				return HudPosition.of(HudAnchor.TOP_LEFT, x, y);
			}

			@Override
			public boolean enabled() {
				return true;
			}

			@Override
			public Panel preview() {
				return null;
			}

			@Override
			public Panel live() {
				return null;
			}
		};
	}

	// Hover and selection

	/** One pair of brackets: it closes in on a button just as it does on an element. */
	@Test
	void theBracketsCloseInOnAButtonToo() {
		int out = EditorChrome.SELECT_OUT, from = out + EditorChrome.SELECT_FROM;
		chrome.selectionFrame("a", PANEL, 0);
		Rect button = new Rect(150, 230, 60, 18);
		assertEquals(around(button, from), chrome.selectionFrame(1, button, 1_000));
		assertEquals(around(button, out), chrome.selectionFrame(1, button, 1_120));
		assertTrue(out * 2 <= Theme.SECTION_GAP, "clear of the next button");
	}

	@Test
	void theHoverFrameLightsUpForEachElementAnew() {
		assertEquals(0f, chrome.hoverGlow("a", 1_000));
		float mid = chrome.hoverGlow("a", 1_060);
		assertTrue(mid > 0.5f && mid < 1f, "eases out: " + mid);
		assertEquals(1f, chrome.hoverGlow("a", 1_120));
		assertEquals(0f, chrome.hoverGlow("b", 1_200), "another element starts again");
		assertEquals(1f, chrome.hoverGlow("b", 1_400));
		assertEquals(0f, chrome.hoverGlow(null, 1_500));
		assertEquals(0f, chrome.hoverGlow("b", 1_600), "so does coming back");
		assertEquals(1f, chrome(true, 480, 270).hoverGlow("a", 0), "Reduce motion");
	}

	@Test
	void theBracketsCloseInOnTheSelection() {
		int out = EditorChrome.SELECT_OUT, from = out + EditorChrome.SELECT_FROM;
		assertEquals(around(PANEL, from), chrome.selectionFrame("a", PANEL, 1_000));
		assertEquals(around(PANEL, out), chrome.selectionFrame("a", PANEL, 1_120));
		Rect moved = new Rect(120, 70, 110, 70);
		assertEquals(around(moved, out), chrome.selectionFrame("a", moved, 1_200), "they follow a drag without starting again");
		assertEquals(around(PANEL, from), chrome.selectionFrame("b", PANEL, 1_300));
		chrome.selectionFrame(null, null, 2_000);
		assertEquals(around(PANEL, from), chrome.selectionFrame("b", PANEL, 2_100), "selected again");
		assertEquals(around(PANEL, out), chrome(true, 480, 270).selectionFrame("a", PANEL, 0), "Reduce motion");
	}

	@Test
	void theBracketsStandOutsideTheHoverFramesEdge() {
		assertEquals(around(PANEL, EditorChrome.HOVER_OUT), chrome.hoverFrame(PANEL));
		assertTrue(EditorChrome.SELECT_OUT > EditorChrome.HOVER_OUT);
	}

	/** A panel snapped to the corner keeps all four sides of its marks. */
	@Test
	void marksStayOnTheScreen() {
		Rect corner = new Rect(0, 0, 110, 70), full = new Rect(0, 0, 480, 270);
		assertEquals(new Rect(0, 0, 112, 72), chrome.hoverFrame(corner));
		chrome.selectionFrame("a", corner, 0);
		assertEquals(new Rect(0, 0, 113, 73), chrome.selectionFrame("a", corner, 500));
		assertEquals(new Rect(367, 197, 113, 73), chrome.selectionFrame("a", new Rect(370, 200, 110, 70), 600));
		assertEquals(full, chrome.hoverFrame(full));
	}

	@Test
	void unchangedMarksBuildNothing() {
		assertSame(chrome.hoverFrame(PANEL), chrome.hoverFrame(PANEL));
		chrome.selectionFrame("a", PANEL, 0);
		assertSame(chrome.selectionFrame("a", PANEL, 500), chrome.selectionFrame("a", PANEL, 600));
		assertSame(chrome.tag(PANEL, 90), chrome.tag(PANEL, 90));
	}

	// Name tag

	@Test
	void theTagStandsAboveTheElementClearOfItsMarks() {
		Rect t = chrome.tag(PANEL, 90);
		assertEquals(new Rect(100, 60 - EditorChrome.TAG_GAP - EditorChrome.TAG_HEIGHT, 90, EditorChrome.TAG_HEIGHT), t);
		assertTrue(t.bottom() <= PANEL.y() - EditorChrome.SELECT_OUT);
	}

	@Test
	void theTagGoesBelowOrInsideWhenThereIsNoRoom() {
		assertEquals(74 + EditorChrome.TAG_GAP, chrome.tag(new Rect(4, 4, 110, 70), 90).y());
		assertEquals(270 - EditorChrome.TAG_HEIGHT, chrome.tag(new Rect(4, 4, 110, 266), 90).y(), "a panel as tall as the screen");
	}

	@Test
	void theTagNeverLeavesTheScreenSideways() {
		assertEquals(480 - 150, chrome.tag(new Rect(420, 100, 60, 40), 150).x());
		assertEquals(0, chrome.tag(new Rect(0, 100, 60, 40), 600).x(), "the name's start is what counts");
	}

	// Together

	@Test
	void headerAndButtonRowFitUnderEachOtherInTheSmallestWindow() {
		Rect h = chrome(false, 320, 240).header();
		assertTrue(h.bottom() + EditorChrome.MARGIN + ButtonBar.SLAB_HEIGHT < 120, "the row can stand below the header");
		assertTrue(ButtonBar.SLAB_HEIGHT >= ButtonBar.HEIGHT);
	}

	private static Rect around(Rect r, int out) {
		return new Rect(r.x() - out, r.y() - out, r.w() + 2 * out, r.h() + 2 * out);
	}
}
