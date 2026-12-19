package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** The big number of a panel about one value, its sigil and its gold (docs/DESIGN.md "Identity"). */
class PanelHeroTest {
	private static final int MS = Theme.MOTION_MOVE_MS;
	private final AtomicInteger measured = new AtomicInteger();

	private Panel panel() {
		return new Panel(s -> {
			measured.incrementAndGet();
			return s.length() * 6;
		}).motion(UiPrefs.fixed(false, false));
	}

	private static Panel score(Panel p, long now, int n) {
		p.now(now).header("Score", "S", Theme.TEXT_PRIMARY).clearRows();
		p.hero(null, "/ 300").count(n, "", "");
		p.row("Crypts", "5");
		return p.layout();
	}

	@Test
	void theBigNumberStandsAboveTheRowsAndCosts22Px() {
		Panel p = panel().header("Score", null, 0);
		p.row("Crypts", "5");
		int plain = p.layout().height();
		p.resetWidth();
		score(p, 0, 278);
		assertEquals(19, p.heroY());
		assertEquals(19 + 22, p.rowY(0));
		assertEquals(plain + 22, p.height());
	}

	@Test
	void withoutRowsTheUsualPaddingIsBelowIt() {
		Panel p = panel().header("Room", null, 0);
		p.hero("3/5", "secrets");
		assertEquals(19 + 18 + Theme.PAD_Y, p.layout().height());
	}

	@Test
	void theWidthFitsTwiceTheNumberAndItsUnit() {
		Panel p = panel();
		p.hero("12:34", "total");
		p.layout();
		assertEquals(p.contentX() + 2 * 30 + Theme.NOTE_GAP, p.heroUnitX());
		assertEquals(p.heroUnitX() + 30, p.contentRight());
	}

	@Test
	void aNumberWithoutAUnitNeedsNoGap() {
		Panel p = panel();
		p.hero("12:34", null);
		assertEquals(p.contentX() + 2 * 30, p.layout().contentRight());
	}

	@Test
	void unknownIsAMutedDash() {
		Panel p = panel();
		Panel.Row hero = p.hero(null, null).valueColour(Theme.GOLD);
		assertEquals(Theme.UNKNOWN, hero.shownValue());
		assertEquals(Theme.TEXT_MUTED, hero.shownColour());
	}

	@Test
	void itCountsLikeARowAndItsUnitStaysPut() {
		Panel p = panel();
		assertEquals("98", score(p, 0, 98).hero().shownValue());
		score(p, 0, 278);
		assertEquals("98", p.hero().shownValue());
		assertTrue(p.counting());
		int unit = p.heroUnitX(), width = p.width();
		for (int t = 0; t <= MS; t += 10) {
			p.now(t).layout();
			assertEquals(unit, p.heroUnitX(), "t=" + t);
			assertEquals(width, p.width(), "t=" + t);
		}
		assertEquals("278", p.hero().shownValue());
		assertFalse(p.counting());
	}

	@Test
	void anotherUnitIsStillTheSameNumber() {
		Panel p = score(panel(), 0, 278);
		p.clearRows().hero(null, "12 to S+").count(288, "", "");
		assertEquals("278", p.layout().hero().shownValue());
	}

	@Test
	void aPanelRebuiltWithoutItHasNone() {
		Panel p = score(panel(), 0, 100);
		p.clearRows().row("Crypts", "5");
		assertNull(p.layout().hero());
		assertEquals(19, p.rowY(0));
		p.clearRows();
		assertEquals("200", score(p, 0, 200).hero().shownValue(), "it wasn't there, so it doesn't count from 100");
	}

	@Test
	void settledFramesMeasureNothing() {
		Panel p = score(panel(), 0, 100);
		String settled = p.hero().shownValue();
		int before = measured.get();
		for (int t = 1; t < 100; t++) p.now(t).layout();
		assertEquals(before, measured.get());
		assertSame(settled, p.hero().shownValue());
	}

	@Test
	void aPanelHasTheModsMarkUntilItGetsItsOwnSigil() {
		assertSame(Sigil.MARK, panel().sigil());
		assertSame(Sigil.CRYSTAL, panel().sigil(Sigil.CRYSTAL).sigil());
	}

	@Test
	void goldIsSetAndCleared() {
		Panel p = panel();
		assertFalse(p.gold());
		p.gold(true);
		assertTrue(p.gold());
		assertFalse(p.gold(false).gold());
	}

	/** Regression: the big number's width replaced the room kept instead of joining it. */
	@Test
	void roomKeptForARowStaysBesideABigNumber() {
		Panel p = new Panel(t -> t.length() * 6).header("Run", null, 0);
		p.reserve("Secrets", null, "a much longer value");
		p.hero("1:30", null);
		p.row("Secrets", "1");
		int kept = p.layout().width();
		p.clearRows();
		p.hero("1:30", null);
		p.row("Secrets", "a much longer value");
		assertEquals(kept, p.layout().width());
	}

	/** Room for a longer number and unit, in each look as wide as the panel gets once they are there. */
	@Test
	void roomForALongerNumberIsKeptInEveryLook() {
		ToIntFunction<String> six = t -> t.length() * 6;
		for (Look look : List.of(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)) {
			for (String status : new String[] {"F7", null}) {
				Panel p = new Panel(six);
				p.header("Run", status, Theme.TEXT_SECONDARY).clearRows().hero("9:59", "Boss");
				p.reserveHero("Run", "00:00", status, "Clear");
				int kept = p.layout(look).width();
				p.clearRows().hero("10:00", "Clear");
				assertEquals(kept, p.layout(look).width(), look + ", status " + status);
				Panel none = new Panel(six);
				none.header("Run", status, Theme.TEXT_SECONDARY).clearRows().hero("9:59", "Boss");
				assertTrue(none.layout(look).width() < kept, look + ", status " + status);
			}
		}
	}
}
