package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorldHighlightTest {
	@Test
	void chestBoxHugsTheChestModel() {
		WorldHighlight h = WorldHighlight.chest(3, 70, -5, Theme.SUCCESS, true);
		assertEquals(3 + 1 / 16.0, h.minX());
		assertEquals(70, h.minY());
		assertEquals(-5 + 1 / 16.0, h.minZ());
		assertEquals(4 - 1 / 16.0, h.maxX());
		assertEquals(70 + 14 / 16.0, h.maxY());
		assertEquals(-4 - 1 / 16.0, h.maxZ());
	}

	@Test
	void filledUsesTheTokenColourAtTwelvePercent() {
		WorldHighlight h = WorldHighlight.chest(0, 0, 0, Theme.SUCCESS, true);
		assertEquals(Theme.SUCCESS, h.outline());
		assertEquals(0x1F3FB950, h.fill(), "0.12 * 255 rounds to 31");
		assertTrue(h.filled());
	}

	@Test
	void outlineOnlyHasNoFill() {
		WorldHighlight h = WorldHighlight.chest(0, 0, 0, Theme.DANGER, false);
		assertEquals(Theme.DANGER, h.outline());
		assertFalse(h.filled());
	}

	@Test
	void wallSquareSitsAgainstTheWallInFrontOfAButton() {
		double d = 2 / 16.0 + 0.01, in = 2 / 16.0;
		// Facing north (-z): the wall is on the frame block's south face (z + 1).
		WorldHighlight n = WorldHighlight.wallSquare(3, 70, -5, 0, -1, Theme.SUCCESS);
		assertEquals(-4 - d, n.minZ(), 1e-9);
		assertEquals(-4, n.maxZ(), 1e-9);
		assertEquals(3 + in, n.minX(), 1e-9);
		assertEquals(4 - in, n.maxX(), 1e-9);
		assertEquals(70 + in, n.minY(), 1e-9);
		assertEquals(71 - in, n.maxY(), 1e-9);
		// Facing south (+z): north face (z).
		WorldHighlight s = WorldHighlight.wallSquare(3, 70, -5, 0, 1, Theme.SUCCESS);
		assertEquals(-5, s.minZ(), 1e-9);
		assertEquals(-5 + d, s.maxZ(), 1e-9);
		// Facing east (+x): west face (x).
		WorldHighlight e = WorldHighlight.wallSquare(3, 70, -5, 1, 0, Theme.SUCCESS);
		assertEquals(3, e.minX(), 1e-9);
		assertEquals(3 + d, e.maxX(), 1e-9);
		assertEquals(-5 + in, e.minZ(), 1e-9);
		// Facing west (-x): east face (x + 1).
		WorldHighlight w = WorldHighlight.wallSquare(3, 70, -5, -1, 0, Theme.SUCCESS);
		assertEquals(4 - d, w.minX(), 1e-9);
		assertEquals(4, w.maxX(), 1e-9);
		assertTrue(w.filled());
		assertEquals(Theme.SUCCESS, w.outline());
	}

	@Test
	void wallSquareNeedsAWallFacing() {
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> WorldHighlight.wallSquare(0, 0, 0, 0, 0, Theme.SUCCESS));
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> WorldHighlight.wallSquare(0, 0, 0, 1, 1, Theme.SUCCESS));
	}

	@Test
	void fixedBoxesDoNotMove() {
		assertFalse(WorldHighlight.chest(0, 0, 0, Theme.SUCCESS, true).moving());
		assertFalse(WorldHighlight.mob(1, 70, 2, 0.6, 1.8, Theme.INFO, false).moving());
	}

	@Test
	void movingMobCarriesItsLastTickMotion() {
		WorldHighlight h = WorldHighlight.mob(1, 70, 2, 0.8, 70.5, 2, 0.6, 1.8, Theme.INFO, false);
		assertTrue(h.moving());
		assertEquals(0.2, h.dx(), 1e-9);
		assertEquals(-0.5, h.dy(), 1e-9);
		assertEquals(0, h.dz());
		assertEquals(0.7, h.minX(), 1e-9, "the box itself sits where the mob is now");
		assertEquals(70, h.minY());
	}

	@Test
	void lagFollowsThePartialTick() {
		assertEquals(1, WorldHighlight.lag(0), "start of the tick: where the mob was");
		assertEquals(0.75, WorldHighlight.lag(0.25f), 1e-6);
		assertEquals(0, WorldHighlight.lag(1), "end of the tick: where it is");
		assertEquals(0, WorldHighlight.lag(1.5f));
		assertEquals(1, WorldHighlight.lag(-0.1f));
		assertEquals(1, WorldHighlight.lag(Float.NaN));
	}

	@Test
	void bandIsAThinBeltRoundTheMiddleThatMovesWithTheBox() {
		WorldHighlight box = WorldHighlight.mob(1, 70, 2, 0.5, 70, 2, 0.6, 3, Theme.INFO, false);
		WorldHighlight band = box.band();
		assertEquals(71.5, (band.minY() + band.maxY()) / 2, 1e-9);
		assertEquals(0.3, band.maxY() - band.minY(), 1e-9);
		assertEquals(box.minX(), band.minX());
		assertEquals(box.maxZ(), band.maxZ());
		assertEquals(box.outline(), band.outline());
		assertEquals(0.5, band.dx(), 1e-9);
		assertFalse(band.filled(), "an outline-only box has an outline-only band");
	}

	@Test
	void blockBoxSitsJustOutsideTheBlock() {
		WorldHighlight h = WorldHighlight.block(3, 70, -2, Theme.INFO);
		assertTrue(h.minX() < 3 && h.minY() < 70 && h.minZ() < -2, "or its faces fight with the block's own");
		assertTrue(h.maxX() > 4 && h.maxY() > 71 && h.maxZ() > -1);
		assertEquals(1, h.maxX() - h.minX(), 0.05);
		assertTrue(h.filled());
	}
}
