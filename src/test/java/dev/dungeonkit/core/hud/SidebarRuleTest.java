package dev.dungeonkit.core.hud;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.hud.SidebarRule.Hide;
import org.junit.jupiter.api.Test;

class SidebarRuleTest {
	private static final SidebarSize SIZE = new SidebarSize(124, 11);
	private final SidebarRule rule = new SidebarRule();

	private boolean hidden(Hide hide, boolean inDungeon, boolean dragons, boolean covered, long now) {
		rule.update(hide, SIZE, inDungeon, dragons, covered, now);
		return rule.hidden();
	}

	// Size

	/** Vanilla's numbers by hand: 480x270, 11 lines: bottom 135 + 33, lines from 69, title from 60, background from 59. */
	@Test
	void sizeIsVanillas() {
		assertEquals(new Rect(351, 59, 128, 109), SIZE.on(480, 270));
		assertEquals(new Rect(831, 194, 128, 109), SIZE.on(960, 540));
		assertEquals(new Rect(375, 125, 104, 10), new SidebarSize(100, 0).on(480, 270), "only a title");
		assertEquals(new Rect(375, 113, 104, 28), new SidebarSize(100, 2).on(480, 271), "halves are cut off");
	}

	@Test
	void aScoreCountsOnlyIfItShows() {
		assertEquals(50, SidebarSize.lineWidth(50, 0, 6));
		assertEquals(68, SidebarSize.lineWidth(50, 12, 6));
	}

	@Test
	void theLargerOfTwoInBothDirections() {
		assertSame(SIZE, SIZE.or(null));
		assertSame(SIZE, SIZE.or(new SidebarSize(10, 11)));
		assertEquals(new SidebarSize(130, 11), SIZE.or(new SidebarSize(130, 3)));
		assertEquals(new SidebarSize(124, 15), SIZE.or(new SidebarSize(3, 15)));
	}

	// Rule

	@Test
	void ifCoveredHidesItAtOnceAndOnlyWhileCovered() {
		assertFalse(hidden(Hide.IF_COVERED, true, false, false, 0));
		assertTrue(hidden(Hide.IF_COVERED, true, false, true, 16));
		assertTrue(hidden(Hide.IF_COVERED, true, false, false, 1_015));
		assertFalse(hidden(Hide.IF_COVERED, true, false, false, 1_016));
	}

	/** A panel that comes and goes, or whose edge eases back and forth over the sidebar's. */
	@Test
	void doesNotFlicker() {
		int changes = 0;
		boolean last = false;
		for (long now = 0; now < 20_000; now += 16) {
			boolean h = hidden(Hide.IF_COVERED, true, false, now / 300 % 2 == 0, now);
			if (h != last) changes++;
			last = h;
		}
		assertEquals(1, changes);
	}

	@Test
	void neverAndInRuns() {
		assertFalse(hidden(Hide.NEVER, true, false, true, 0));
		assertTrue(hidden(Hide.IN_RUNS, true, false, false, 1));
		assertTrue(hidden(Hide.IN_RUNS, true, true, false, 2), "chosen by the player, so in the last phase too");
		assertNull(rule.room());
		assertFalse(hidden(Hide.IF_COVERED, true, false, false, 3), "a new choice shows at once");
	}

	@Test
	void backAtOnceOutsideADungeon() {
		for (Hide h : Hide.values()) {
			hidden(h, true, false, true, 0);
			for (boolean dragons : new boolean[] {false, true}) {
				assertFalse(hidden(h, false, dragons, true, 1), h.name());
				assertNull(rule.room());
			}
		}
	}

	@Test
	void inTheLastPhaseThePanelsMakeRoomInstead() {
		assertTrue(hidden(Hide.IF_COVERED, true, false, true, 0));
		assertNull(rule.room());
		assertFalse(hidden(Hide.IF_COVERED, true, true, true, 1));
		assertEquals(SIZE, rule.room());
		assertFalse(hidden(Hide.NEVER, true, true, true, 2));
		assertNull(rule.room(), "never: both are drawn, as the player wants");
		assertTrue(hidden(Hide.IF_COVERED, true, false, true, 3), "the fight is over");
	}

	@Test
	void theRoomOnlyGrowsWhileThePhaseLasts() {
		rule.update(Hide.IF_COVERED, new SidebarSize(100, 12), true, true, false, 0);
		rule.update(Hide.IF_COVERED, new SidebarSize(120, 10), true, true, false, 1);
		assertEquals(new SidebarSize(120, 12), rule.room());
		rule.update(Hide.IF_COVERED, null, true, true, false, 2);
		assertNull(rule.room(), "no sidebar, nothing to make room for");
		rule.update(Hide.IF_COVERED, new SidebarSize(90, 9), true, true, false, 3);
		assertEquals(new SidebarSize(90, 9), rule.room());
	}
}
