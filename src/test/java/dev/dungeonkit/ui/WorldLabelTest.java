package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.DungeonClass;
import org.junit.jupiter.api.Test;

class WorldLabelTest {
	private static final float EPS = 1e-6f;

	/** Snow is the brightest ground there is, coal about the darkest. */
	@Test
	void everyLabelColourIsReadableOnItsPlate() {
		for (int ground : new int[] {0xF5F8FA, 0x101010}) {
			int plate = Contrast.over(Theme.BG_PANEL, ground);
			for (int n = 1; n <= Theme.seriesSize(); n++) {
				assertTrue(Contrast.ratio(Theme.series(n), plate) >= 3, "series " + n + " on " + Integer.toHexString(ground));
			}
			for (DungeonClass c : DungeonClass.values()) {
				assertTrue(Contrast.ratio(Theme.classColour(c), plate) >= 4, c + " on " + Integer.toHexString(ground));
			}
			for (int c : new int[] {Theme.SUCCESS, Theme.SUCCESS_CB, Theme.INFO, Theme.TEXT_PRIMARY}) {
				assertTrue(Contrast.ratio(c, plate) >= 4, Integer.toHexString(c) + " on " + Integer.toHexString(ground));
			}
		}
	}

	/** Competitive has its own white, but the first lantern pair keeps the violet its box and beam have. */
	@Test
	void inCompetitiveOnlyTheWhiteChangesAndAllAreReadable() {
		for (Look look : new Look[] {Look.VIGIL, Look.COMPETITIVE, Look.COMPETITIVE_BARE}) {
			assertEquals(Theme.PLAIN_PRIMARY, look.label(Theme.TEXT_PRIMARY));
			for (int n = 1; n <= Theme.seriesSize(); n++) assertEquals(Theme.series(n), look.label(Theme.series(n)));
			for (int c : new int[] {Theme.SUCCESS, Theme.SUCCESS_CB, Theme.INFO}) assertEquals(c, look.label(c));
		}
		assertEquals(Theme.TEXT_PRIMARY, Look.CRYPTLIGHT.label(Theme.TEXT_PRIMARY));
	}

	/** The plate reaches 2 px below the anchor and has to stay clear of the head under it at every size. */
	@Test
	void thePlateStaysOffTheMobBelowIt() {
		double foot = 2 * WorldLabel.BASE_SCALE * WorldLabel.MAX_FACTOR;
		assertTrue(foot < WorldLabel.MOB_GAP);
		assertEquals(10 * WorldLabel.BASE_SCALE * WorldLabel.MAX_FACTOR, WorldLabel.MAX_HEIGHT, 1e-9,
				"8 px of text, 1 px of stone and the lit line above the anchor");
	}

	/** The name is 0.025 blocks a pixel: its background starts 1 px over the text, whose top is half a block over the head. */
	@Test
	void aTagStaysOffTheNameBelowItAtEverySize() {
		double foot = 2 * WorldLabel.BASE_SCALE * WorldLabel.MAX_FACTOR;
		double nameTop = 0.5 + 0.025;
		WorldLabel l = WorldLabel.overName("M", 5, 70, -3, 1.8, false, Theme.CLASS_MAGE);
		assertTrue(l.y() - foot > 70 + 1.8 + nameTop);
		assertTrue(l.y() - foot < 70 + 1.8 + nameTop + 0.1, "and not far above it");
		WorldLabel higher = WorldLabel.overName("M", 5, 70, -3, 1.8, true, Theme.CLASS_MAGE);
		assertEquals(9 * 1.15 * 0.025, higher.y() - l.y(), 1e-6, "as far as the game moves the name");
	}

	@Test
	void aLabelKnowsHowFarItMoved() {
		WorldLabel l = new WorldLabel("M", 5, 72, -3, Theme.INFO).from(4, 70, -3, 5, 70.5, -3.5);
		assertEquals(new WorldLabel("M", 5, 72, -3, Theme.INFO, 1, 0.5, -0.5), l);
	}

	@Test
	void emptyTextIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> new WorldLabel("", 0, 0, 0, Theme.INFO));
		assertThrows(IllegalArgumentException.class, () -> new WorldLabel(null, 0, 0, 0, Theme.INFO));
	}

	@Test
	void overMobSitsAGapAboveItsHead() {
		WorldLabel l = WorldLabel.overMob("2", 5, 70, -3, 1.8, Theme.TEXT_PRIMARY);
		assertEquals(5, l.x());
		assertEquals(70 + 1.8 + WorldLabel.MOB_GAP, l.y(), 1e-9);
		assertEquals(-3, l.z());
	}

	@Test
	void scaleIsVanillaSizeAtTheReferenceDistance() {
		assertEquals(WorldLabel.BASE_SCALE, WorldLabel.scale(WorldLabel.REFERENCE_DISTANCE), EPS);
	}

	@Test
	void scaleKeepsTheScreenSizeInTheMiddleRange() {
		// On screen size ~ scale / distance: constant between the clamps.
		double atRef = WorldLabel.scale(8) / 8.0;
		for (double d : new double[] {4, 6, 12, 16, 20}) assertEquals(atRef, WorldLabel.scale(d) / d, 1e-7, "d=" + d);
	}

	@Test
	void scaleIsClampedNearAndFar() {
		float min = (float) (WorldLabel.BASE_SCALE * WorldLabel.MIN_FACTOR);
		float max = (float) (WorldLabel.BASE_SCALE * WorldLabel.MAX_FACTOR);
		assertEquals(min, WorldLabel.scale(0), EPS, "never zero, so it never vanishes up close");
		assertEquals(min, WorldLabel.scale(1), EPS, "does not balloon up close");
		assertEquals(max, WorldLabel.scale(30), EPS, "does not grow forever far away");
		assertEquals(max, WorldLabel.scale(1_000), EPS);
		assertTrue(WorldLabel.scale(10) > WorldLabel.scale(9), "grows with distance in the middle");
	}

	@Test
	void culledPastThirtyTwoBlocks() {
		WorldLabel l = new WorldLabel("a", 32, 0, 0, Theme.INFO);
		assertEquals(32 * 32, l.distanceSq(0, 0, 0), 1e-9);
		assertTrue(WorldLabel.visible(l.distanceSq(0, 0, 0)), "exactly at the edge still draws");
		assertFalse(WorldLabel.visible(l.distanceSq(-0.1, 0, 0)));
		assertEquals(3 * 3 + 4 * 4, new WorldLabel("a", 3, 4, 0, Theme.INFO).distanceSq(0, 0, 0), 1e-9);
	}
}
