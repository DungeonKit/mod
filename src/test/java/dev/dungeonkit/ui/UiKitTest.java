package dev.dungeonkit.ui;

import dev.dungeonkit.core.hud.ToastSpots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.config.Config;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class UiKitTest {
	private static final UiPrefs NORMAL = UiPrefs.fixed(false, false);
	private static final UiPrefs REDUCED = UiPrefs.fixed(true, false);
	private static final UiPrefs CB = UiPrefs.fixed(false, true);
	/** Every character 6px wide, like most of the vanilla font's digits. */
	private static final ToIntFunction<String> SIX = s -> s.length() * 6;
	private static final float EPS = 1e-4f;

	// Motion / Tween

	@Test
	void easeOutCubicEndpointsAndShape() {
		assertEquals(0f, Motion.easeOutCubic(0f), EPS);
		assertEquals(1f, Motion.easeOutCubic(1f), EPS);
		assertEquals(0.875f, Motion.easeOutCubic(0.5f), EPS); // 1 - 0.5^3
		assertEquals(0f, Motion.easeOutCubic(-3f), EPS);
		assertEquals(1f, Motion.easeOutCubic(7f), EPS);
		assertTrue(Motion.easeOutCubic(0.25f) > 0.25f, "ease-out runs ahead of linear");
	}

	/** What appears comes the whole way from {@code distance} to its place and never goes past it. */
	@Test
	void approachEasesToItsPlaceWithoutOvershoot() {
		assertEquals(2f, Motion.approach(0, 2, Theme.MOTION_ENTER_MS), EPS);
		assertEquals(2f, Motion.approach(-10, 2, Theme.MOTION_ENTER_MS), EPS);
		assertEquals(0f, Motion.approach(Theme.MOTION_ENTER_MS, 2, Theme.MOTION_ENTER_MS), EPS);
		assertEquals(0f, Motion.approach(10_000, 2, Theme.MOTION_ENTER_MS), EPS);
		float last = 2f;
		for (long t = 1; t <= Theme.MOTION_ENTER_MS + 50; t++) {
			float at = Motion.approach(t, 2, Theme.MOTION_ENTER_MS);
			assertTrue(at >= 0f && at <= last, "towards its place and never past it at " + t + ": " + at);
			last = at;
		}
	}

	/** Nothing slides more than 2 px; what appears takes 120–160 ms. */
	@Test
	void motionTokensAreQuiet() {
		assertTrue(Theme.MOTION_SLIDE > 0 && Theme.MOTION_SLIDE <= 2, "slide " + Theme.MOTION_SLIDE);
		for (int ms : new int[] {Theme.MOTION_ENTER_MS, Theme.MOTION_OPEN_MS}) {
			assertTrue(ms >= 120 && ms <= 160, "appear " + ms);
		}
		for (float p = 0f; p <= 1f; p += 0.05f) {
			int off = Entrance.offset(p);
			assertTrue(off >= 0 && off <= 2, "screen offset " + off + " at " + p);
		}
	}

	@Test
	void progressClampsAndHandlesZeroDuration() {
		assertEquals(0f, Motion.progress(-5, 100), EPS);
		assertEquals(0.5f, Motion.progress(50, 100), EPS);
		assertEquals(1f, Motion.progress(150, 100), EPS);
		assertEquals(1f, Motion.progress(0, 0), EPS);
	}

	@Test
	void tweenEasesToTargetOverDuration() {
		Tween t = new Tween(NORMAL, 200, 0);
		t.target(100, 1_000);
		assertEquals(0, t.value(1_000), 1e-9);
		assertEquals(87.5, t.value(1_100), 1e-4);
		assertEquals(100, t.value(1_200), 1e-9);
		assertFalse(t.animating(1_300));
	}

	@Test
	void tweenRetargetStartsFromCurrentValueWithoutJump() {
		Tween t = new Tween(NORMAL, 200, 0);
		t.target(100, 0);
		double mid = t.value(100);
		t.target(0, 100);
		assertEquals(mid, t.value(100), 1e-9);
		assertTrue(t.value(150) < mid);
		assertEquals(0, t.value(300), 1e-9);
	}

	@Test
	void tweenSameTargetDoesNotRestart() {
		Tween t = new Tween(NORMAL, 200, 0);
		t.target(100, 0);
		t.target(100, 150); // would restart the ease if it reset the clock
		assertEquals(100, t.value(200), 1e-9);
	}

	@Test
	void reduceMotionMakesTweenInstant() {
		Tween t = new Tween(REDUCED, 200, 0);
		t.target(100, 0);
		assertEquals(100, t.value(0), 1e-9);
		assertFalse(t.animating(0));
	}

	@Test
	void reduceMotionReadLiveFromConfig() {
		Config config = new Config();
		UiPrefs prefs = UiPrefs.of(config);
		Tween t = new Tween(prefs, 200, 0);
		t.target(100, 0);
		assertTrue(t.value(50) < 100);
		config.global().set(Config.REDUCE_MOTION, true);
		assertEquals(100, t.value(50), 1e-9);
		assertFalse(prefs.colourblind());
		config.global().set(Config.COLOURBLIND, true);
		assertTrue(prefs.colourblind());
	}

	// Panel

	private static Panel panel() {
		return new Panel(SIX);
	}

	@Test
	void panelWidthFromWidestRowPlusPadding() {
		Panel p = panel();
		p.row("Secrets", "12/14"); // 42 + 8 + 30 = 80
		p.row("Crypts", "5"); // 36 + 8 + 6 = 50
		p.layout();
		assertEquals(Theme.ACCENT_BAR + 80 + Theme.PAD_X * 2, p.width());
		assertEquals(Theme.PAD_Y * 2 + 2 * Theme.LINE_HEIGHT + Theme.ROW_GAP, p.height());
		assertEquals(p.width() - Theme.PAD_X, p.contentRight());
	}

	@Test
	void panelAutoWidthNeverShrinksUntilReset() {
		Panel p = panel();
		p.row("Time", "10:00.0").valueColour(Theme.TEXT_PRIMARY);
		int wide = p.layout().width();
		p.clearRows().row("Time", "9.9");
		assertEquals(wide, p.layout().width(), "shorter value keeps the reserved width");
		p.resetWidth();
		assertTrue(p.layout().width() < wide);
	}

	@Test
	void panelHeaderIsALabelOverARuleWithNoPicture() {
		Panel p = panel().header("Run splits", "F7", Theme.TEXT_SECONDARY);
		p.row("Blood", "0:31.2");
		p.layout();
		int content = 60 + Theme.LABEL_GAP + 12; // no sigil: the title starts where the labels do
		assertEquals(Theme.ACCENT_BAR + Theme.PAD_X * 2 + content, p.width());
		assertEquals(Theme.ACCENT_BAR + Theme.PAD_X, p.contentX());
		assertEquals(p.contentX(), p.titleX(), "the title lines up with the rows' labels");
		assertEquals(0, p.slabY(), "nothing stands above the stone");
		assertEquals(4, p.headerY());
		assertEquals(19, p.rowY(0), "14 of header, the rule, the padding");
		assertEquals(19 + Theme.LINE_HEIGHT + Theme.PAD_Y, p.height());
		assertEquals(14, p.seamY());
		assertEquals(12, p.statusWidth());
	}

	@Test
	void panelWithoutAHeaderHasNothingAboveTheStone() {
		Panel p = panel();
		p.row("Secrets", "12/14");
		p.layout();
		assertEquals(0, p.slabY());
		assertEquals(Theme.PAD_Y, p.rowY(0));
	}

	@Test
	void panelHeaderOnlyIsJustTheHeader() {
		Panel p = panel().header("Teammates", null, 0);
		p.layout();
		assertEquals(14 + 1 + 2, p.height(), "header, rule, the stone's bottom edge");
		assertEquals(0, p.statusWidth());
	}

	@Test
	void unknownValueShowsDashInMuted() {
		Panel p = panel();
		Panel.Row r = p.row("Score", null).valueColour(Theme.SUCCESS);
		assertEquals(Theme.UNKNOWN, r.shownValue());
		assertEquals(Theme.TEXT_MUTED, r.shownColour());
		Panel.Row known = p.row("Deaths", "0").valueColour(Theme.DANGER);
		assertEquals(Theme.DANGER, known.shownColour());
	}

	@Test
	void classDotIndentsLabelAndCountsInWidth() {
		Panel p = panel();
		Panel.Row r = p.row("Healer", "Alive").dot(Theme.CLASS_HEALER);
		p.layout();
		assertEquals(Theme.DOT + Theme.DOT_GAP, r.labelOffset());
		assertEquals(Theme.ACCENT_BAR + Theme.PAD_X * 2 + Theme.DOT + Theme.DOT_GAP + 36 + Theme.LABEL_GAP + 30, p.width());
	}

	@Test
	void labelColourDefaultsToSecondaryAndResetsOnReuse() {
		Panel p = panel();
		Panel.Row r = p.row("jeb_", "Dead").labelColour(Theme.TEXT_MUTED);
		assertEquals(Theme.TEXT_MUTED, r.labelColour());
		p.clearRows();
		Panel.Row again = p.row("Steve", "Mage 42");
		assertEquals(Theme.TEXT_SECONDARY, again.labelColour(), "reused row doesn't keep the dimmed label");
	}

	@Test
	void rowsAreReusedAndStringsMeasuredOnlyWhenChanged() {
		AtomicInteger calls = new AtomicInteger();
		Panel p = new Panel(s -> {
			calls.incrementAndGet();
			return s.length() * 6;
		});
		String label = "Secrets", value = "3/10";
		Panel.Row first = p.row(label, value);
		p.layout();
		int afterFirst = calls.get();
		for (int frame = 0; frame < 5; frame++) {
			p.clearRows();
			assertSame(first, p.row(label, value));
			p.layout();
		}
		assertEquals(afterFirst, calls.get(), "same strings are not re-measured");
		p.clearRows().row(label, "4/10");
		p.layout();
		assertEquals(afterFirst + 1, calls.get());
	}

	@Test
	void rowIndexOutsideCurrentRowsThrows() {
		Panel p = panel();
		p.row("a", "b");
		p.row("c", "d");
		p.clearRows().row("a", "b");
		assertEquals(1, p.rowCount());
		assertThrows(IndexOutOfBoundsException.class, () -> p.rowAt(1));
	}

	// Pill

	@Test
	void pillMetrics() {
		assertEquals(12 + Theme.PILL_PAD_X * 2, Pill.width(12));
		assertEquals(Theme.tint(Theme.TIER_S_PLUS), Pill.background(Theme.TIER_S_PLUS));
		assertEquals(Theme.LINE_HEIGHT, Pill.HEIGHT);
	}

	@Test
	void fadeMultipliesAlphaOnly() {
		assertEquals(0x80123456, Theme.fade(0xFF123456, 128 / 255f));
		assertEquals(0x00123456, Theme.fade(0xFF123456, -1f));
		assertEquals(Theme.BG_PANEL, Theme.fade(Theme.BG_PANEL, 2f));
	}

	// Delta

	@Test
	void deltaColourThresholds() {
		assertEquals(Theme.SUCCESS, Theme.delta(-1_200, false));
		assertEquals(Theme.SUCCESS, Theme.delta(0, false));
		assertEquals(Theme.SUCCESS, Theme.delta(49, false), "reads 0.0, so not behind");
		assertEquals(Theme.WARNING, Theme.delta(50, false));
		assertEquals(Theme.WARNING, Theme.delta(5_000, false));
		assertEquals(Theme.WARNING, Theme.delta(5_049, false), "reads +5.0");
		assertEquals(Theme.DANGER, Theme.delta(5_050, false), "reads +5.1");
		assertEquals(Theme.DANGER, Theme.delta(5_100, false));
	}

	@Test
	void deltaColourblindSwapsColours() {
		assertEquals(Theme.SUCCESS_CB, Theme.delta(-1_000, true));
		assertEquals(Theme.WARNING, Theme.delta(1_000, true));
		assertEquals(Theme.DANGER_CB, Theme.delta(9_000, true));
	}

	// Alerts

	@Test
	void alertFadesInHoldsAndFadesOut() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.DOOR, "Blood opened", null, Theme.DANGER, Severity.INFO, 1_000, 0);
		assertSame(Sigil.DOOR, a.sigil());
		assertEquals(0f, a.alpha(0), EPS);
		assertEquals(1f, a.alpha(Theme.MOTION_ENTER_MS), EPS);
		assertEquals(1f, a.alpha(Theme.MOTION_ENTER_MS + 1_000), EPS);
		float fading = a.alpha(Theme.MOTION_ENTER_MS + 1_000 + 100);
		assertTrue(fading > 0f && fading < 1f);
		assertEquals(Theme.MOTION_ENTER_MS + 1_000 + Theme.MOTION_EXIT_MS, a.totalMs());
		assertTrue(a.visible(a.totalMs() - 1));
		assertFalse(a.visible(a.totalMs()));
		assertNull(a.title(), "expired alert is forgotten");
	}

	@Test
	void alertComesDownTwoPixelsAndNeverPastItsPlace() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.DOOR, "Blood opened", null, Theme.DANGER, Severity.INFO, 1_000, 500);
		assertEquals(-Theme.MOTION_SLIDE, a.drop(500), "starts just above its place");
		assertEquals(0, a.drop(500 + Theme.MOTION_ENTER_MS), "in place when it is fully opaque");
		assertEquals(1f, a.alpha(500 + Theme.MOTION_ENTER_MS), EPS);
		for (long t = 500; t < 500 + a.totalMs(); t += 5) {
			int d = a.drop(t);
			assertTrue(d <= 0 && d >= -Theme.MOTION_SLIDE, "never below its place, never more than 2 px off: " + d + " at " + t);
		}
	}

	/** Title, then the subtitle 2 px below the title's shadow: nothing above, between or under them. */
	@Test
	void alertPartsStackWithoutOverlap() {
		assertEquals(Theme.HERO_HEIGHT + 2, Alerts.SUBTITLE_Y);
		assertEquals(Alerts.SUBTITLE_Y + 9, Alerts.HEIGHT);
	}

	/** Taking the sigil and the line away moved no title: it stands 48 px above the middle, as it did under the sigil. */
	@Test
	void theTitleStandsWhereItDid() {
		for (int h : new int[] {240, 270, 360, 540}) assertEquals(h / 2 - 48, Alerts.top(h));
	}

	@Test
	void alertStaysClearOfCrosshairAndBossBarAtEveryUsualSize() {
		for (int h : new int[] {240, 270, 360, 540}) {
			int top = Alerts.top(h);
			assertTrue(top + Alerts.HEIGHT < h / 2 - 7, "above the 15 px crosshair at height " + h);
			assertTrue(top - Theme.MOTION_SLIDE >= dev.dungeonkit.core.hud.HudStack.BELOW_BOSS_BAR, "below the boss bar at height " + h);
		}
	}

	@Test
	void newAlertReplacesCurrentAndRestartsTiming() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.KEY, "Key picked up", null, Theme.INFO, Severity.INFO, 1_000, 0);
		a.show(Sigil.KEY, "Mimic dead", Subtitle.detail("4 crypts"), Theme.SUCCESS, Severity.INFO, 1_000, 500);
		assertEquals("Mimic dead", a.title());
		assertEquals("4 crypts", a.subtitle());
		assertEquals(Theme.SUCCESS, a.colour());
		assertEquals(0f, a.alpha(500), EPS, "replacement fades in from the start");
		assertTrue(a.visible(500 + a.totalMs() - 1));
	}

	@Test
	void alertReduceMotionShowsFullyForTheSameTime() {
		Alerts a = new Alerts(REDUCED);
		a.show(Sigil.KEY, "S+ reached", null, Theme.TIER_S_PLUS, Severity.INFO, 1_000, 0);
		assertEquals(1f, a.alpha(0), EPS);
		assertEquals(0, a.drop(0));
		for (long t = 0; t < 400; t += 10) assertEquals(0, a.drop(t));
		assertEquals(1f, a.alpha(a.totalMs() - 1), EPS);
		assertEquals(0f, a.alpha(a.totalMs()), EPS);
	}

	@Test
	void clearedAlertIsHidden() {
		Alerts a = new Alerts(NORMAL);
		assertFalse(a.visible(0));
		a.show(Sigil.KEY, "x", null, Theme.INFO, Severity.INFO, 0);
		a.clear();
		assertFalse(a.visible(10));
		assertEquals(0f, a.alpha(10), EPS);
	}

	/** A key, blood and the Mimic call can come within a blink: what matters more stays until it can be read. */
	@Test
	void aLesserAlertWaitsUntilTheImportantOneWasRead() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 100);
		a.show(Sigil.MIMIC, "Mimic dead", Subtitle.detail("Called by Alex"), Theme.SUCCESS, Severity.INFO, 150);
		assertTrue(a.visible(150));
		assertEquals("Blood cleared", a.title());
		assertTrue(a.visible(100 + Alerts.MIN_READ_MS - 1));
		assertEquals("Blood cleared", a.title());
		long next = 100 + Alerts.MIN_READ_MS;
		assertTrue(a.visible(next));
		assertEquals("Mimic dead", a.title());
		assertEquals("Called by Alex", a.subtitle());
		assertSame(Sigil.MIMIC, a.sigil());
		assertEquals(0f, a.alpha(next), EPS, "it comes in like any other");
		assertTrue(a.visible(next + a.totalMs() - 1), "for its whole time");
		assertFalse(a.visible(next + a.totalMs()));
	}

	@Test
	void anEquallyImportantAlertWaitsToo() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.SEAL, "S reached", null, Theme.INFO, Severity.WARNING, 0);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		assertTrue(a.visible(0));
		assertEquals("S reached", a.title());
		assertTrue(a.visible(Alerts.MIN_READ_MS));
		assertEquals("Blood cleared", a.title());
	}

	@Test
	void whatMattersMoreOrWasReadIsReplacedAtOnce() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.KEY, "Wither key", null, Theme.INFO, Severity.INFO, 0);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 10);
		assertEquals("Blood cleared", a.title());
		a.show(Sigil.KEY, "Blood key", null, Theme.DANGER, Severity.INFO, 10 + Alerts.MIN_READ_MS);
		assertEquals("Blood key", a.title());
	}

	/** Blood cleared can take the estimate over S in the same moment: both are read, the one that matters more first. */
	@Test
	void anUnreadAlertComesBackAfterTheMoreImportantOne() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.SEAL, "S reached", Subtitle.detail("Estimate is 270 or more"), Theme.INFO, Severity.INFO, 100);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 100);
		assertEquals("Blood cleared", a.title());
		a.visible(100 + Alerts.MIN_READ_MS);
		assertEquals("S reached", a.title());
		assertEquals("Estimate is 270 or more", a.subtitle());

		a.clear();
		a.show(Sigil.SEAL, "S reached", null, Theme.INFO, Severity.INFO, 10_000);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 10_000 + Alerts.MIN_READ_MS);
		a.visible(10_000 + 2 * Alerts.MIN_READ_MS);
		assertEquals("Blood cleared", a.title(), "what was read doesn't come back");

		a.clear();
		a.show(Sigil.KEY, "Wither key", null, Theme.INFO, Severity.INFO, 20_000);
		a.show(Sigil.KEY, "Blood key", null, Theme.DANGER, Severity.WARNING, 20_010);
		a.visible(20_010 + Alerts.MIN_READ_MS);
		assertEquals("Blood key", a.title(), "the same kind is replaced for good");
	}

	@Test
	void anAlertNobodySawGoesBeforeOneThatWasCutShort() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.SEAL, "S reached", null, Theme.INFO, Severity.INFO, 0);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 10);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 20);
		assertEquals("Blood cleared", a.title());
		a.visible(20 + Alerts.MIN_READ_MS);
		assertEquals("Mimic dead", a.title());
	}

	@Test
	void theMoreImportantOfTwoWaitingAlertsIsKeptAndAnOldOneIsDropped() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		a.show(Sigil.SEAL, "S reached", null, Theme.INFO, Severity.WARNING, 10);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 20);
		a.visible(Alerts.MIN_READ_MS);
		assertEquals("S reached", a.title());
		assertTrue(a.visible(2 * Alerts.MIN_READ_MS));
		assertEquals("S reached", a.title(), "only one waits");

		// Nobody looked for a while (the HUD is hidden): yesterday's news isn't shown.
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 10_000);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 10_010);
		assertFalse(a.visible(60_000));
	}

	@Test
	void ofTwoEquallyImportantAlertsTheNewerOneWaits() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 10);
		a.show(Sigil.KEY, "Wither key", null, Theme.INFO, Severity.INFO, 20);
		a.complete(Sigil.MIMIC, "Mimic dead", Subtitle.detail("Called by Alex"), 30);
		a.visible(Alerts.MIN_READ_MS);
		assertEquals("Wither key", a.title());
		assertNull(a.subtitle(), "that was about another alert");
	}

	@Test
	void anAlertStaysBehindInItsWorld() {
		Alerts a = new Alerts(NORMAL);
		EventBus bus = new EventBus((e, t) -> {
			throw new AssertionError(t);
		});
		a.subscribe(bus);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 0);
		bus.post(WorldChangeEvent.INSTANCE);
		bus.post(WorldChangeEvent.INSTANCE);
		assertFalse(a.visible(10));
		assertFalse(a.visible(Alerts.MIN_READ_MS));
	}

	@Test
	void clearingAlsoForgetsTheWaitingAlert() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 0);
		a.clear();
		assertFalse(a.visible(Alerts.MIN_READ_MS));
	}

	@Test
	void anAlertCanBeCompletedWhileItIsThereOrWaiting() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.KEY, "Wither key", null, Theme.INFO, Severity.INFO, 0);
		a.complete(Sigil.KEY, "Wither key", Subtitle.detail("Picked up by Steve"), 300);
		assertEquals("Picked up by Steve", a.subtitle());
		assertEquals(1f, a.alpha(300), EPS, "it doesn't come in again");
		assertFalse(a.visible(a.totalMs()), "nor stay longer");
		a.complete(Sigil.KEY, "Wither key", Subtitle.detail("Picked up by Steve"), a.totalMs());
		assertFalse(a.visible(a.totalMs()), "gone is gone");

		a.show(Sigil.EYE, "Blood cleared", Subtitle.detail("The way to the boss is open"), Theme.SUCCESS, Severity.WARNING, 10_000);
		a.show(Sigil.KEY, "Wither key", null, Theme.INFO, Severity.INFO, 10_000);
		a.complete(Sigil.KEY, "Wither key", Subtitle.detail("Picked up by Alex"), 10_050);
		assertEquals("The way to the boss is open", a.subtitle(), "not its name");
		a.visible(10_000 + Alerts.MIN_READ_MS);
		assertEquals("Picked up by Alex", a.subtitle());
	}

	/** What was learned can be a list, which takes longer to read: it isn't cut short after 1 s, and who waited still comes. */
	@Test
	void anAlertCompletedWithAListStaysLongerAndIsReadFirst() {
		Alerts a = new Alerts(NORMAL);
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		assertTrue(a.complete(Sigil.EYE, "Blood cleared", Subtitle.detail("2 crypts"), 4_000, 0));
		assertEquals(1f, a.alpha(Theme.MOTION_ENTER_MS + 4_000), EPS);
		a.show(Sigil.SEAL, "S reached", null, Theme.INFO, Severity.INFO, 0);
		a.visible(1_999);
		assertEquals("Blood cleared", a.title());
		a.visible(2_000);
		assertEquals("S reached", a.title());
		a.show(Sigil.MIMIC, "Mimic dead", null, Theme.SUCCESS, Severity.INFO, 2_000 + Alerts.MIN_READ_MS);
		assertEquals("Mimic dead", a.title(), "others need no longer than before");
	}

	@Test
	void completingSaysWhetherTheAlertIsThere() {
		Alerts a = new Alerts(NORMAL);
		Subtitle s = Subtitle.detail("2 crypts");
		assertFalse(a.complete(Sigil.EYE, "Blood cleared", s, 4_000, 0));
		a.show(Sigil.SPEED, "Speed drops soon", null, Theme.WARNING, Severity.WARNING, 0);
		assertFalse(a.complete(Sigil.EYE, "Blood cleared", s, 4_000, 0));
		a.show(Sigil.EYE, "Blood cleared", null, Theme.SUCCESS, Severity.WARNING, 0);
		assertTrue(a.complete(Sigil.EYE, "Blood cleared", s, 4_000, 0), "waiting");
		a.visible(Alerts.MIN_READ_MS);
		assertEquals("2 crypts", a.subtitle());
		assertTrue(a.visible(Alerts.MIN_READ_MS + Theme.MOTION_ENTER_MS + 4_000));
	}

	// Toasts

	@Test
	void toastsShowAtMostThreeAndQueueTheRest() {
		Toasts t = new Toasts(NORMAL);
		for (int i = 0; i < 5; i++) t.push(Sigil.MARK, "T" + i, null, Theme.ACCENT, 1_000, 0);
		assertEquals(3, t.visible().size());
		assertEquals(2, t.waitingCount());
		assertEquals("T0", t.visible().get(0).title());

		long end = Theme.MOTION_MOVE_MS + 1_000 + Theme.MOTION_EXIT_MS;
		t.update(end - 1);
		assertEquals(3, t.visible().size());
		t.update(end);
		assertEquals(2, t.visible().size(), "the two queued ones take freed slots");
		assertEquals("T3", t.visible().get(0).title());
		assertEquals("T4", t.visible().get(1).title());
		assertEquals(0, t.waitingCount());
	}

	@Test
	void queuedToastTimeStartsWhenItBecomesVisible() {
		Toasts t = new Toasts(NORMAL);
		for (int i = 0; i < 4; i++) t.push(Sigil.MARK, "T" + i, null, Theme.ACCENT, 1_000, 0);
		long end = Theme.MOTION_MOVE_MS + 1_000 + Theme.MOTION_EXIT_MS;
		t.update(end);
		Toasts.Toast late = t.visible().get(0);
		assertEquals("T3", late.title());
		place(t, SIX);
		assertEquals(Theme.MOTION_SLIDE, t.slide(late, end), "starts just right of its place");
		assertEquals(0f, t.alpha(late, end), EPS, "and fades in from then");
		assertEquals(0, t.slide(late, end + Theme.MOTION_ENTER_MS));
	}

	@Test
	void toastFadesInWithATwoPixelSlideAndFadesOut() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast toast = t.push(Sigil.MARK, "New PB", "F7 4:07.3", Theme.SUCCESS, 1_000, 0);
		place(t, SIX);
		assertEquals(Theme.MOTION_SLIDE, t.slide(toast, 0), "2 px right of its place");
		assertEquals(0f, t.alpha(toast, 0), EPS);
		float half = t.alpha(toast, Theme.MOTION_ENTER_MS / 2);
		assertTrue(half > 0f && half < 1f, "fading in: " + half);
		for (long ms = 0; ms <= Theme.MOTION_MOVE_MS; ms++) {
			int s = t.slide(toast, ms);
			assertTrue(s >= 0 && s <= Theme.MOTION_SLIDE, "never past its place: " + s + " at " + ms);
		}
		assertEquals(0, t.slide(toast, Theme.MOTION_ENTER_MS));
		assertEquals(1f, t.alpha(toast, Theme.MOTION_ENTER_MS), EPS);
		assertEquals(1f, t.alpha(toast, Theme.MOTION_MOVE_MS + 1_000), EPS);
		float fading = t.alpha(toast, Theme.MOTION_MOVE_MS + 1_000 + 100);
		assertTrue(fading > 0f && fading < 1f);
		assertSame(t.visible(), t.visible(), "same view every frame");
	}

	private static void place(Toasts t, ToIntFunction<String> width) {
		t.place(new ToastSpots().begin(640, 360), 640, 360, width);
	}

	@Test
	void aToastIsMeasuredOnceAndANarrowerOneTakesTheWidthOfTheStack() {
		Toasts t = new Toasts(NORMAL);
		AtomicInteger measured = new AtomicInteger();
		ToIntFunction<String> six = s -> {
			measured.incrementAndGet();
			return SIX.applyAsInt(s);
		};
		int chrome = Toasts.TEXT_X + Theme.PAD_X;
		assertFalse(t.needsPlace(640, 360), "nothing visible");
		Toasts.Toast wide = t.push(Sigil.MARK, "PB", "F7 4:07.3", Theme.SUCCESS, 1_000, 0); // body is the wider line: 9 chars
		assertTrue(t.needsPlace(640, 360));
		place(t, six);
		assertFalse(t.needsPlace(640, 360));
		assertEquals(chrome + 54, wide.width());
		assertEquals(640 - 4 - wide.width(), wide.x());
		assertEquals(56, wide.y());
		Toasts.Toast narrow = t.push(Sigil.MARK, "Loot", null, Theme.INFO, 5_000, 10);
		place(t, six);
		assertEquals(3, measured.get(), "title and body of the first, title of the second");
		assertEquals(wide.width(), narrow.width(), "straight left edge");
		assertEquals(56 + 28 + 4, narrow.y());
		assertEquals(18, narrow.height());
	}

	@Test
	void aToastKeepsItsSpotAndWidthUntilItIsGone() {
		// Regression: the cards below moved up the moment the first one was gone, and all grew when a wider one came.
		Toasts t = new Toasts(NORMAL);
		int chrome = Toasts.TEXT_X + Theme.PAD_X;
		t.push(Sigil.MARK, "First", null, Theme.INFO, 100, 0);
		Toasts.Toast stays = t.push(Sigil.MARK, "Second", null, Theme.INFO, 5_000, 0);
		place(t, SIX);
		assertEquals(78, stays.y());
		t.update(Theme.MOTION_MOVE_MS + 100 + Theme.MOTION_EXIT_MS); // the first is gone
		Toasts.Toast wide = t.push(Sigil.MARK, "Wide wide wide", "x", Theme.INFO, 5_000, 1_000);
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(400, 60, 240, 100); // came up under the one that stays
		t.place(spots, 640, 360, SIX);
		assertEquals(78, stays.y());
		assertEquals(chrome + 36, stays.width());
		assertEquals(164, wide.y());
		assertEquals(chrome + 84, wide.width());
	}

	/** "DungeonKit ready" got its spot in the hub and then lay on the names of Party. */
	@Test
	void aPanelThatComesUpOnAToastSendsItToAnotherSpotIfThereIsOne() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast first = t.push(Sigil.MARK, "First", "x", Theme.INFO, 5_000, 0);
		Toasts.Toast second = t.push(Sigil.MARK, "Second", null, Theme.INFO, 5_000, 0);
		place(t, SIX);
		assertEquals(56, first.y());
		int w = first.width(), x = first.x();

		t.displace(first);
		assertTrue(t.needsPlace(640, 360));
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(500, 40, 140, 30);
		t.place(spots, 640, 360, SIX);
		assertEquals(88, second.y(), "the other one stays");
		assertEquals(88 + 18 + 4, first.y());
		assertEquals(w, first.width());
		assertEquals(x, first.x());
		assertFalse(t.needsPlace(640, 360), "once for each panel");

		t.displace(first);
		spots.begin(640, 360);
		spots.panel(500, 0, 140, 360);
		t.place(spots, 640, 360, SIX);
		assertEquals(110, first.y(), "nowhere to go, so it doesn't move");
		assertFalse(t.needsPlace(640, 360));
	}

	/** "Kit is short" came at Mort's line at GUI scale 4 with no free spot and stood on the panels for its whole time. */
	@Test
	void aNewToastWithNoFreeSpotIsReadForASecondOnly() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast late = t.push(Sigil.MARK, "Late", "x", Theme.INFO, 5_000, 0);
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(300, 0, 340, 360);
		t.place(spots, 640, 360, SIX);
		assertEquals(ToastSpots.TOP, late.y(), "on the panels, as a last resort");
		t.update(10);
		long landed = Theme.MOTION_MOVE_MS;
		assertEquals(1f, t.alpha(late, landed + Toasts.GIVE_WAY_MS));
		assertTrue(t.alpha(late, landed + Toasts.GIVE_WAY_MS + Theme.MOTION_EXIT_MS / 2) < 1f);
		t.displace(late);
		assertFalse(t.needsPlace(640, 360), "leaving, it isn't moved again");
	}

	/** Seen in the Wither King's phase in Competitive: "Kit is short" got its spot while the sidebar was away, and stood on it after. */
	@Test
	void whatComesBackOfTheGameMovesOnlyTheToastsOnIt() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast on = t.push(Sigil.MARK, "On", "x", Theme.INFO, 5_000, 0);
		Toasts.Toast beside = t.push(Sigil.MARK, "Beside", "x", Theme.INFO, 5_000, 0);
		place(t, SIX);
		assertFalse(t.needsPlace(640, 360));
		t.displaceFrom(500, 50, 140, 20); // lies on the first only
		assertTrue(t.needsPlace(640, 360));
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(500, 50, 140, 20);
		t.place(spots, 640, 360, SIX);
		assertTrue(on.y() >= 74, "below what came back: " + on.y());
		assertEquals(88, beside.y(), "the other stays");
		assertFalse(t.needsPlace(640, 360));
	}

	/** Seen at Maxor at GUI scale 4: "jeb_ is back" stood on half of the Crystals panel for its whole time. */
	@Test
	void aToastWithNowhereToGoLeavesEarly() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast early = t.push(Sigil.MARK, "Early", "x", Theme.INFO, 5_000, 0);
		Toasts.Toast late = t.push(Sigil.MARK, "Late", "x", Theme.INFO, 5_000, 0);
		place(t, SIX);
		long landed = Theme.MOTION_MOVE_MS;
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(400, 0, 240, 360);
		t.displace(early);
		t.place(spots, 640, 360, SIX);
		t.update(landed + 3_000);
		assertEquals(1f, t.alpha(early, landed + 3_000), "read for 3 s, it leaves from now");
		assertTrue(t.alpha(early, landed + 3_000 + Theme.MOTION_EXIT_MS / 2) < 1f);
		assertEquals(1f, t.alpha(late, landed + 4_000), "the other keeps its time");
		t.update(landed + 3_000 + Theme.MOTION_EXIT_MS);
		assertEquals(List.of(late), t.visible());

		Toasts fresh = new Toasts(NORMAL);
		Toasts.Toast just = fresh.push(Sigil.MARK, "Just", "x", Theme.INFO, 5_000, 0);
		place(fresh, SIX);
		fresh.displace(just);
		fresh.place(spots, 640, 360, SIX);
		fresh.update(100);
		assertEquals(1f, fresh.alpha(just, landed + Toasts.GIVE_WAY_MS), "just come, it is read for a second first");
		assertTrue(fresh.alpha(just, landed + Toasts.GIVE_WAY_MS + Theme.MOTION_EXIT_MS / 2) < 1f);
	}

	/** It moves no farther than it has to, and a toast that comes in the same frame doesn't land on it. */
	@Test
	void aDisplacedToastIsNotInItsOwnWayButInThatOfANewOne() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast first = t.push(Sigil.MARK, "First", "x", Theme.INFO, 5_000, 0);
		place(t, SIX);
		t.displace(first);
		Toasts.Toast next = t.push(Sigil.MARK, "Next", "x", Theme.INFO, 5_000, 0);
		ToastSpots spots = new ToastSpots().begin(640, 360);
		spots.panel(500, 40, 140, 20);
		t.place(spots, 640, 360, SIX);
		assertEquals(64, first.y());
		assertEquals(64 + 28 + 4, next.y());
	}

	@Test
	void theHoleOfAToastThatIsGoneIsFilled() {
		Toasts t = new Toasts(NORMAL);
		t.push(Sigil.MARK, "First", null, Theme.INFO, 100, 0);
		t.push(Sigil.MARK, "Second", null, Theme.INFO, 5_000, 0);
		place(t, SIX);
		t.update(Theme.MOTION_MOVE_MS + 100 + Theme.MOTION_EXIT_MS);
		Toasts.Toast next = t.push(Sigil.MARK, "Third", null, Theme.INFO, 5_000, 1_000);
		place(t, SIX);
		assertEquals(56, next.y());
	}

	@Test
	void aNarrowToastStaysNarrowWhereOnlyThatFits() {
		Toasts t = new Toasts(NORMAL);
		t.push(Sigil.MARK, "W".repeat(30), null, Theme.INFO, 5_000, 0);
		Toasts.Toast narrow = t.push(Sigil.MARK, "Narrow", null, Theme.INFO, 5_000, 0);
		ToastSpots spots = new ToastSpots().begin(480, 270);
		spots.panel(320, 24, 160, 208);
		t.place(spots, 480, 270, SIX);
		assertEquals(56, t.visible().getFirst().y(), "too wide for the free room");
		assertEquals(236, narrow.y());
		assertEquals(Toasts.cardWidth(36), narrow.width());
	}

	@Test
	void anotherScreenSizeGivesNewSpots() {
		Toasts t = new Toasts(NORMAL);
		Toasts.Toast toast = t.push(Sigil.MARK, "Short", null, Theme.INFO, 5_000, 0);
		place(t, SIX);
		assertTrue(t.needsPlace(480, 270));
		t.place(new ToastSpots().begin(480, 270), 480, 270, SIX);
		assertEquals(480 - 4 - toast.width(), toast.x());
		assertFalse(t.needsPlace(480, 270));
	}

	@Test
	void toastReduceMotionHasNoSlideOrFade() {
		Toasts t = new Toasts(REDUCED);
		Toasts.Toast toast = t.push(Sigil.MARK, "Loot", null, Theme.INFO, 1_000, 0);
		assertEquals(0, t.slide(toast, 0));
		assertEquals(0, t.slide(toast, Theme.MOTION_ENTER_MS));
		assertEquals(1f, t.alpha(toast, 0), EPS, "no fade-in");
		assertEquals(1f, t.alpha(toast, Theme.MOTION_MOVE_MS + 1_000 + 100), EPS);
		t.clear();
		assertTrue(t.visible().isEmpty());
	}

	// Architecture

	@Test
	void componentModelsHaveNoMinecraftImports() throws IOException {
		Path dir = Path.of("src/main/java/dev/dungeonkit/ui");
		Path glue = dir.resolve("draw").resolve("UiDraw.java"); // the one class that calls vanilla
		try (var files = Files.walk(dir)) {
			for (Path f : files.filter(x -> x.toString().endsWith(".java") && !x.equals(glue)).toList()) {
				String src = Files.readString(f);
				assertFalse(src.contains("import net.minecraft") || src.contains("import net.fabricmc"),
						f + " must stay pure Java; vanilla calls go in ui.draw.UiDraw");
			}
		}
	}

	@Test
	void reserveDottedWithANoteIsExactlyAsWideAsTheRowItWaitsFor() {
		Panel p = new Panel(SIX);
		p.reserveDotted("LongPlayerName", "☠ 9", "Mage 42");
		p.row("LongPlayerName", "Mage 42").dot(Theme.CLASS_MAGE);
		int before = p.layout().width();
		p.clearRows();
		p.row("LongPlayerName", "Mage 42").dot(Theme.CLASS_MAGE).note("☠ 9", Theme.DANGER);
		assertEquals(before, p.layout().width(), "no jump when the note comes");
		p.resetWidth();
		assertEquals(before, p.layout().width(), "and no room wasted");
	}

	@Test
	void reserveDottedIsExactlyAsWideAsTheRowItWaitsFor() {
		Panel p = new Panel(t -> t.length() * 6).header("Crystals", "0/2", Theme.TEXT_PRIMARY);
		p.reserveDotted("LongPlayerName", "Carrying");
		int reserved = p.layout().width();
		p.row("LongPlayerName", "Carrying").dot(Theme.CLASS_MAGE);
		assertEquals(reserved, p.layout().width());
		p.resetWidth();
		assertEquals(reserved, p.layout().width(), "no wider than the row itself");
	}
}
