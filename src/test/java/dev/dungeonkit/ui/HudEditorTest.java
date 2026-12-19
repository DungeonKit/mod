package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import dev.dungeonkit.feature.crystals.MaxorCrystalsFeature;
import dev.dungeonkit.feature.puzzles.PuzzleStatusFeature;
import dev.dungeonkit.feature.roomsecrets.RoomSecretsFeature;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.sections.TerminalProgressFeature;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.feature.tictactoe.TicTacToeFeature;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudRegistry;
import dev.dungeonkit.feature.livid.RealLividFeature;
import dev.dungeonkit.feature.dragons.DragonBoardFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class HudEditorTest {
	private static final float EPS = 1e-6f;
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	/** A fixed-size element for editor tests. */
	private record Box(String id, HudPosition defaultPosition) implements HudElement {
		@Override
		public String name() {
			return id;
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
	}

	private HudPositions saved;
	private HudEditor editor;

	@BeforeEach
	void setUp() {
		saved = new HudPositions(() -> { });
		editor = new HudEditor(List.of(
				new Box("a", HudPosition.of(HudAnchor.TOP_LEFT, 4, 4)),
				new Box("b", HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4))), saved);
		frame();
	}

	private void frame() {
		editor.frame(480, 270, 1f, 4);
		editor.size("a", 100, 50);
		editor.size("b", 60, 30);
	}

	@Test
	void startsFromSavedPositionsOrDefaults() {
		saved.apply(Map.of("a", HudPosition.of(HudAnchor.BOTTOM_LEFT, 10, 10)));
		HudEditor e = new HudEditor(editor.elements(), saved);
		assertEquals(HudAnchor.BOTTOM_LEFT, e.position("a").anchor());
		assertEquals(HudAnchor.TOP_RIGHT, e.position("b").anchor());
		assertThrows(IllegalArgumentException.class, () -> e.position("nope"));
	}

	@Test
	void hitTestPrefersTheTopmostElement() {
		assertEquals("a", editor.elementAt(10, 10));
		assertEquals("b", editor.elementAt(470, 10));
		assertNull(editor.elementAt(240, 200));
		// Overlap: move b onto a; b is registered later, so drawn on top and hit first.
		editor.press(470, 10);
		editor.drag(50, 20, false);
		editor.release();
		assertEquals("b", editor.elementAt(50, 20));
	}

	@Test
	void dragMovesKeepingTheGrabPointAndReanchors() {
		assertTrue(editor.press(14, 14)); // 10px into a
		assertEquals("a", editor.dragging());
		assertEquals("a", editor.selected());
		editor.drag(410, 214, false); // top-left → (400, 204): bottom-right third
		editor.release();
		assertNull(editor.dragging());
		Rect r = editor.rect("a");
		assertEquals(new Rect(380, 204, 100, 50), r); // clamped on screen at x
		HudPosition p = editor.position("a");
		assertEquals(HudAnchor.BOTTOM_RIGHT, p.anchor());
		assertEquals(0, p.x());
		assertEquals(16, p.y());
	}

	@Test
	void dragSnapsWithGuidesAndShiftTurnsItOff() {
		editor.press(14, 14);
		editor.drag(10 + 2, 10 + 100, true); // left edge at 2 → snaps to 0
		assertNotNull(editor.snap());
		assertEquals(0, editor.snap().guideX());
		assertEquals(0, editor.rect("a").x());

		editor.drag(10 + 2, 10 + 100, false); // Shift held: exact
		assertNull(editor.snap());
		assertEquals(2, editor.rect("a").x());
		editor.release();
		assertNull(editor.snap());
	}

	@Test
	void dragSnapsToOtherElements() {
		// b sits at x 416..476, y 4..34. Drag a so its right edge lands 3px left of b's left edge.
		editor.press(14, 14);
		editor.drag(10 + 313, 10 + 100, true); // a: 313..413
		assertEquals(316, editor.rect("a").x());
		assertEquals(416, editor.snap().guideX());
	}

	@Test
	void gridRoundsWhenNothingIsInReach() {
		assertTrue(editor.toggleGrid());
		editor.press(14, 14);
		editor.drag(10 + 61, 10 + 99, true);
		assertEquals(new Rect(64, 96, 100, 50), editor.rect("a"));
		assertFalse(editor.toggleGrid());
	}

	@Test
	void hoverFollowsTheDraggedElement() {
		editor.hover(10, 10);
		assertEquals("a", editor.hovered());
		editor.hover(240, 200);
		assertNull(editor.hovered());
		editor.press(10, 10);
		editor.hover(300, 260); // mouse ran ahead of the element
		assertEquals("a", editor.hovered());
	}

	@Test
	void scrollScalesAroundTheCentre() {
		editor.press(14, 14);
		editor.drag(200, 120, false); // a at 190,110 100x50: centre 240,135
		editor.release();
		Rect before = editor.rect("a");
		assertTrue(editor.scroll(240, 135, 2));
		assertEquals(1.5f, editor.scale("a"), EPS);
		Rect after = editor.rect("a");
		assertEquals(150, after.w());
		assertEquals(75, after.h());
		assertEquals(before.centreX(), after.centreX());
		assertEquals(before.centreY(), after.centreY());

		// Near the corner the centre can't stay put: kept on screen instead.
		editor.resetAll();
		assertTrue(editor.nudge(1, 0), "out of the column");
		assertTrue(editor.scroll(10, 10, 5));
		assertEquals(0, editor.rect("a").x());
		assertEquals("a", editor.selected());
	}

	@Test
	void scrollOverNothingScalesTheSelectionAndStopsAtTheLimits() {
		assertFalse(editor.scroll(240, 200, 1), "nothing selected yet");
		editor.press(10, 10);
		editor.release();
		assertTrue(editor.scroll(240, 200, 1));
		assertEquals(1.25f, editor.scale("a"), EPS);
		for (int i = 0; i < 20; i++) editor.scroll(240, 200, 1);
		assertEquals(2f, editor.scale("a"), EPS);
		assertFalse(editor.scroll(240, 200, 1), "already at max");
	}

	/** The wheel has to make the product sharp, at the GUI scale the window has now. */
	@Test
	void scrollStopsWhereTheElementIsDrawnSharp() {
		editor.frame(640, 360, 2f / 3f, 3);
		assertTrue(editor.scroll(10, 10, 1));
		assertEquals(1.5f, editor.scale("a"), EPS);
		assertEquals(1f, editor.drawScale("a"), EPS);
		editor.frame(480, 270, 0.75f, 4);
		assertTrue(editor.scroll(10, 10, 1));
		assertEquals(1.25f, editor.drawScale("a"), EPS);
		editor.frame(480, 270, 1f, 4);
		float before = editor.scale("a");
		assertEquals(before, editor.changes().get("a").scale(), "another HUD scale alone changes nothing");
	}

	@Test
	void globalScaleMultipliesDrawScaleButNotThePill() {
		editor.frame(480, 270, 1.5f, 4);
		assertEquals(1f, editor.scale("a"), EPS);
		assertEquals(1.5f, editor.drawScale("a"), EPS);
		assertEquals(150, editor.rect("a").w());
		editor.frame(480, 270, Float.NaN, 4);
		assertEquals(1f, editor.drawScale("a"), EPS);
	}

	@Test
	void resetsAndChanges() {
		editor.press(14, 14);
		editor.drag(200, 200, false);
		editor.release();
		editor.scroll(470, 10, 2); // b bigger
		Map<String, HudPosition> changes = editor.changes();
		assertNotNull(changes.get("a"));
		assertNotNull(changes.get("b"));

		editor.press(470, 10); // select b
		editor.release();
		assertTrue(editor.resetSelected());
		assertNull(editor.changes().get("b"), "b back at default → saved as 'use default'");
		assertNotNull(editor.changes().get("a"));

		editor.resetAll();
		assertNull(editor.changes().get("a"));
		assertTrue(editor.changes().containsKey("a"));
		saved.apply(editor.changes());
		assertTrue(saved.all().isEmpty());
	}

	@Test
	void resetElementNeedsASelectionOrHover() {
		editor.press(240, 200); // click empty space: clears the selection
		assertNull(editor.selected());
		editor.hover(240, 200);
		assertFalse(editor.resetSelected());
	}

	@Test
	void layoutSurvivesAScreenSizeChange() {
		editor.press(470, 10); // b, anchored top-right
		editor.drag(470 - 50, 10 + 40, false);
		editor.release();
		Rect small = editor.rect("b");
		int gapRight = 480 - small.right();
		editor.frame(960, 540, 1f, 4);
		assertEquals(gapRight, 960 - editor.rect("b").right());
	}

	// Registry

	@Test
	void registryRejectsDuplicatesAndBadIds() {
		HudRegistry r = new HudRegistry();
		Box a = r.register(new Box("a", HudPosition.of(HudAnchor.TOP, 0, 0)));
		assertSame(a, r.get("a").orElseThrow());
		assertThrows(IllegalArgumentException.class, () -> r.register(new Box("a", HudPosition.of(HudAnchor.TOP, 0, 0))));
		assertThrows(IllegalArgumentException.class, () -> r.register(new Box("Bad Id", HudPosition.of(HudAnchor.TOP, 0, 0))));
		assertEquals(1, r.all().size());
		assertTrue(r.get("b").isEmpty());
	}

	// Button bar

	@Test
	void buttonBarCentresAndHitTests() {
		ButtonBar bar = new ButtonBar(List.of("Reset", "Done"));
		AtomicInteger measured = new AtomicInteger();
		ToIntFunction<String> w = s -> {
			measured.incrementAndGet();
			return s.length() * 6;
		};
		bar.layout(w, 240, 262);
		// Widths: 30+12=42 and 24+12=36, gap 6 → 84 total, starting at 198.
		assertEquals(new Rect(198, 262 - ButtonBar.HEIGHT, 42, ButtonBar.HEIGHT), bar.rect(0));
		assertEquals(new Rect(246, 262 - ButtonBar.HEIGHT, 36, ButtonBar.HEIGHT), bar.rect(1));
		assertEquals(204, bar.textX(0));
		assertEquals(0, bar.hit(200, 250));
		assertEquals(1, bar.hit(250, 250));
		assertEquals(-1, bar.hit(243, 250)); // in the gap
		bar.layout(w, 240, 262);
		assertEquals(2, measured.get(), "labels measured once");
	}

	/** The row stands on one slab; where it goes depends on that slab's size, which is known before the layout. */
	@Test
	void buttonBarStandsOnASlabThatHoldsEveryButton() {
		ButtonBar bar = HudEditor.buttonBar();
		bar.room(320 - 2 * EditorChrome.MARGIN);
		bar.measure(WIDTH);
		int w = bar.slabWidth();
		bar.layout(WIDTH, 240, 258);
		Rect slab = bar.slab();
		assertEquals(w, slab.w());
		assertEquals(ButtonBar.SLAB_HEIGHT, slab.h());
		assertEquals(bar.rect(0).x() - Theme.PAD_Y, slab.x());
		assertEquals(bar.rect(0).y() - Theme.PAD_Y, slab.y());
		assertEquals(bar.rect(bar.size() - 1).right() + Theme.PAD_Y, slab.right());
		assertEquals(258 + Theme.PAD_Y, slab.bottom());
		assertEquals(240 - w / 2, slab.x(), "where buttonRowBottom looks for elements");
		assertTrue(w <= 320 - 2 * EditorChrome.MARGIN, "fits the smallest window: " + w);
		bar.layout(WIDTH, 240, 258);
		assertSame(slab, bar.slab(), "nothing built on an unchanged frame");
	}

	// Default top-left column

	/** A fixed-size element whose toggle can be off. */
	private record Toggled(String id, HudPosition defaultPosition, boolean enabled) implements HudElement {
		@Override
		public String name() {
			return id;
		}

		@Override
		public Panel preview() {
			return null;
		}

		@Override
		public Panel live() {
			return null;
		}
	}

	private static HudEditor column(boolean secondEnabled) {
		HudEditor e = new HudEditor(List.of(
				new Toggled("one", HudStack.COLUMN, true),
				new Toggled("two", HudStack.COLUMN, secondEnabled),
				new Toggled("three", HudStack.COLUMN, true)), new HudPositions(() -> { }));
		e.frame(640, 360, 1f, 4);
		e.size("one", 90, 94);
		e.size("two", 100, 70);
		e.size("three", 85, 94);
		return e;
	}

	@Test
	void columnElementsFlowLikeTheLiveHud() {
		HudEditor e = column(true);
		assertEquals(new Rect(4, 4, 90, 94), e.rect("one"));
		assertEquals(new Rect(4, 104, 100, 70), e.rect("two"));
		assertEquals(new Rect(110, 4, 85, 94), e.rect("three"), "wrapped above the chat");
	}

	@Test
	void disabledColumnElementsGoAfterTheEnabledOnes() {
		HudEditor e = column(false);
		assertEquals(new Rect(4, 4, 90, 94), e.rect("one"));
		assertEquals(new Rect(4, 104, 85, 94), e.rect("three"), "takes the place the live HUD gives it");
		assertEquals(new Rect(100, 4, 100, 70), e.rect("two"), "dimmed one last, in the next column");
	}

	@Test
	void draggingLeavesTheColumnAndResetPutsItBack() {
		HudEditor e = column(true);
		assertTrue(e.press(10, 10));
		e.drag(306, 156, false);
		e.release();
		assertFalse(HudStack.flows(e.position("one")));
		assertEquals(new Rect(300, 150, 90, 94), e.rect("one"));
		assertEquals(new Rect(4, 4, 100, 70), e.rect("two"), "the rest close up");
		assertEquals(new Rect(4, 80, 85, 94), e.rect("three"));
		assertNull(e.changes().get("two"), "still at its default");
		assertNotNull(e.changes().get("one"));

		assertTrue(e.press(310, 160));
		e.release();
		assertTrue(e.resetSelected());
		assertEquals(new Rect(4, 4, 90, 94), e.rect("one"));
		assertNull(e.changes().get("one"), "back in the column = default, nothing saved");
	}

	/** The next one makes room instead of moving up onto it. */
	@Test
	void aScaledColumnElementKeepsItsPlace() {
		HudEditor e = column(true);
		assertTrue(e.scroll(50, 50, 1));
		assertTrue(HudStack.flows(e.position("one")));
		assertEquals(1.25f, e.scale("one"));
		assertEquals(new Rect(4, 4, 113, 118), e.rect("one"));
		assertEquals(new Rect(4, 128, 100, 70), e.rect("two"));
		assertTrue(e.undo());
		assertEquals(new Rect(4, 4, 90, 94), e.rect("one"));
		assertEquals(new Rect(4, 104, 100, 70), e.rect("two"));
		e.redo();
		e.hover(50, 50);
		e.press(50, 50);
		e.release();
		assertTrue(e.resetSelected());
		assertEquals(HudStack.COLUMN, e.position("one"), "its size, too");
		assertNull(e.changes().get("one"));
	}

	@Test
	void draggingOrNudgingAScaledColumnElementTakesItOut() {
		for (boolean drag : new boolean[] {true, false}) {
			HudEditor e = column(true);
			e.scroll(50, 50, 1);
			if (drag) {
				e.press(50, 50);
				e.drag(90, 90, false);
				e.release();
			} else {
				assertTrue(e.nudge(40, 40));
			}
			assertFalse(HudStack.flows(e.position("one")));
			assertEquals(new Rect(44, 44, 113, 118), e.rect("one"), "with its size");
			assertEquals(new Rect(4, 4, 100, 70), e.rect("two"), "the next one takes the place");
		}
	}

	/** Larger, "two" no longer fits above the chat and goes to the next column: the wheel and the name tag stay with it. */
	@Test
	void theWheelStaysWithAnElementThatGoesFromUnderTheMouse() {
		HudEditor e = column(true);
		for (int i = 0; i < 4; i++) assertTrue(e.scroll(50.4, 150.2, 1));
		assertEquals(2f, e.scale("two"));
		assertFalse(e.rect("two").contains(50, 150));
		assertFalse(e.scroll(50.4, 150.2, 1), "as large as it gets");
		assertEquals(1f, e.scale("one"));
		assertEquals(1f, e.scale("three"));
		e.hover(50, 150);
		assertEquals("two", e.tagged());
		e.mouseMoved();
		e.hover(50, 150);
		assertEquals(e.elementAt(50, 150), e.hovered(), "the mouse means what is under it again");
		assertFalse("two".equals(e.hovered()));
	}

	/** Smaller, "one" ends above the mouse and "two" moves up under it: the next notch still means "one". */
	@Test
	void theWheelGoesOnWithAPanelThatShrinksAwayFromTheMouse() {
		HudEditor e = column(true);
		assertTrue(e.scroll(50, 95, -1));
		assertEquals("two", e.elementAt(50, 95));
		assertTrue(e.scroll(50, 95, -1));
		assertEquals(0.5f, e.scale("one"));
		assertEquals(1f, e.scale("two"));
	}

	/** Back in the column, the panel has nothing to do with where it was scaled. */
	@Test
	void aPanelThatGoesBackIsNoLongerTheWheels() {
		List<java.util.function.Consumer<HudEditor>> ways = List.of(e -> {
			e.undo();
			e.undo();
		}, HudEditor::resetAll, HudEditor::resetSelected);
		for (int i = 0; i < ways.size(); i++) {
			HudEditor e = column(true);
			e.press(50, 150);
			e.drag(400, 200, false);
			e.release();
			assertTrue(e.scroll(400, 200, 1));
			e.hover(400, 200);
			assertEquals("two", e.hovered());
			ways.get(i).accept(e);
			assertTrue(HudStack.flows(e.position("two")));
			e.hover(400, 200);
			assertNull(e.hovered(), "way " + i);
		}
	}

	@Test
	void theWheelLetsGoWithAnythingElse() {
		List<java.util.function.Consumer<HudEditor>> others = List.of(HudEditor::undo, HudEditor::resetAll,
				e -> e.press(50, 150), e -> e.clickButton(HudEditor.BUTTON_GRID), e -> e.hover(51, 150),
				e -> e.showScene(dev.dungeonkit.ui.hud.HudScene.BOSS));
		for (int i = 0; i < others.size(); i++) {
			HudEditor e = column(true);
			for (int n = 0; n < 4; n++) e.scroll(50, 150, 1);
			others.get(i).accept(e);
			e.release();
			int y = i == 4 ? 151 : 150;
			e.hover(50, y);
			assertEquals(e.elementAt(50, y), e.hovered(), "after " + i);
		}
	}

	/** Saved, read again and drawn: the live HUD has it where the editor had it. */
	@Test
	void theLiveHudKeepsAScaledElementInTheColumn() {
		HudPositions saved = new HudPositions(() -> { });
		List<HudElement> panels = HudEditorTest.fivePanelLayouts(WIDTH, false).getFirst();
		for (int[] s : new int[][] {{960, 540, 2}, {640, 360, 3}}) {
			HudEditor e = new HudEditor(panels, saved);
			e.frame(s[0], s[1], 1f, s[2]);
			e.measure();
			Rect splits = e.rect("run_splits");
			for (float scale = e.scale("run_splits"); scale < 1.2f; scale = e.scale("run_splits")) {
				assertTrue(e.scroll(splits.x() + 5, splits.y() + 5, 1));
			}
			HudPositions read = new HudPositions(() -> { });
			HudPositions out = new HudPositions(() -> { });
			out.apply(e.changes());
			read.readSilently(out.toJson());
			assertEquals(java.util.Set.of("run_splits"), read.all().keySet());
			dev.dungeonkit.ui.hud.HudLayout live = new dev.dungeonkit.ui.hud.HudLayout();
			live.update(panels.stream().<HudElement>map(AsLive::new).toList(), read, 1f, s[0], s[1]);
			for (int i = 0; i < panels.size(); i++) {
				Rect r = e.rect(panels.get(i).id());
				assertEquals(r.x(), live.x(i));
				assertEquals(r.y(), live.y(i));
				for (int j = 0; j < i; j++) {
					Rect o = e.rect(panels.get(j).id());
					assertFalse(r.x() < o.right() && o.x() < r.right() && r.y() < o.bottom() && o.y() < r.bottom(),
							panels.get(i).id() + " on " + panels.get(j).id() + " at " + s[2]);
				}
			}
		}
	}

	/** Its preview, as if it were live. */
	private record AsLive(HudElement of) implements HudElement {
		@Override
		public String id() {
			return of.id();
		}

		@Override
		public String name() {
			return of.name();
		}

		@Override
		public HudPosition defaultPosition() {
			return of.defaultPosition();
		}

		@Override
		public boolean enabled() {
			return true;
		}

		@Override
		public Panel preview() {
			return of.preview();
		}

		@Override
		public Panel live() {
			return of.preview();
		}
	}

	@Test
	void runInfoPanelsFitAboveTheChatByDefault() {
		Config config = new Config();
		UiPrefs prefs = UiPrefs.fixed(false, false);
		List<HudElement> panels = List.of(
				new RunOverview(config, () -> DungeonState.OUTSIDE, WIDTH, prefs),
				new RunSplits(config, new SplitBests(), () -> true, null, () -> 0L, WIDTH, prefs),
				new ScoreHud(config, () -> DungeonState.OUTSIDE, null, () -> 0L, WIDTH, prefs),
				new TeammateHud(config, () -> DungeonState.OUTSIDE, WIDTH, prefs));
		// GUI scale 2, 3 and 4 on a 1080p window.
		for (int[] screen : new int[][] {{960, 540}, {640, 360}, {480, 270}}) {
			HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
			e.frame(screen[0], screen[1], 1f, 4);
			for (HudElement p : panels) {
				assertEquals(HudStack.COLUMN, p.defaultPosition(), p.id());
				e.size(p.id(), p.preview().width(), p.preview().height());
			}
			for (int i = 0; i < panels.size(); i++) {
				Rect a = e.rect(panels.get(i).id());
				// At GUI scale 4 there is no room for a fourth column: Teammates goes to the right of the chat
				// (HudStack), below the line that the others stay above.
				boolean lastAtScale4 = screen[0] == 480 && i == panels.size() - 1;
				if (lastAtScale4) {
					assertTrue(a.bottom() <= screen[1] && a.right() <= screen[0], "on screen");
				} else {
					assertTrue(a.bottom() <= screen[1] - HudStack.CHAT_RESERVE, panels.get(i).id() + " above the chat");
				}
				boolean underBar = a.right() > screen[0] / 2 - HudStack.BOSS_BAR_HALF_WIDTH
						&& a.x() < screen[0] / 2 + HudStack.BOSS_BAR_HALF_WIDTH;
				assertTrue(!underBar || a.y() >= HudStack.BELOW_BOSS_BAR,
						"clear of the boss bar where there is room: " + panels.get(i).id() + " " + a + " on " + screen[0]);
				for (int j = 0; j < i; j++) {
					Rect b = e.rect(panels.get(j).id());
					assertFalse(overlap(a, b), "no overlap: " + panels.get(i).id() + " vs " + panels.get(j).id() + " on " + screen[0]);
				}
			}
		}
	}

	/** The editor over a run's panels, opened again or still open after the theme was changed: rectangles, tag and guides are the new panels'. */
	@Test
	void theEditorTakesTheSizesOfTheThemeChosenNow() {
		List<HudElement> panels = fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
		HudPositions moved = new HudPositions(() -> { });
		moved.apply(Map.of(panels.get(2).id(), HudPosition.of(HudAnchor.BOTTOM_RIGHT, 10, 20).withScale(1.5f)));
		HudEditor e = new HudEditor(panels, moved);
		for (Look look : List.of(Look.CRYPTLIGHT, Look.COMPETITIVE, Look.VIGIL, Look.COMPETITIVE_BARE, Look.CRYPTLIGHT)) {
			Look.use(look);
			HudEditor fresh = new HudEditor(panels, moved);
			for (HudEditor editor : List.of(e, fresh)) {
				editor.frame(960, 540, 1f, 4);
				editor.measure();
				for (HudElement p : panels) {
					Rect r = editor.rect(p.id());
					Panel drawn = p.preview();
					assertEquals(look, drawn.look());
					float scale = editor.drawScale(p.id());
					assertEquals(dev.dungeonkit.core.hud.HudScale.size(drawn.width(), scale), r.w(), p.id() + " " + look);
					assertEquals(dev.dungeonkit.core.hud.HudScale.size(drawn.height(), scale), r.h(), p.id() + " " + look);
					Rect tag = new EditorChrome(UiPrefs.fixed(true, false), HudEditorTest::vanillaWidth).tag(r, 60);
					assertFalse(overlap(tag, r), "the tag stands beside it");
				}
			}
			Rect corner = e.rect(panels.get(2).id());
			assertEquals(960 - 10, corner.right(), "a moved panel keeps its corner");
			assertEquals(540 - 20, corner.bottom());
		}
	}

	/** A guide goes along the edge the plain panel has, not along the one its slab had. */
	@Test
	void guidesGoAlongThePlainPanel() {
		List<HudElement> panels = fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
		HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
		e.frame(960, 540, 1f, 4);
		e.measure();
		Look.use(Look.COMPETITIVE);
		e.measure();
		Rect run = e.rect(panels.get(0).id()), moving = e.rect(panels.get(1).id());
		e.press(moving.x() + 1, moving.y() + 1);
		e.drag(run.right() + 2 + 1, 300, true);
		assertTrue(e.snap().hasGuideX());
		assertEquals(run.right(), e.rect(panels.get(1).id()).x());
		e.release();
	}

	private static boolean overlap(Rect a, Rect b) {
		return a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom();
	}

	/** Run info panels plus one that joins them for a while: a puzzle, the starred mobs or Maxor's crystals. */
	private static List<List<HudElement>> fivePanelLayouts() {
		return fivePanelLayouts(WIDTH, false);
	}

	/**
	 * Widths of the vanilla font, measured from the textures in the 26.3 client jar ("✖" and "✦" from unifont). {@link #WIDTH} counts
	 * every letter as a wide one, which is a few px too much for a name; here that decides whether a panel fits.
	 */
	public static int vanillaWidth(String s) {
		int w = 0;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if ("!',.:;i|".indexOf(c) >= 0) w += 2;
			else if ("`l".indexOf(c) >= 0) w += 3;
			else if (" \"()*I[]t{}".indexOf(c) >= 0) w += 4;
			else if ("<>fk".indexOf(c) >= 0) w += 5;
			else if (c == '✔') w += 7;
			else if ("☠✖✦".indexOf(c) >= 0) w += 8;
			else if (c == '—') w += 9;
			else w += 6;
		}
		return w;
	}

	/** The run info panels and, last, each panel that can join them. */
	public static List<List<HudElement>> fivePanelLayouts(ToIntFunction<String> width, boolean colourblind) {
		Config config = new Config();
		UiPrefs prefs = UiPrefs.fixed(false, colourblind);
		List<HudElement> runInfo = List.of(
				new RunOverview(config, () -> DungeonState.OUTSIDE, width, prefs),
				new RunSplits(config, new SplitBests(), () -> true, null, () -> 0L, width, prefs),
				new ScoreHud(config, () -> DungeonState.OUTSIDE, null, () -> 0L, width, prefs),
				new TeammateHud(config, () -> DungeonState.OUTSIDE, width, prefs));
		List<HudElement> fifth = List.of(
				new ThreeWeirdosFeature(config, () -> DungeonState.OUTSIDE, null, null, () -> 0L, width, prefs),
				new TicTacToeFeature(config, () -> DungeonState.OUTSIDE, width, prefs),
				new HigherOrLowerFeature(config, () -> DungeonState.OUTSIDE, width, prefs),
				new CreeperBeamFeature(config, () -> DungeonState.OUTSIDE, width, prefs),
				new StarredMobsFeature(config, () -> DungeonState.OUTSIDE, width, prefs),
				new MaxorCrystalsFeature(config, () -> "", null, null, () -> 0L, width, prefs),
				new RealLividFeature(config, width, prefs, () -> 0L),
				new DragonBoardFeature(config, width, prefs, () -> 0L),
				new TerminalProgressFeature(config, () -> 0L, width, prefs),
				new SecondLifeFeature(config, null, null, null, () -> 0L, width, prefs),
				new RoomSecretsFeature(config, () -> DungeonState.OUTSIDE, () -> 0L, width),
				new PuzzleStatusFeature(config, () -> DungeonState.OUTSIDE, width, prefs, () -> 0L));
		List<List<HudElement>> layouts = new ArrayList<>();
		for (HudElement e : fifth) {
			List<HudElement> panels = new ArrayList<>(runInfo);
			panels.add(e);
			layouts.add(panels);
		}
		return layouts;
	}

	/** docs/DESIGN.md "Principles" at GUI scale 2, 3 and 4 on 1080p, with Run splits as tall as on F7 and on M7 (one more row). */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void fivePanelsCoverNeitherTheGameNorEachOther(Look look) {
		Look.use(look);
		for (List<HudElement> panels : fivePanelLayouts()) {
			for (int[] screen : new int[][] {{960, 540}, {640, 360}, {480, 270}}) {
				for (int extraSplits = 0; extraSplits <= 1; extraSplits++) {
					int w = screen[0], h = screen[1];
					HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
					e.frame(w, h, 1f, 4);
					for (HudElement p : panels) {
						int extra = p.id().equals("run_splits") ? extraSplits * (Theme.LINE_HEIGHT + Theme.ROW_GAP) : 0;
						e.size(p.id(), p.preview().width(), p.preview().height() + extra);
					}
					// Vanilla: 182 px hotbar; XP, hearts, hunger and armour above it (armour starts 49 px up).
					Rect hotbar = new Rect(w / 2 - 91, h - 49, 182, 49);
					Rect crosshair = new Rect((w - 15) / 2, (h - 15) / 2, 15, 15);
					Rect bossBar = new Rect(w / 2 - 91, 0, 182, 17);
					for (int i = 0; i < panels.size(); i++) {
						Rect a = e.rect(panels.get(i).id());
						String what = panels.get(i).id() + " " + a + " with " + panels.getLast().id() + " on " + w
								+ (extraSplits == 1 ? ", M7" : ", F7");
						assertTrue(a.x() >= 0 && a.y() >= 0 && a.right() <= w && a.bottom() <= h, "on screen: " + what);
						assertFalse(overlap(a, hotbar), "hotbar: " + what);
						assertFalse(overlap(a, crosshair), "crosshair: " + what);
						assertFalse(overlap(a, bossBar), "boss bar: " + what);
						for (int j = 0; j < i; j++) {
							Rect b = e.rect(panels.get(j).id());
							assertFalse(overlap(a, b), what + " vs " + panels.get(j).id() + " " + b);
						}
						if (w > 480) assertTrue(a.bottom() <= h - HudStack.CHAT_RESERVE, "above the chat: " + what);
					}
				}
			}
		}
	}

	/**
	 * At GUI scale 4 no layout covers the chat: Run splits and Teammates stand right of it, and the fifth panel in the
	 * middle. On M7 (one more split) and in colourblind mode (wider values) too, except that Puzzle status is then 6 px
	 * too wide for the middle (Higher or Lower was 7 px until 126).
	 */
	@Test
	void fivePanelsLeaveTheChatAloneAtGuiScale4() {
		assertEquals(List.of(), coveringTheChat(false, 0));
		assertEquals(List.of(), coveringTheChat(false, 1));
		// Colourblind Splits is 158 px wide, which leaves Terminals (114 px with names cut) no room between Score and Splits.
		List<String> colourblind = coveringTheChat(true, 0);
		assertEquals(2, colourblind.size(), colourblind.toString());
		assertTrue(colourblind.stream().anyMatch(c -> c.startsWith("puzzle_status")), colourblind.toString());
		assertTrue(colourblind.stream().anyMatch(c -> c.startsWith("terminal_progress")), colourblind.toString());
	}

	/** Competitive is smaller: nothing covers the chat, on F7 and M7, in either palette, and Splits stands below Run. */
	@Test
	void competitiveLeavesTheChatAloneInBothPalettes() {
		Look.use(Look.COMPETITIVE);
		for (boolean colourblind : new boolean[] {false, true}) {
			for (int extra = 0; extra <= 1; extra++) assertEquals(List.of(), coveringTheChat(colourblind, extra));
		}
		List<HudElement> panels = fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
		HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
		e.frame(480, 270, 1f, 4);
		for (HudElement p : panels) e.size(p.id(), p.preview().width(), p.preview().height());
		assertEquals(e.rect("run_overview").x(), e.rect("run_splits").x());
		assertEquals(e.rect("run_overview").bottom() + Theme.SECTION_GAP, e.rect("run_splits").y());
	}

	/**
	 * Puzzle status is up all through clearing, so each of the others joins it as a sixth panel. At GUI scale 2 and 3 there is
	 * room for both. At GUI scale 4 there isn't, which is why it is off by default.
	 */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void puzzleStatusLeavesRoomForASixthPanelBelowGuiScale4(Look look) {
		Look.use(look);
		List<List<HudElement>> layouts = fivePanelLayouts(HudEditorTest::vanillaWidth, false);
		HudElement puzzles = layouts.getLast().getLast();
		assertEquals("puzzle_status", puzzles.id());
		assertFalse(puzzles.enabled(), "off by default");
		for (List<HudElement> five : layouts.subList(0, layouts.size() - 1)) {
			List<HudElement> panels = new ArrayList<>(five);
			panels.add(panels.size() - 1, puzzles); // the order they are registered in
			for (int[] screen : new int[][] {{960, 540}, {640, 360}}) {
				HudEditor e = new HudEditor(panels.stream().<HudElement>map(p -> new Toggled(p.id(), p.defaultPosition(), true))
						.toList(), new HudPositions(() -> { }));
				e.frame(screen[0], screen[1], 1f, 4);
				for (HudElement p : panels) e.size(p.id(), p.preview().width(), p.preview().height());
				for (int i = 0; i < panels.size(); i++) {
					Rect a = e.rect(panels.get(i).id());
					String what = panels.get(i).id() + " " + a + " with " + five.getLast().id() + " on " + screen[0];
					assertTrue(a.right() <= screen[0] && a.bottom() <= screen[1] - HudStack.CHAT_RESERVE, "above the chat: " + what);
					for (int j = 0; j < i; j++) assertFalse(overlap(a, e.rect(panels.get(j).id())), what);
				}
			}
		}
	}

	/** In Maxor's and Goldor's phase their panel and the second-life timer can be up together: a sixth panel by default. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void secondLifeBesideABossPanelCoversNeitherTheGameNorAPanel(Look look) {
		Look.use(look);
		for (String boss : List.of("maxor_crystals", "terminal_progress")) secondLifeBeside(boss);
	}

	private static void secondLifeBeside(String boss) {
		List<List<HudElement>> layouts = fivePanelLayouts(HudEditorTest::vanillaWidth, false);
		List<HudElement> panels = new ArrayList<>(layouts.getFirst().subList(0, 4));
		for (String id : List.of(boss, "second_life")) {
			panels.add(layouts.stream().map(List::getLast).filter(p -> p.id().equals(id)).findFirst().orElseThrow());
		}
		for (int[] screen : new int[][] {{960, 540}, {640, 360}, {480, 270}}) {
			int w = screen[0], h = screen[1];
			HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
			e.frame(w, h, 1f, 4);
			for (HudElement p : panels) e.size(p.id(), p.preview().width(), p.preview().height());
			Rect hotbar = new Rect(w / 2 - 91, h - 49, 182, 49);
			Rect crosshair = new Rect((w - 15) / 2, (h - 15) / 2, 15, 15);
			for (int i = 0; i < panels.size(); i++) {
				Rect a = e.rect(panels.get(i).id());
				String what = panels.get(i).id() + " " + a + " with " + boss + " on " + w;
				assertTrue(a.x() >= 0 && a.y() >= 0 && a.right() <= w && a.bottom() <= h, "on screen: " + what);
				assertFalse(overlap(a, hotbar) || overlap(a, crosshair), "the game: " + what);
				if (w > 480) assertTrue(a.bottom() <= h - HudStack.CHAT_RESERVE, "above the chat: " + what);
				for (int j = 0; j < i; j++) assertFalse(overlap(a, e.rect(panels.get(j).id())), what + " vs " + panels.get(j).id());
			}
		}
	}

	/**
	 * The second-life timer as a sixth panel at GUI scale 4, on F7 and M7, in both palettes. With one item on cooldown it is clear
	 * of the chat; with two only beside the crystals, because beside three tasks there is no room left for it (docs/DESIGN.md "Type and spacing").
	 */
	@Test
	void secondLifeBesideABossPanelAndTheChatAtGuiScale4() {
		for (boolean colourblind : new boolean[] {false, true}) {
			for (int extraSplits = 0; extraSplits <= 1; extraSplits++) {
				String on = (colourblind ? "colourblind, " : "") + (extraSplits == 1 ? "M7" : "F7");
				assertFalse(secondLifeOverTheChat("maxor_crystals", 1, colourblind, extraSplits), "crystals, one item, " + on);
				assertFalse(secondLifeOverTheChat("maxor_crystals", 2, colourblind, extraSplits), "crystals, two items, " + on);
				assertFalse(secondLifeOverTheChat("terminal_progress", 1, colourblind, extraSplits), "terminals, one item, " + on);
				// In colourblind mode the terminals themselves lie on the chat, and the timer has their spot. With no header sigils (3 px less
				// per panel) two items beside the terminals fit on F7; M7's longer Splits still pushes them down.
				assertEquals(!colourblind && extraSplits == 1, secondLifeOverTheChat("terminal_progress", 2, colourblind, extraSplits),
						"known limit: terminals, " + on);
				assertTrue(secondLifeOverTheChat("maxor_crystals", 3, colourblind, extraSplits), "known limit: all three, " + on);
			}
		}
	}

	private static boolean secondLifeOverTheChat(String boss, int items, boolean colourblind, int extraSplits) {
		List<List<HudElement>> layouts = fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind);
		List<HudElement> panels = new ArrayList<>(layouts.getFirst().subList(0, 4));
		for (String id : List.of(boss, "second_life")) {
			panels.add(layouts.stream().map(List::getLast).filter(p -> p.id().equals(id)).findFirst().orElseThrow());
		}
		HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
		e.frame(480, 270, 1f, 4);
		for (HudElement p : panels) {
			int rows = switch (p.id()) {
				case "run_splits" -> extraSplits;
				case "second_life" -> items - p.preview().rowCount();
				default -> 0;
			};
			e.size(p.id(), p.preview().width(), p.preview().height() + rows * (Theme.LINE_HEIGHT + Theme.ROW_GAP));
		}
		Rect timer = e.rect("second_life");
		// The cross itself: 9 px in the middle of a 15 px texture.
		assertFalse(overlap(timer, new Rect(235, 130, 9, 9)), "crosshair: " + timer);
		assertFalse(overlap(timer, e.rect(boss)), timer + " vs " + boss);
		return overlap(timer, new Rect(0, 270 - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90));
	}

	private static List<String> coveringTheChat(boolean colourblind, int extraSplits) {
		Rect chat = new Rect(0, 270 - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
		List<String> covering = new ArrayList<>();
		for (List<HudElement> panels : fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind)) {
			HudEditor e = new HudEditor(panels, new HudPositions(() -> { }));
			e.frame(480, 270, 1f, 4);
			for (HudElement p : panels) {
				int extra = p.id().equals("run_splits") ? extraSplits * (Theme.LINE_HEIGHT + Theme.ROW_GAP) : 0;
				e.size(p.id(), p.preview().width(), p.preview().height() + extra);
			}
			StringBuilder all = new StringBuilder(panels.getLast().id()).append(':');
			boolean covers = false;
			for (HudElement p : panels) {
				all.append(' ').append(p.id()).append(' ').append(e.rect(p.id()));
				covers |= overlap(e.rect(p.id()), chat);
			}
			if (covers) covering.add(all.toString());
		}
		return covering;
	}

	// Run overview element

	@Test
	void runOverviewPreviewHasSampleData() {
		Config config = new Config();
		RunOverview ro = new RunOverview(config, () -> DungeonState.OUTSIDE, WIDTH);
		assertTrue(ro.enabled());
		assertEquals("run_overview", ro.id());
		Panel p = ro.preview();
		assertEquals("Run", p.title());
		assertEquals("F7", p.status());
		assertEquals("4:07", p.hero().shownValue());
		assertEquals("Boss", p.hero().label());
		assertEquals("31/43", p.rowAt(1).shownValue());
		assertTrue(p.width() > 0 && p.height() > 0);
		// Default position doesn't sit on the crosshair: top-left corner.
		assertEquals(HudAnchor.TOP_LEFT, ro.defaultPosition().anchor());
	}

	@Test
	void runOverviewHiddenOutsideADungeonAndUnknownWhileWaiting() {
		AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
		RunOverview ro = new RunOverview(new Config(), state::get, WIDTH);
		assertNull(ro.live());

		DungeonState lobby = new DungeonState(true, true, Optional.of(new Floor(true, 5)), RunPhase.LOBBY,
				OptionalInt.empty(), OptionalInt.empty(), List.of(), Optional.empty(), OptionalInt.empty(),
				java.util.OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(),
				List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(), Optional.empty());
		state.set(lobby);
		Panel p = ro.live();
		assertNotNull(p);
		assertEquals("M5", p.status());
		assertEquals("Waiting", p.hero().label());
		assertEquals(Theme.UNKNOWN, p.hero().shownValue(), "no time yet, not 0:00");
		assertEquals(Theme.TEXT_MUTED, p.hero().shownColour());
		assertEquals(Theme.UNKNOWN, p.rowAt(0).shownValue());

		state.set(DungeonState.OUTSIDE);
		assertNull(ro.live());
	}

	@Test
	void runOverviewOnlyRebuildsOnANewState() {
		AtomicInteger measures = new AtomicInteger();
		ToIntFunction<String> counting = s -> {
			measures.incrementAndGet();
			return s.length() * 6;
		};
		DungeonState s = new DungeonState(true, true, Optional.of(new Floor(false, 3)), RunPhase.CLEARING,
				OptionalInt.of(40), OptionalInt.of(65), List.of(), Optional.empty(), OptionalInt.of(4),
				java.util.OptionalDouble.of(20), OptionalInt.of(1), OptionalInt.of(0), OptionalInt.of(2), List.of(), 0,
				false, false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
		RunOverview ro = new RunOverview(new Config(), () -> s, counting);
		ro.live();
		int afterFirst = measures.get();
		for (int i = 0; i < 100; i++) ro.live();
		assertEquals(afterFirst, measures.get(), "same state → nothing re-measured");
	}

	@Test
	void runOverviewToggleIsRegistered() {
		Config config = new Config();
		RunOverview ro = new RunOverview(config, () -> DungeonState.OUTSIDE, WIDTH);
		config.feature("run_overview").orElseThrow().setEnabled(false);
		assertFalse(ro.enabled());
	}

	// An editor with nothing to show says why.

	/** A panel that is up only after a run. */
	private record AfterRunOnly(String id, boolean enabled) implements HudElement {
		@Override
		public String name() {
			return id;
		}

		@Override
		public HudPosition defaultPosition() {
			return HudStack.COLUMN;
		}

		@Override
		public java.util.Set<dev.dungeonkit.ui.hud.HudScene> scenes() {
			return java.util.Set.of(dev.dungeonkit.ui.hud.HudScene.AFTER_RUN);
		}

		@Override
		public Panel preview() {
			return null;
		}

		@Override
		public Panel live() {
			return null;
		}
	}

	private static HudEditor editorOf(HudElement... elements) {
		HudEditor e = new HudEditor(List.of(elements), new HudPositions(() -> { }));
		e.frame(640, 360, 1f, 2);
		return e;
	}

	@Test
	void anEditorWithEveryPanelOffSaysSoInEveryScene() {
		HudEditor e = editorOf(new Toggled("one", HudStack.COLUMN, false), new Toggled("two", HudStack.COLUMN, false));
		assertNull(e.emptyNote(), "All draws the panels that are off, faded");
		for (dev.dungeonkit.ui.hud.HudScene scene : List.of(dev.dungeonkit.ui.hud.HudScene.CLEARING,
				dev.dungeonkit.ui.hud.HudScene.BOSS, dev.dungeonkit.ui.hud.HudScene.AFTER_RUN)) {
			e.showScene(scene);
			assertTrue(e.shown().isEmpty(), scene.label());
			assertEquals(HudEditor.EMPTY_ALL_OFF, e.emptyNote(), scene.label());
		}
	}

	@Test
	void aSceneWithoutTheOnesThatAreOnSaysThatInstead() {
		HudEditor e = editorOf(new AfterRunOnly("table", true), new Toggled("off", HudStack.COLUMN, false));
		e.showScene(dev.dungeonkit.ui.hud.HudScene.BOSS);
		assertEquals(HudEditor.EMPTY_IN_SCENE, e.emptyNote());
		e.showScene(dev.dungeonkit.ui.hud.HudScene.AFTER_RUN);
		assertNull(e.emptyNote(), "the table is up after a run");
	}

	@Test
	void anEditorWithoutPanelsSaysSoAndOneWithAPanelSaysNothing() {
		assertEquals(HudEditor.EMPTY_NONE, editorOf().emptyNote());
		HudEditor one = editorOf(new Toggled("one", HudStack.COLUMN, true));
		for (dev.dungeonkit.ui.hud.HudScene scene : dev.dungeonkit.ui.hud.HudScene.values()) {
			one.showScene(scene);
			assertNull(one.emptyNote(), scene.label());
		}
	}

	@Test
	void theEmptyLinesFollowTheWordingRules() {
		for (String line : List.of(HudEditor.EMPTY_ALL_OFF, HudEditor.EMPTY_IN_SCENE, HudEditor.EMPTY_NONE)) {
			assertTrue(Character.isUpperCase(line.charAt(0)) && line.endsWith("."), line);
			assertTrue(line.length() <= 48, "one short line: " + line);
			assertFalse(line.contains("!") || line.contains("yet"), "no filler: " + line);
		}
	}
}
