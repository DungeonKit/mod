package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** HUD editor: keyboard nudge, undo/redo, the rect cache and where the button row goes. */
class HudEditorKeysTest {
	/** An element whose enabled state a test can flip. */
	private static final class Box implements HudElement {
		private final String id;
		private final HudPosition def;
		boolean on = true;

		Box(String id, HudPosition def) {
			this.id = id;
			this.def = def;
		}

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
			return def;
		}

		@Override
		public boolean enabled() {
			return on;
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

	private Box a;
	private Box b;
	private HudEditor editor;

	@BeforeEach
	void setUp() {
		a = new Box("a", HudPosition.of(HudAnchor.TOP_LEFT, 40, 40));
		b = new Box("b", HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4));
		editor = new HudEditor(List.of(a, b), new HudPositions(() -> { }));
		frame();
	}

	private void frame() {
		editor.frame(480, 270, 1f, 4);
		editor.size("a", 100, 50);
		editor.size("b", 60, 30);
	}

	private void select(double x, double y) {
		editor.press(x, y);
		editor.release();
	}

	// Nudge

	@Test
	void nudgeNeedsASelection() {
		assertFalse(editor.nudge(1, 0));
		assertFalse(editor.canUndo());
	}

	@Test
	void nudgeMovesTheSelectionByWholePixels() {
		select(50, 50);
		assertTrue(editor.nudge(1, 0));
		assertEquals(new Rect(41, 40, 100, 50), editor.rect("a"));
		assertTrue(editor.nudge(0, -HudEditor.NUDGE_FAST));
		assertEquals(new Rect(41, 32, 100, 50), editor.rect("a"));
		assertFalse(editor.nudge(0, 0));
	}

	@Test
	void nudgeDoesNotSnap() {
		select(50, 50);
		// 1 px from the screen edge would snap to 0 on a drag; a nudge lands exactly.
		for (int i = 0; i < 39; i++) editor.nudge(-1, 0);
		assertEquals(1, editor.rect("a").x());
		assertNull(editor.snap());
	}

	@Test
	void nudgeStopsAtTheScreenEdgeWithoutAnUndoStep() {
		select(50, 50);
		for (int i = 0; i < 50; i++) editor.nudge(-1, 0);
		assertEquals(0, editor.rect("a").x());
		assertTrue(editor.undo());
		assertEquals(new Rect(40, 40, 100, 50), editor.rect("a"), "the whole run of nudges is one step");
		assertFalse(editor.canUndo());
		editor.redo();
		assertFalse(editor.nudge(-1, 0), "already at the edge");
		assertTrue(editor.undo());
		assertFalse(editor.canUndo(), "no extra step from the blocked nudge");
	}

	@Test
	void nudgeIsIgnoredWhileDragging() {
		editor.press(50, 50);
		assertFalse(editor.nudge(1, 0));
		editor.release();
	}

	@Test
	void nudgeTakesAColumnElementOutOfTheColumn() {
		Box one = new Box("one", HudStack.COLUMN);
		Box two = new Box("two", HudStack.COLUMN);
		HudEditor e = new HudEditor(List.of(one, two), new HudPositions(() -> { }));
		e.frame(640, 360, 1f, 4);
		e.size("one", 90, 94);
		e.size("two", 100, 70);
		assertEquals(new Rect(4, 104, 100, 70), e.rect("two"));
		e.press(10, 110);
		e.release();
		assertTrue(e.nudge(1, 0));
		assertFalse(HudStack.flows(e.position("two")));
		assertEquals(new Rect(5, 104, 100, 70), e.rect("two"), "starts from where it was drawn in the column");
		assertTrue(e.undo());
		assertTrue(HudStack.flows(e.position("two")), "undo puts it back in the column");
	}

	// Undo / redo

	@Test
	void undoRedoADrag() {
		editor.press(50, 50);
		editor.drag(250, 150, false);
		editor.release();
		Rect moved = editor.rect("a");
		assertTrue(editor.canUndo());
		assertTrue(editor.undo());
		assertEquals(new Rect(40, 40, 100, 50), editor.rect("a"));
		assertTrue(editor.redo());
		assertEquals(moved, editor.rect("a"));
		assertFalse(editor.redo());
	}

	@Test
	void aClickWithoutMovingIsNoStep() {
		select(50, 50);
		editor.press(50, 50);
		editor.drag(50, 50, false);
		editor.release();
		assertFalse(editor.canUndo());
	}

	@Test
	void scrollNotchesOnOneElementAreOneStep() {
		editor.scroll(50, 50, 1);
		editor.scroll(50, 50, 1);
		editor.scroll(50, 50, 1);
		editor.scroll(450, 10, 1); // b: a new step
		assertTrue(editor.undo());
		assertEquals(1f, editor.scale("b"), 1e-6f);
		assertTrue(editor.scale("a") > 1f);
		assertTrue(editor.undo());
		assertEquals(1f, editor.scale("a"), 1e-6f);
		assertFalse(editor.canUndo());
	}

	@Test
	void scrollThenNudgeAreSeparateSteps() {
		editor.scroll(50, 50, 1);
		Rect scaled = editor.rect("a");
		editor.nudge(1, 0);
		editor.undo();
		assertEquals(scaled, editor.rect("a"));
	}

	@Test
	void resetsAreStepsAndOnlyWhenSomethingChanges() {
		select(50, 50);
		assertTrue(editor.resetSelected(), "still reports the selection");
		assertFalse(editor.canUndo(), "already at default: nothing to undo");
		editor.resetAll();
		assertFalse(editor.canUndo());

		editor.nudge(3, 0);
		editor.scroll(450, 10, 2);
		editor.resetAll();
		assertNull(editor.changes().get("a"));
		assertTrue(editor.undo(), "Reset all is one step");
		assertNotNull(editor.changes().get("a"));
		assertNotNull(editor.changes().get("b"));
	}

	@Test
	void aNewActionClearsRedo() {
		select(50, 50);
		editor.nudge(1, 0);
		editor.undo();
		assertTrue(editor.canRedo());
		editor.nudge(0, 1);
		assertFalse(editor.canRedo());
	}

	@Test
	void nudgesAfterAnUndoStartANewStep() {
		select(50, 50);
		editor.nudge(1, 0);
		editor.nudge(1, 0);
		editor.undo();
		editor.nudge(1, 0);
		editor.nudge(1, 0);
		assertTrue(editor.undo());
		assertEquals(40, editor.rect("a").x());
		assertFalse(editor.canUndo());
	}

	@Test
	void undoIsIgnoredWhileDragging() {
		select(50, 50);
		editor.nudge(1, 0);
		editor.press(50, 50);
		assertFalse(editor.undo());
		editor.release();
		assertTrue(editor.undo());
	}

	@Test
	void undoHistoryIsBounded() {
		for (int i = 0; i < HudEditor.UNDO_LIMIT + 10; i++) {
			editor.scroll(50, 50, i % 2 == 0 ? 1 : -1);
			editor.scroll(450, 10, 1); // interleave so each notch is its own step
			editor.scroll(450, 10, -1);
		}
		int n = 0;
		while (editor.undo()) n++;
		assertEquals(HudEditor.UNDO_LIMIT, n);
	}

	@Test
	void savedChangesFollowUndo() {
		select(50, 50);
		editor.nudge(5, 0);
		assertNotNull(editor.changes().get("a"));
		editor.undo();
		assertNull(editor.changes().get("a"), "undone back to default → nothing saved");
	}

	// Selecting by key

	private static final int NONE = HudEditor.NO_BUTTON;

	@Test
	void tabGoesThroughElementsThenButtonsAndRound() {
		editor.selectNext(1);
		assertEquals("a", editor.selected());
		editor.selectNext(1);
		assertEquals("b", editor.selected());
		for (int i = 0; i < HudEditor.BUTTONS.size(); i++) {
			assertEquals(i == 0 ? NONE : i - 1, editor.focusedButton());
			editor.selectNext(1);
			assertEquals(i, editor.focusedButton());
			assertEquals("b", editor.selected(), "the buttons leave the selection alone");
		}
		editor.selectNext(1);
		assertEquals("a", editor.selected());
		assertEquals(NONE, editor.focusedButton());
	}

	@Test
	void shiftTabGoesTheOtherWay() {
		editor.selectNext(-1);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton());
		assertNull(editor.selected());
		for (int i = 1; i < HudEditor.BUTTONS.size(); i++) editor.selectNext(-1);
		assertEquals(HudEditor.BUTTON_RESET_ELEMENT, editor.focusedButton());
		editor.selectNext(-1);
		assertEquals("b", editor.selected());
		assertEquals(NONE, editor.focusedButton());
		editor.selectNext(-1);
		editor.selectNext(-1);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton());
	}

	@Test
	void tabReachesAnElementThatIsTurnedOff() {
		a.on = false;
		frame();
		editor.selectNext(1);
		assertEquals("a", editor.selected());
	}

	@Test
	void withoutElementsTabGoesThroughTheButtons() {
		HudEditor e = new HudEditor(List.of(), new HudPositions(() -> { }));
		e.selectNext(1);
		assertEquals(0, e.focusedButton());
		e.selectNext(-1);
		assertEquals(HudEditor.BUTTON_DONE, e.focusedButton());
	}

	@Test
	void enterGoesFromAnElementToTheButtonsAndShiftTabBack() {
		assertEquals(NONE, editor.enter());
		assertEquals(NONE, editor.focusedButton(), "nothing selected: nowhere to go from");
		select(50, 50);
		assertEquals(NONE, editor.enter(), "nothing is pressed yet");
		assertEquals(HudEditor.BUTTON_RESET_ELEMENT, editor.focusedButton());
		editor.selectNext(-1);
		assertEquals("a", editor.selected(), "back to where it came from, not to the last element");
		assertEquals(NONE, editor.focusedButton());
	}

	@Test
	void enterPressesTheFocusedButton() {
		select(50, 50);
		editor.nudge(3, 0);
		editor.enter();
		int b = editor.enter();
		assertEquals(HudEditor.BUTTON_RESET_ELEMENT, b);
		assertFalse(editor.pressButton(b));
		assertNull(editor.changes().get("a"), "reset");
		assertEquals("a", editor.selected());
		assertEquals(b, editor.focusedButton(), "the focus stays");
	}

	@Test
	void buttonsDoWhatTheySay() {
		select(50, 50);
		editor.nudge(3, 0);
		assertFalse(editor.pressButton(HudEditor.BUTTON_RESET_ALL));
		assertNull(editor.changes().get("a"));
		assertFalse(editor.pressButton(HudEditor.BUTTON_GRID));
		assertTrue(editor.grid());
		assertTrue(editor.pressButton(HudEditor.BUTTON_DONE), "Done closes");
		assertFalse(editor.pressButton(NONE));
	}

	/** The button is muted without a selection; an element that happens to lie under it must not be reset. */
	@Test
	void resetElementNeedsASelection() {
		editor.scroll(50, 50, 1);
		editor.press(300, 200);
		editor.hover(50, 50);
		assertNull(editor.selected());
		assertFalse(editor.resetSelected());
		assertNotNull(editor.changes().get("a"));
		assertEquals(List.of("Select an element first"), HudEditor.buttonTooltip(HudEditor.BUTTON_RESET_ELEMENT, false, dev.dungeonkit.ui.hud.HudScene.ALL));
	}

	@Test
	void arrowsNudgeTheSelectionUntilAButtonHasTheFocus() {
		select(50, 50);
		editor.arrow(1, 0, false);
		editor.arrow(0, 1, true);
		assertEquals(new Rect(41, 40 + HudEditor.NUDGE_FAST, 100, 50), editor.rect("a"));
		editor.enter();
		Rect before = editor.rect("a");
		editor.arrow(-1, 0, false);
		assertEquals(0, editor.focusedButton(), "stops at the first");
		editor.arrow(1, 0, false);
		assertEquals(1, editor.focusedButton());
		for (int i = 0; i < 5; i++) editor.arrow(1, 0, false);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton(), "and at the last");
		editor.arrow(0, 1, false);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton());
		assertEquals(before, editor.rect("a"), "nothing moved");
		editor.arrow(0, -1, false);
		assertEquals(NONE, editor.focusedButton(), "Up goes back to the element");
		assertEquals("a", editor.selected());
		assertEquals(before, editor.rect("a"));
	}

	@Test
	void upStaysOnTheButtonsWithoutASelection() {
		editor.selectNext(-1);
		editor.arrow(0, -1, false);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton());
	}

	@Test
	void plusAndMinusScaleTheSelectionInOneUndoStep() {
		assertFalse(editor.scaleSelected(1));
		select(50, 50);
		editor.hover(450, 10); // the mouse rests on b
		assertTrue(editor.scaleSelected(1));
		assertTrue(editor.scaleSelected(1));
		assertEquals(1f, editor.scale("b"));
		HudEditor wheel = new HudEditor(List.of(a, b), new HudPositions(() -> { }));
		wheel.frame(480, 270, 1f, 4);
		wheel.size("a", 100, 50);
		wheel.scroll(90, 65, 1);
		wheel.scroll(90, 65, 1);
		assertEquals(wheel.rect("a"), editor.rect("a"), "the same as two notches of the wheel");
		assertTrue(editor.undo());
		assertEquals(1f, editor.scale("a"));
		assertTrue(editor.scaleSelected(-1));
		assertTrue(editor.scale("a") < 1f);
	}

	@Test
	void scaleStopsAtItsLimitWithoutAnUndoStep() {
		select(50, 50);
		for (int i = 0; i < 100; i++) editor.scaleSelected(1);
		assertFalse(editor.scaleSelected(1));
		assertEquals(2f, editor.scale("a"), 1e-6f);
		editor.undo();
		assertFalse(editor.canUndo());
	}

	@Test
	void keysWaitWhileTheMouseDrags() {
		editor.press(50, 50);
		editor.selectNext(1);
		assertEquals("a", editor.selected());
		assertEquals(NONE, editor.enter());
		assertEquals(NONE, editor.focusedButton());
		assertFalse(editor.scaleSelected(1));
		editor.arrow(1, 0, false);
		assertFalse(editor.keysLead(), "the drag has the name tag and the hint");
		editor.release();
		assertFalse(editor.canUndo());
	}

	@Test
	void aClickTakesTheFocusAndTabGoesOnFromThere() {
		select(50, 50);
		editor.enter();
		editor.press(450, 10);
		editor.release();
		assertEquals(NONE, editor.focusedButton());
		assertEquals("b", editor.selected());
		editor.selectNext(-1);
		assertEquals("a", editor.selected());

		assertFalse(editor.clickButton(HudEditor.BUTTON_GRID));
		assertTrue(editor.grid());
		assertEquals(NONE, editor.focusedButton(), "a click needs no brackets");
		editor.selectNext(1);
		assertEquals(HudEditor.BUTTON_DONE, editor.focusedButton());
		editor.selectNext(1);
		editor.selectNext(1);
		assertEquals("b", editor.selected(), "the click counts only for the first Tab");

		editor.clickButton(HudEditor.BUTTON_GRID);
		select(50, 50);
		editor.selectNext(1);
		assertEquals("b", editor.selected(), "the element was clicked after the button");

		editor.clickButton(HudEditor.BUTTON_GRID);
		select(300, 200);
		editor.selectNext(1);
		assertEquals("a", editor.selected(), "a click on nothing starts over");
	}

	@Test
	void theWheelTakesTheFocusToItsElement() {
		select(50, 50);
		editor.enter();
		editor.scroll(450, 10, 1);
		assertEquals("b", editor.selected());
		assertEquals(NONE, editor.focusedButton());
		assertFalse(editor.keysLead());
	}

	@Test
	void theNameTagIsTheSelectionsWhileTheKeysLead() {
		editor.hover(450, 10);
		assertEquals("b", editor.tagged());
		editor.selectNext(1);
		assertTrue(editor.keysLead());
		assertEquals("a", editor.tagged());
		editor.enter();
		assertEquals("a", editor.tagged(), "says what Reset element is about");
		editor.mouseMoved();
		assertFalse(editor.keysLead());
		assertEquals("b", editor.tagged());
		assertEquals(0, editor.focusedButton(), "moving the mouse leaves the focus");
		editor.hover(300, 200);
		assertNull(editor.tagged());
	}

	@Test
	void everyKeyThatDoesSomethingLeads() {
		select(50, 50);
		assertFalse(editor.keysLead());
		editor.arrow(1, 0, false);
		assertTrue(editor.keysLead());
		select(50, 50);
		assertFalse(editor.keysLead(), "a click is the mouse's");
		editor.scaleSelected(1);
		assertTrue(editor.keysLead());
		editor.clickButton(HudEditor.BUTTON_GRID);
		assertFalse(editor.keysLead());
		editor.enter();
		assertTrue(editor.keysLead());
	}

	@Test
	void keysWithNothingSelectedTagWhatTheMouseIsOn() {
		editor.hover(450, 10);
		editor.selectNext(-1);
		assertNull(editor.selected());
		assertEquals("b", editor.tagged());
	}

	// Rect cache

	@Test
	void idleFramesReuseTheSameRects() {
		Rect r = editor.rect("a");
		frame();
		editor.hover(50, 50);
		assertSame(r, editor.rect("a"), "nothing changed: no new Rect");
	}

	@Test
	void cacheFollowsSizeScreenScaleEnabledAndPosition() {
		Rect r = editor.rect("a");
		editor.size("a", 101, 50);
		assertEquals(101, editor.rect("a").w());
		editor.frame(960, 540, 1f, 4);
		assertEquals(new Rect(40, 40, 101, 50), editor.rect("a"));
		assertEquals(960 - 4 - 60, editor.rect("b").x(), "b follows the new right edge");
		editor.frame(960, 540, 2f, 4);
		assertEquals(202, editor.rect("a").w());
		assertNotSame(r, editor.rect("a"));

		Box one = new Box("one", HudStack.COLUMN);
		Box two = new Box("two", HudStack.COLUMN);
		HudEditor e = new HudEditor(List.of(one, two), new HudPositions(() -> { }));
		e.frame(640, 360, 1f, 4);
		e.size("one", 90, 94);
		e.size("two", 100, 70);
		assertEquals(104, e.rect("two").y());
		one.on = false;
		e.frame(640, 360, 1f, 4);
		assertEquals(4, e.rect("two").y(), "turning one off moves it after the enabled ones");
	}

	// Button row

	@Test
	void buttonRowStaysAtTheBottomWhenFree() {
		assertEquals(270 - 8, editor.buttonRowBottom(200, 17, 8, 25));
	}

	@Test
	void buttonRowMovesUnderTheHintWhenAnElementIsUnderIt() {
		editor.press(50, 50);
		editor.drag(240 - 50 + 10, 270 - 50 + 10, false); // a's bottom centre
		editor.release();
		assertEquals(25 + 8 + 17, editor.buttonRowBottom(200, 17, 8, 25));
		// While the drag is still going the row is already up there (only the bottom spot decides, so no flicker).
		editor.press(240, 250);
		editor.drag(240, 250, false);
		assertEquals(25 + 8 + 17, editor.buttonRowBottom(200, 17, 8, 25));
		editor.release();
	}

	@Test
	void buttonRowStaysAtTheBottomIfTheTopSpotIsTakenToo() {
		editor.press(50, 50);
		editor.drag(240 - 50 + 10, 270 - 50 + 10, false);
		editor.release();
		editor.press(450, 10);
		editor.drag(240 - 30 + 10, 30 + 10, false); // b over the top spot
		editor.release();
		assertEquals(270 - 8, editor.buttonRowBottom(200, 17, 8, 25));
	}

	@Test
	void anyElementInIsHalfOpen() {
		assertTrue(editor.anyElementIn(139, 89, 1, 1)); // a's last pixel
		assertFalse(editor.anyElementIn(140, 40, 5, 5));
		assertFalse(editor.anyElementIn(0, 90, 480, 5));
	}
}
