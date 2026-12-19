package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.dungeonkit.core.hud.Rect;
import org.junit.jupiter.api.Test;

/** The brackets' way to what is selected or focused; the HUD editor's use of them is in EditorChromeTest. */
class SelectionFrameTest {
	private static final Rect R = new Rect(100, 100, 40, 20);

	private static Rect out(Rect r, int by) {
		return new Rect(r.x() - by, r.y() - by, r.w() + by * 2, r.h() + by * 2);
	}

	@Test
	void closesInOnEachNewTargetAndFollowsAMovingOne() {
		SelectionFrame f = new SelectionFrame(UiPrefs.fixed(false, false));
		int far = SelectionFrame.OUT + SelectionFrame.FROM;
		assertNull(f.at(null, null, 400, 300, 0));
		assertEquals(out(R, far), f.at("a", R, 400, 300, 1_000));
		Rect there = f.at("a", R, 400, 300, 1_000 + Theme.MOTION_ENTER_MS);
		assertEquals(out(R, SelectionFrame.OUT), there);
		assertSame(there, f.at("a", R, 400, 300, 5_000), "nothing built per frame");
		Rect moved = new Rect(100, 80, 40, 20);
		assertEquals(out(moved, SelectionFrame.OUT), f.at("a", moved, 400, 300, 5_001), "scrolled: no new start");
		assertEquals(out(R, far), f.at("b", R, 400, 300, 5_002));
	}

	@Test
	void instantWithReduceMotion() {
		assertEquals(out(R, SelectionFrame.OUT), new SelectionFrame(UiPrefs.fixed(true, false)).at("a", R, 400, 300, 0));
	}
}
