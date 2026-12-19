package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.mobs.HighlightStyle;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LockOnTest {
	private static List<int[]> brackets(int x0, int y0, int x1, int y1, long now, boolean motion) {
		List<int[]> out = new ArrayList<>();
		LockOn.brackets((a, b, c, d, argb) -> out.add(new int[] {a, b, c, d}), x0, y0, x1, y1, now, motion, 0xFFFFFFFF);
		return out;
	}

	@Test
	void eightRectanglesAllOutsideTheBox() {
		List<int[]> rs = brackets(100, 50, 120, 90, 0, false);
		assertEquals(8, rs.size());
		for (int[] r : rs) {
			assertTrue(r[2] > r[0] && r[3] > r[1], "not empty");
			boolean overlaps = r[0] < 120 && r[2] > 100 && r[1] < 90 && r[3] > 50;
			assertFalse(overlaps, "a bracket lies on the box");
		}
	}

	@Test
	void theGapIsLeftBetweenBoxAndBrackets() {
		for (int[] r : brackets(100, 50, 120, 90, 0, false)) {
			// Every bracket pixel is at least GAP away from the box on the side it stands.
			boolean left = r[2] <= 100 - LockOn.GAP, right = r[0] >= 120 + LockOn.GAP;
			boolean above = r[3] <= 50 - LockOn.GAP, below = r[1] >= 90 + LockOn.GAP;
			assertTrue(left || right || above || below);
		}
	}

	@Test
	void symmetricLeftToRightAndTopToBottom() {
		int x0 = 100, y0 = 50, x1 = 121, y1 = 87;
		List<int[]> rs = brackets(x0, y0, x1, y1, 0, false);
		for (int[] r : rs) {
			int[] mirrorX = {x0 + x1 - r[2], r[1], x0 + x1 - r[0], r[3]};
			int[] mirrorY = {r[0], y0 + y1 - r[3], r[2], y0 + y1 - r[1]};
			assertTrue(rs.stream().anyMatch(o -> java.util.Arrays.equals(o, mirrorX)), "left/right");
			assertTrue(rs.stream().anyMatch(o -> java.util.Arrays.equals(o, mirrorY)), "top/bottom");
		}
	}

	@Test
	void linesAreOnePixelAndArmsNeverMeet() {
		List<int[]> rs = brackets(0, 0, 4, 4, 0, false);
		for (int[] r : rs) assertTrue(r[2] - r[0] == LockOn.LINE || r[3] - r[1] == LockOn.LINE);
		// Top-left across arm and top-right across arm don't touch on a tiny box.
		assertTrue(rs.get(0)[2] <= rs.get(2)[0]);
	}

	@Test
	void theGapShrinksForAFarBoxAndArmsStayReadable() {
		// Box sizes from LockOnRenderer at GUI scale 4 (1080 px high, 70° view): a husk 0.6 × 1.95 blocks at 3, 10 and 20 blocks.
		assertEquals(LockOn.GAP, LockOn.gap(39, 128), "3 blocks");
		assertEquals(2, LockOn.gap(12, 38), "10 blocks");
		assertEquals(LockOn.MIN_GAP, LockOn.gap(6, 19), "20 blocks");
		assertEquals(LockOn.MIN_GAP, LockOn.gap(1, 1));
		// At 20 blocks the brackets stand 1 px off the box, and each arm is still the 3 px minimum (12 screen px at scale 4).
		List<int[]> far = brackets(100, 50, 106, 69, 0, false);
		assertEquals(100 - 1 - LockOn.LINE, far.get(0)[0]);
		assertEquals(LockOn.MIN_ARM, far.get(0)[2] - far.get(0)[0]);
		// The reticle round a far mob is at most twice its width plus the lines, not a body's width off on each side.
		assertTrue(far.get(2)[2] - far.get(0)[0] <= 6 + 2 * (LockOn.MIN_GAP + LockOn.LINE));
	}

	@Test
	void armIsAQuarterWithinBounds() {
		assertEquals(LockOn.MIN_ARM, LockOn.arm(8, 8));
		assertEquals(5, LockOn.arm(20, 40));
		assertEquals(LockOn.MAX_ARM, LockOn.arm(200, 300));
	}

	@Test
	void staticWithoutMotion() {
		List<int[]> a = brackets(10, 10, 30, 50, 0, false);
		for (long t = 0; t < 2 * LockOn.BREATH_MS; t += 97) {
			List<int[]> b = brackets(10, 10, 30, 50, t, false);
			for (int i = 0; i < a.size(); i++) assertArrayEquals(a.get(i), b.get(i));
		}
	}

	@Test
	void breathesByOneWholePixelSlowly() {
		assertTrue(LockOn.BREATH <= Theme.MOTION_SLIDE, "quiet motion");
		assertTrue(LockOn.BREATH_MS >= 2000, "slow");
		assertEquals(0, LockOn.breath(0, true));
		assertEquals(LockOn.BREATH, LockOn.breath(LockOn.BREATH_MS / 2, true));
		assertEquals(0, LockOn.breath(LockOn.BREATH_MS, true));
		assertEquals(0, LockOn.breath(-1, false));
		int[] out = brackets(10, 10, 30, 50, LockOn.BREATH_MS / 2, true).get(0);
		int[] still = brackets(10, 10, 30, 50, 0, true).get(0);
		assertEquals(still[0] - LockOn.BREATH, out[0]);
	}

	@Test
	void encloseRoundsOutwards() {
		assertArrayEquals(new int[] {-3, 4, 11, 9}, LockOn.enclose(-2.5, 4.0, 10.2, 8.01));
	}

	@Test
	void emptyBoxDrawsNothing() {
		assertTrue(brackets(5, 5, 5, 9, 0, true).isEmpty());
	}

	@Test
	void onlyLockOnHasBracketsAndBoxIsTheHeavyOne() {
		assertTrue(HighlightStyle.LOCK_ON.brackets());
		assertFalse(HighlightStyle.BOX.brackets());
		assertFalse(HighlightStyle.OUTLINE.brackets());
		assertEquals(2f, HighlightStyle.BOX.outlineWidth());
		assertEquals(1f, HighlightStyle.LOCK_ON.outlineWidth());
		assertEquals(1f, HighlightStyle.OUTLINE.outlineWidth());
	}
}
