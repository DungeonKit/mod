package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.core.model.DungeonClass;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The themes of docs/DESIGN.md "Themes": what a look is, and a panel as Competitive lays it out. Cryptlight's numbers are in the Panel tests. */
class LookTest {
	private static final int WHITE = Theme.PLAIN_PRIMARY, GREY = Theme.PLAIN_SECONDARY, DIM = Theme.PLAIN_MUTED;
	private static final UiPrefs MOVING = UiPrefs.fixed(false, false);

	/** One text of a panel; the width of a letter is 6. */
	private record Text(String text, int x, int y, int argb) {}

	private final AtomicInteger measured = new AtomicInteger();
	private final Panel panel = new Panel(s -> {
		measured.incrementAndGet();
		return s.length() * 6;
	});

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private static List<Text> texts(Panel p) {
		List<Text> out = new ArrayList<>();
		p.texts((s, x, y, argb) -> out.add(new Text(s, x, y, argb)));
		return out;
	}

	/** docs/DESIGN.md "Themes", Vigil: plain lines on their rectangle whatever "Panel background" says, an edge, no motion yet. */
	@Test
	void vigilIsAFlatSlabWithAnEdgeAndAlwaysItsSurface() {
		Config config = new Config();
		Look.follow(config);
		config.global().set(Config.THEME, HudTheme.VIGIL);
		assertEquals(Look.VIGIL, Look.current());
		config.global().set(Config.PANEL_BACKGROUND, false);
		assertEquals(Look.VIGIL, Look.current(), "the edge needs something to be the edge of");
		assertFalse(Look.VIGIL.plain(), "the slab's header, big number and rows");
		assertTrue(Look.VIGIL.flat());
		assertTrue(Look.VIGIL.background());
		assertFalse(Look.VIGIL.motion());
		assertTrue(Look.VIGIL.edge());
		for (Look other : List.of(Look.CRYPTLIGHT, Look.COMPETITIVE, Look.COMPETITIVE_BARE)) {
			assertFalse(other.edge(), other.name());
			assertFalse(other.flat(), other.name());
		}
		assertEquals(Theme.ACCENT, Look.VIGIL.title(false));
		assertEquals(Theme.GOLD, Look.VIGIL.title(true));
		assertEquals(GREY, Look.COMPETITIVE.title(true), "Competitive's title is a label, gold or not");
		assertEquals(WHITE, Look.VIGIL.text(Theme.ACCENT), "in the content the accent is still no colour of its own");
		assertEquals("The reward is inside", Look.VIGIL.subtitle(Subtitle.explaining("The reward is inside")),
				"the slab's alert has room for a line that explains");
		Look.use(Look.CRYPTLIGHT);
	}

	@Test
	void followsTheSettingsAtOnce() {
		Config config = new Config();
		Look.follow(config);
		assertEquals(Look.CRYPTLIGHT, Look.current(), "the default");
		config.global().set(Config.PANEL_BACKGROUND, false);
		assertEquals(Look.CRYPTLIGHT, Look.current(), "only does something in Competitive");
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		assertEquals(Look.COMPETITIVE_BARE, Look.current());
		config.global().set(Config.PANEL_BACKGROUND, true);
		assertEquals(Look.COMPETITIVE, Look.current());
		assertTrue(Look.COMPETITIVE.background());
		assertFalse(Look.COMPETITIVE_BARE.background());
	}

	@Test
	void everythingOfTheHeaderIsOnTheFirstLine() {
		Look.use(Look.COMPETITIVE);
		panel.header("Run", "F7", Theme.TEXT_SECONDARY).clearRows();
		panel.hero("4:07", "Boss");
		panel.row("Crypts", "5").valueColour(Theme.SUCCESS).note("+1", Theme.WARNING);
		panel.row("Deaths", null);
		panel.layout();
		assertEquals(List.of(new Text("Run:", 3, 2, GREY), new Text("4:07", 31, 2, WHITE), new Text("F7", 59, 2, GREY),
				new Text("Boss", 75, 2, GREY), new Text("Crypts:", 3, 12, GREY), new Text("5", 49, 12, Theme.SUCCESS),
				new Text("+1", 59, 12, Theme.WARNING), new Text("Deaths:", 3, 22, GREY),
				new Text(Theme.UNKNOWN, 49, 22, DIM)), texts(panel));
		assertEquals(75 + 24 + 3, panel.width());
		assertEquals(2 + 29 + 2, panel.height());
	}

	@Test
	void anImpliedTitleAndABarTakeNoLine() {
		Look.use(Look.COMPETITIVE);
		panel.header("Splits", "F7", Theme.TEXT_SECONDARY).titleImplied().clearRows();
		panel.bar(0.5, Theme.ACCENT);
		panel.row("Boss", "3:40");
		panel.layout();
		assertEquals(List.of("Boss:", "3:40"), texts(panel).stream().map(Text::text).toList());
		assertEquals(13, panel.height());
	}

	@Test
	void aTableHasColumnsAndItsTitleLine() {
		Look.use(Look.COMPETITIVE);
		panel.header("Splits", "F7", Theme.TEXT_SECONDARY).titleImplied().columnName("Segment").clearRows();
		panel.row("Boss", "3:40").note("+9", Theme.DANGER).column("1:08", Theme.TEXT_SECONDARY);
		panel.row("End", "10:40").column("7:00", Theme.TEXT_SECONDARY);
		panel.layout();
		// Title 36, gap 8, "Segment" 42, gap 8, note 12 + 4 + time 24.
		int right = 3 + 36 + 8 + 42 + 8 + 40, column = right - 40 - 8;
		assertEquals(right + 3, panel.width());
		assertEquals(List.of(new Text("Splits", 3, 2, GREY), new Text("Segment", column - 42, 2, GREY),
				new Text("Boss", 3, 11, GREY), new Text("3:40", right - 24, 11, WHITE), new Text("+9", right - 40, 11, Theme.DANGER),
				new Text("1:08", column - 24, 11, GREY), new Text("End", 3, 20, GREY), new Text("10:40", right - 30, 20, WHITE),
				new Text("7:00", column - 24, 20, GREY)), texts(panel));
		assertEquals(31, panel.height());
	}

	@Test
	void theNameHasTheColourOfItsDot() {
		Look.use(Look.COMPETITIVE);
		panel.clearRows();
		panel.row("Alive", "Mage").dot(Theme.CLASS_MAGE);
		panel.row("Dead", "Dead").dot(Theme.CLASS_TANK).labelColour(Theme.TEXT_MUTED);
		panel.row("Who", "?").dot(Theme.classColour(null));
		panel.row("Pair", "1").dot(Theme.series(1));
		panel.layout();
		List<Text> names = texts(panel).stream().filter(t -> t.x == 3).toList();
		assertEquals(List.of(Theme.CLASS_MAGE, DIM, GREY, Theme.ACCENT), names.stream().map(Text::argb).toList(),
				"an unknown class doesn't look dead, and a series colour isn't the brand");
	}

	@Test
	void onlyTheWhitesAndTheBrandChange() {
		for (Look look : List.of(Look.COMPETITIVE, Look.COMPETITIVE_BARE)) {
			assertEquals(List.of(WHITE, WHITE, GREY, DIM), List.of(look.text(Theme.ACCENT), look.text(Theme.TEXT_PRIMARY),
					look.text(Theme.TEXT_SECONDARY), look.text(Theme.TEXT_MUTED)));
			for (int c : new int[] {Theme.SUCCESS, Theme.SUCCESS_CB, Theme.WARNING, Theme.DANGER, Theme.DANGER_CB, Theme.INFO,
					Theme.GOLD}) assertEquals(c, look.text(c));
		}
		assertEquals(Theme.ACCENT, Look.CRYPTLIGHT.text(Theme.ACCENT));
	}

	/** In the middle of a run: nothing is filled in again, and neither width nor height is left over from the other theme. */
	@Test
	void switchingKeepsTheContentAndNothingOfTheSize() {
		panel.motion(MOVING).now(1_000).header("Party", "4/5", Theme.TEXT_PRIMARY).reserveDotted("Steve", "Berserk 50");
		panel.clearRows().row("Steve", "Mage 42").dot(Theme.CLASS_MAGE);
		panel.layout();
		int w = panel.width(), h = panel.height();
		Look.use(Look.COMPETITIVE);
		panel.now(1_010).layout();
		assertEquals(Look.COMPETITIVE, panel.look());
		assertEquals(3 + 36 + 4 + 60 + 3, panel.width(), "the reserved row, as a plain line");
		assertEquals(23, panel.height(), "at once");
		assertEquals(List.of("Party:", "4/5", "Steve:", "Mage 42"), texts(panel).stream().map(Text::text).toList());
		Look.use(Look.CRYPTLIGHT);
		panel.now(1_020).layout();
		assertEquals(w, panel.width());
		assertEquals(h, panel.height(), "at once, although Cryptlight eases its height");
	}

	@Test
	void nothingMovesInCompetitive() {
		Look.use(Look.COMPETITIVE);
		panel.motion(MOVING).now(1_000).header("Run", null, 0).clearRows().row("Crypts", null).count(1, "", "");
		panel.layout();
		panel.now(5_000).clearRows().row("Crypts", null).count(9, "", "");
		panel.row("Deaths", "1");
		panel.layout();
		assertEquals("9", panel.rowAt(0).shownValue());
		assertEquals(33, panel.height());
		assertFalse(panel.counting());
		Alerts alerts = new Alerts(UiPrefs.hud(MOVING));
		alerts.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
		assertEquals(0, alerts.drop(1));
		assertEquals(1f, alerts.alpha(1));
		Look.use(Look.CRYPTLIGHT);
		assertTrue(alerts.drop(1) != 0, "live, like every preference");
	}

	@Test
	void theHudPrefsKeepThePlayersOwn() {
		assertTrue(UiPrefs.hud(UiPrefs.fixed(true, false)).reduceMotion());
		assertFalse(UiPrefs.hud(MOVING).reduceMotion());
		assertTrue(UiPrefs.hud(UiPrefs.fixed(false, true)).colourblind());
		assertFalse(UiPrefs.hud(MOVING).colourblind());
		Look.use(Look.COMPETITIVE);
		assertTrue(UiPrefs.hud(MOVING).reduceMotion());
		assertFalse(MOVING.reduceMotion(), "the menus keep theirs");
	}

	@Test
	void anUnchangedFrameMeasuresNothing() {
		Look.use(Look.COMPETITIVE);
		panel.header("Run", "F7", Theme.TEXT_SECONDARY).clearRows();
		panel.hero("4:07", "Boss").reserve("10:00");
		panel.row("Crypts", "5").note("+1", Theme.WARNING);
		panel.layout();
		int before = measured.get();
		for (int i = 0; i < 20; i++) panel.layout();
		assertEquals(before, measured.get());
		FontVersion.changed();
		panel.layout();
		assertTrue(measured.get() > before);
	}

	/** docs/DESIGN.md "Themes", Measured: over snow and in the dark. {@code danger} is the one below 4.5. */
	@Test
	void everyTextColourIsReadableOnThePlainBackground() {
		List<Integer> colours = new ArrayList<>(List.of(WHITE, GREY, DIM, Theme.SUCCESS, Theme.SUCCESS_CB, Theme.WARNING,
				Theme.DANGER_CB, Theme.INFO, Theme.GOLD));
		for (DungeonClass c : DungeonClass.values()) colours.add(Theme.classColour(c));
		for (int n = 1; n <= Theme.seriesSize(); n++) colours.add(Theme.series(n));
		for (int world : new int[] {0xFFFFFF, 0x000000}) {
			int bg = Contrast.over(Theme.PLAIN_BG, world);
			for (int c : colours) assertTrue(Contrast.ratio(c, bg) >= 4.5, Integer.toHexString(c));
			assertTrue(Contrast.ratio(Theme.DANGER, bg) >= 3);
			assertTrue(Contrast.ratio(WHITE, bg) >= 7);
		}
	}

	// Alerts and toasts

	/** Every look draws the title and its subtitle alone: the same place, the same height, no sigil, no line. */
	@Test
	void everyLooksAlertIsItsTitleAndSubtitle() {
		for (Look look : List.of(Look.CRYPTLIGHT, Look.ORBIT, Look.VIGIL, Look.COMPETITIVE, Look.COMPETITIVE_BARE)) {
			Look.use(look);
			Alerts a = new Alerts(MOVING);
			a.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
			Rect bare = a.area(480, 270, s -> s.length() * 6, 0);
			assertEquals(Alerts.top(270), bare.y(), look.name());
			assertEquals(Theme.HERO_HEIGHT, bare.h(), "the title alone, without a subtitle: " + look.name());
			assertEquals(120 + 2, bare.w(), "as wide as the title and its shadow, no sigil to widen it: " + look.name());
		}
	}

	/** Vigil's one motion: the alert comes down 2 px and fades in over 120 ms, never past its place, and goes at once. */
	@Test
	void vigilsAlertComesInShortAndFast() {
		Look.use(Look.VIGIL);
		Alerts a = new Alerts(MOVING);
		a.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
		assertEquals(-Theme.MOTION_SLIDE, a.drop(0));
		assertEquals(0f, a.alpha(0));
		int mid = a.drop(15);
		assertTrue(mid < 0 && mid >= -Theme.MOTION_SLIDE, "on its way: " + mid);
		float half = a.alpha(50);
		assertTrue(half > 0f && half < 1f);
		for (long t = 0; t < a.totalMs(); t += 10) {
			assertTrue(a.drop(t) <= 0, "never below its place at " + t);
		}
		assertEquals(0, a.drop(Theme.MOTION_ENTER_MS));
		assertEquals(1f, a.alpha(Theme.MOTION_ENTER_MS));
		assertEquals(1f, a.alpha(a.totalMs() - 1), "no fade-out");
		assertTrue(UiPrefs.hud(MOVING).reduceMotion(), "its panels don't move");
	}

	@Test
	void reduceMotionStopsVigilsEntryAndCompetitiveHasNone() {
		Look.use(Look.VIGIL);
		Alerts still = new Alerts(UiPrefs.fixed(true, false));
		still.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
		assertEquals(0, still.drop(0));
		assertEquals(1f, still.alpha(0));
		for (Look look : List.of(Look.COMPETITIVE, Look.COMPETITIVE_BARE)) {
			Look.use(look);
			Alerts a = new Alerts(MOVING);
			a.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
			assertEquals(0, a.drop(0), look.name());
			assertEquals(1f, a.alpha(0), look.name());
			assertEquals(1f, a.alpha(a.totalMs() - 1), look.name());
		}
	}

	/** Switched while an alert is up and another waits: both are still there, for as long as before, and the words come back. */
	@Test
	void switchingLosesNoAlert() {
		Alerts a = new Alerts(UiPrefs.hud(MOVING));
		a.show(Sigil.EYE, "Blood cleared", Subtitle.explaining("The way to the boss is open"), Theme.SUCCESS, Severity.WARNING, 0);
		a.show(Sigil.MIMIC, "Mimic dead", Subtitle.detail("Called by Alex"), Theme.SUCCESS, Severity.INFO, 10);
		Look.use(Look.COMPETITIVE);
		assertTrue(a.visible(20));
		assertEquals("Blood cleared", a.title());
		assertNull(a.subtitle());
		Look.use(Look.CRYPTLIGHT);
		assertEquals("The way to the boss is open", a.subtitle());
		Look.use(Look.COMPETITIVE_BARE);
		assertTrue(a.visible(Alerts.MIN_READ_MS));
		assertEquals("Mimic dead", a.title());
		assertEquals("Called by Alex", a.subtitle());
		assertTrue(a.visible(Alerts.MIN_READ_MS + a.totalMs() - 1));
		assertFalse(a.visible(Alerts.MIN_READ_MS + a.totalMs()));
	}

	@Test
	void aPlainToastIsItsTwoLines() {
		List<Text> out = new ArrayList<>();
		PlainLayout.toast("New personal best", "F7 in 5:41", Theme.GOLD, Look.COMPETITIVE, (s, x, y, c) -> out.add(new Text(s, x, y, c)));
		PlainLayout.toast("DungeonKit ready", null, Theme.ACCENT, Look.COMPETITIVE, (s, x, y, c) -> out.add(new Text(s, x, y, c)));
		PlainLayout.toast("Capture not saved", "", Theme.WARNING, Look.COMPETITIVE, (s, x, y, c) -> out.add(new Text(s, x, y, c)));
		assertEquals(List.of(new Text("New personal best", 3, 2, Theme.GOLD), new Text("F7 in 5:41", 3, 12, GREY),
				new Text("DungeonKit ready", 3, 2, WHITE), new Text("Capture not saved", 3, 2, Theme.WARNING)), out);
		Look.use(Look.COMPETITIVE);
		assertEquals(2 + 10 + 9 + 2, Toasts.cardHeight(true));
		assertEquals(2 + 9 + 2, Toasts.cardHeight(false));
		assertEquals(3 + 60 + 3, Toasts.cardWidth(60));
	}

	private static void place(Toasts t, ToastSpots spots) {
		if (t.needsPlace(640, 360)) t.place(spots.begin(640, 360), 640, 360, s -> s.length() * 6);
	}

	/** Two are up and one more is queued behind a third: all get the size and a spot of the new theme at once, and their time runs on. */
	@Test
	void switchingPlacesTheToastsAgain() {
		ToastSpots spots = new ToastSpots();
		Toasts t = new Toasts(UiPrefs.hud(MOVING));
		for (String s : List.of("One", "Two", "Six", "Ten")) t.push(Sigil.MARK, s, "Body", Theme.ACCENT, 1_000, 0);
		place(t, spots);
		List<Integer> ys = t.visible().stream().map(Toasts.Toast::y).toList();
		int w = t.visible().getFirst().width();
		assertEquals(List.of(56, 88, 120), ys);

		Look.use(Look.COMPETITIVE);
		assertTrue(t.needsPlace(640, 360));
		place(t, spots);
		assertEquals(List.of(56, 83, 110), t.visible().stream().map(Toasts.Toast::y).toList(), "23 px high, 4 apart");
		for (Toasts.Toast x : t.visible()) {
			assertEquals(23, x.height());
			assertEquals(640 - 4, x.x() + x.width());
			assertEquals(3 + 24 + 3, x.width());
		}
		assertEquals(1, t.waitingCount());

		Look.use(Look.COMPETITIVE_BARE);
		assertFalse(t.needsPlace(640, 360), "the background alone changes no size, so nothing moves");
		Look.use(Look.CRYPTLIGHT);
		place(t, spots);
		assertEquals(ys, t.visible().stream().map(Toasts.Toast::y).toList());
		assertEquals(w, t.visible().getFirst().width());
		long end = Theme.MOTION_MOVE_MS + 1_000 + Theme.MOTION_EXIT_MS;
		t.update(end - 1);
		assertEquals("One", t.visible().getFirst().title());
		t.update(end);
		assertEquals("Ten", t.visible().getFirst().title());
	}
}
