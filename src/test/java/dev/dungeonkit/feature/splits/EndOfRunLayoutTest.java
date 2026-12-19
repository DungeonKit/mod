package dev.dungeonkit.feature.splits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.SidebarRule;
import dev.dungeonkit.core.hud.SidebarSize;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The live layout of the run info panels with real splits: when the split table comes in after a run and goes again, and
 * against the game's own sidebar.
 */
class EndOfRunLayoutTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;
	/** GUI scale 2, 3 and 4 on a 1080p window. */
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}};
	private static final int SPLITS = 1;

	/** Shows its sample data as if it were live. */
	private record Shown(HudElement of, boolean enabled) implements HudElement {
		Shown(HudElement of) {
			this(of, true);
		}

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
		public Panel preview() {
			return of.preview();
		}

		@Override
		public Panel live() {
			return of.preview();
		}
	}

	private final AtomicLong clock = new AtomicLong(1_000);
	private final HudPositions positions = new HudPositions(() -> { });
	private final HudLayout layout = new HudLayout();
	private final Toasts toasts = new Toasts(UiPrefs.fixed(false, false));
	private RunSplits splits;
	private boolean possible;
	private boolean sPlus;
	private List<HudElement> panels;

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	/** Colourblind, the widest form: every delta has a glyph. */
	private void setUp(Floor floor) {
		setUp(floor, WIDTH, true);
	}

	private void setUp(Floor floor, ToIntFunction<String> width, boolean colourblind) {
		Config config = new Config();
		UiPrefs prefs = UiPrefs.fixed(false, colourblind);
		splits = new RunSplits(config, new SplitBests(), () -> true, toasts, clock::get, width, prefs);
		panels = List.of(
				new Shown(new RunOverview(config, () -> DungeonState.OUTSIDE, width, prefs)),
				splits,
				new Shown(new ScoreHud(config, () -> DungeonState.OUTSIDE, null, () -> 0L, width, prefs)),
				new Shown(new TeammateHud(config, () -> DungeonState.OUTSIDE, width, prefs)));
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.POSSIBLE_KEY, possible);
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.S_PLUS_KEY, sPlus);
		feed(run(floor, 0));
		clock.addAndGet(RunSplits.TABLE_MS);
		toasts.clear();
	}

	/** A run whose boss phases come {@code later} seconds later than in the first one. */
	private static List<DungeonState> run(Floor floor, int later) {
		int b = 220 + later;
		return floor.master() ? SplitStates.bossRun(floor, b + 260, b, b + 40, b + 80, b + 140, b + 190)
				: SplitStates.bossRun(floor, b + 190, b, b + 40, b + 80, b + 140);
	}

	private void feed(List<DungeonState> states) {
		for (DungeonState s : states) splits.onState(s);
	}

	private List<Rect> rects(int[] screen) {
		layout.update(panels, positions, 1f, screen[0], screen[1]);
		List<Rect> out = new ArrayList<>();
		for (int i = 0; i < layout.count(); i++) {
			out.add(new Rect(layout.x(i), layout.y(i), layout.panel(i).width(), layout.panel(i).height()));
		}
		return out;
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theOtherPanelsStayWhereTheyAreWithThePossibleTimeToo(Look look) {
		Look.use(look);
		possible = true;
		theOtherPanelsStayWhereTheyAreWhileTheTableIsUp(look);
	}

	/** "When S+ came" is a row in the usual panel as well, so the table is no taller than it. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theOtherPanelsStayWhereTheyAreWithTheSPlusRowToo(Look look) {
		Look.use(look);
		sPlus = true;
		theOtherPanelsStayWhereTheyAreWhileTheTableIsUp(look);
	}

	/** Except on M7 at GUI scale 4: nine rows leave 24 px below Party, and the toast needs 28. Another reason for "off". */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void thePersonalBestToastCoversNothingWithThePossibleTimeEither(Look look) {
		Look.use(look);
		possible = true;
		thePersonalBestToastCoversNothing(look);
	}

	/**
	 * Why the possible time is off by default: at GUI scale 4 its row pushes Splits onto the chat's corner on F7 in colourblind
	 * mode (on M7 it is there already). In the normal palette it covers nothing.
	 */
	@Test
	void thePossibleTimeReachesTheChatOnlyInColourblindModeAtGuiScale4() {
		Rect chat = new Rect(0, 270 - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
		for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
			for (boolean colourblind : new boolean[] {false, true}) {
				for (boolean on : new boolean[] {false, true}) {
					possible = on;
					setUp(floor, HudEditorTest::vanillaWidth, colourblind);
					List<DungeonState> states = run(floor, 5);
					feed(states.subList(0, states.size() - 1));
					boolean covers = overlap(rects(new int[] {480, 270}).get(SPLITS), chat);
					assertEquals(colourblind && (on || floor.master()), covers,
							floor.code() + (colourblind ? ", colourblind" : "") + (on ? ", possible" : ""));
				}
			}
		}
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theOtherPanelsStayWhereTheyAreWhileTheTableIsUp(Look look) {
		Look.use(look);
		for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
			for (int[] screen : SCREENS) {
				setUp(floor);
				List<DungeonState> slower = run(floor, 70);
				feed(slower.subList(0, slower.size() - 1));
				List<Rect> before = rects(screen);
				splits.onState(slower.getLast());
				List<Rect> table = rects(screen);
				String what = floor.code() + " on " + screen[0] + ": " + before + " then " + table;

				assertNotEquals(before.get(SPLITS).w(), table.get(SPLITS).w(), "the table is up: " + what);
				int taller = table.get(SPLITS).h() - before.get(SPLITS).h();
				// Competitive's table has a line more than its panel; it may only reach into the gap below.
				assertTrue(look.plain() ? taller > 0 && taller < Theme.SECTION_GAP : taller == 0, taller + " px, " + what);
				for (int i = 0; i < panels.size(); i++) {
					if (i != SPLITS) assertEquals(before.get(i), table.get(i), what);
				}
				Rect usual = before.get(SPLITS), bigger = table.get(SPLITS);
				// At GUI scale 3 Score and Party are right beside it; at 4 it stands at the screen's right edge and grows
				// to the left.
				if (screen[0] == 960) assertEquals(usual.x(), bigger.x(), what);
				// Competitive has Score right beside it at 4, like Cryptlight at 3: a free spot, or the narrow table.
				if (screen[0] == 480 && !look.plain()) assertEquals(480 - HudStack.EDGE, bigger.right(), what);
				if (screen[0] == 960 || screen[0] == 480 && !look.plain()) assertEquals(usual.y(), bigger.y(), what);
				assertClear(table, screen, what);

				clock.addAndGet(RunSplits.TABLE_MS);
				assertEquals(before, rects(screen), "back as it was");
			}
		}
	}

	private static void assertClear(List<Rect> rects, int[] screen, String what) {
		int w = screen[0], h = screen[1];
		List<Rect> game = List.of(new Rect(w / 2 - 91, h - 49, 182, 49), new Rect((w - 15) / 2, (h - 15) / 2, 15, 15),
				new Rect(w / 2 - 91, 0, 182, 17));
		for (int i = 0; i < rects.size(); i++) {
			Rect a = rects.get(i);
			assertTrue(a.x() >= 0 && a.y() >= 0 && a.right() <= w && a.bottom() <= h, "on screen: " + what);
			for (Rect g : game) assertFalse(overlap(a, g), i + " covers the game: " + what);
			for (int j = 0; j < i; j++) assertFalse(overlap(a, rects.get(j)), i + " covers " + j + ": " + what);
		}
		// At GUI scale 4 the M7 panel itself already reaches 2 px into the chat's area.
		Rect chat = new Rect(0, h - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
		if (w > 480) assertFalse(overlap(rects.get(SPLITS), chat), "table clear of the chat: " + what);
	}

	private static boolean overlap(Rect a, Rect b) {
		return a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom();
	}

	/** The toast of a personal best comes with the table, and stays off it at GUI scale 4. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void thePersonalBestToastCoversNothing(Look look) {
		Look.use(look);
		for (boolean colourblind : new boolean[] {false, true}) {
			for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
				for (int[] screen : SCREENS) {
					setUp(floor, HudEditorTest::vanillaWidth, colourblind);
					feed(run(floor, -10));
					List<Rect> table = rects(screen);
					ToastSpots spots = new ToastSpots().begin(screen[0], screen[1]);
					layout.occupy(spots);
					toasts.place(spots, screen[0], screen[1], HudEditorTest::vanillaWidth);
					assertEquals(1, toasts.visible().size());
					Toasts.Toast t = toasts.visible().getFirst();
					assertEquals(RunSplits.PB_TOAST, t.title());
					Rect toast = new Rect(t.x(), t.y(), t.width(), t.height());
					if (possible && floor.master() && screen[0] == 480 && !look.plain()) {
						assertTrue(overlap(toast, table.get(SPLITS)), "known limit");
						continue;
					}
					List<Rect> all = new ArrayList<>(table);
					all.add(toast);
					assertClear(all, screen, floor.code() + (colourblind ? " colourblind " : " ") + all);
				}
			}
		}
	}

	/** Title and body of every toast that can come up in a run, with the longest names and lines there are. */
	private static final String[][] RUN_TOASTS = {{RunSplits.NOT_SAVED, RunSplits.NOT_SAVED_BODY},
			{RunSplits.UNREADABLE, RunSplits.UNREADABLE_BODY}, {"Still open for S+", "3 puzzles, 12 secrets, 5 crypts"},
			{"Still open for S+", "Higher Or Lower, 12 secrets, 5 crypts"}, {"Bonzo's Mask ready", null}, {"Spirit Mask ready", null},
			{"Phoenix Pet ready", null}, {"WWWWWWWWWWWWWWWW is back", null}, {"Capture not saved", "See the game log"},
			{"Capture saved", "2026-12-17_11-38-20"}};

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void howLongALineMayBeRightOfTheHotbar(Look look) {
		Look.use(look);
		ToastSpots spots = new ToastSpots().begin(480, 270);
		int line = look.plain() ? 134 : 128;
		assertTrue(spots.left(Toasts.cardWidth(line)) >= 240 + HudStack.HOTBAR_HALF_WIDTH, "clear of the hotbar");
		assertFalse(spots.left(Toasts.cardWidth(line + 8)) >= 240 + HudStack.HOTBAR_HALF_WIDTH);
	}

	/** During the run, beside the four panels that are always up. At GUI scale 2 and 3 every toast has room. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void everyToastOfARunHasItsSpotBesideThePanels(Look look) {
		Look.use(look);
		Set<String> without = new HashSet<>();
		for (boolean colourblind : new boolean[] {false, true}) {
			for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
				setUp(floor, HudEditorTest::vanillaWidth, colourblind);
				List<DungeonState> states = run(floor, 5);
				feed(states.subList(0, states.size() - 1));
				for (int[] screen : SCREENS) {
					List<Rect> panels = rects(screen);
					for (String[] text : RUN_TOASTS) {
						toasts.clear();
						toasts.push(Sigil.SEAL, text[0], text[1], Theme.WARNING, clock.get());
						ToastSpots spots = new ToastSpots().begin(screen[0], screen[1]);
						layout.occupy(spots);
						toasts.place(spots, screen[0], screen[1], HudEditorTest::vanillaWidth);
						Toasts.Toast t = toasts.visible().getFirst();
						Rect toast = new Rect(t.x(), t.y(), t.width(), t.height());
						assertTrue(toast.x() >= 0 && toast.right() <= screen[0] && toast.bottom() <= screen[1], toast + "");
						if (panels.stream().anyMatch(toast::overlaps)) without.add(screen[0] + " " + (text[1] == null ? text[0] : text[1]));
					}
				}
			}
		}
		// The known limit at GUI scale 4 (docs/DESIGN.md "Toast"): lines up to 128 px find room in Cryptlight (107 while toasts had a sigil), up to 134 in Competitive.
		Set<String> known = new HashSet<>(Set.of("480 3 puzzles, 12 secrets, 5 crypts", "480 Higher Or Lower, 12 secrets, 5 crypts"));
		if (!look.plain()) known.add("480 WWWWWWWWWWWWWWWW is back");
		assertEquals(known, without);
	}

	/** The toasts about the bests file can come up in a run, beside Splits and Party. */
	@Test
	void theWarningsAboutBestTimesFitRightOfTheHotbar() {
		ToastSpots spots = new ToastSpots().begin(480, 270);
		for (String line : List.of(RunSplits.NOT_SAVED, RunSplits.NOT_SAVED_BODY, RunSplits.UNREADABLE,
				RunSplits.UNREADABLE_BODY)) {
			int w = Toasts.cardWidth(HudEditorTest.vanillaWidth(line));
			assertTrue(spots.left(w) >= 240 + HudStack.HOTBAR_HALF_WIDTH, line);
		}
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void duringARunTheEditorAgreesWithTheLiveLayout(Look look) {
		Look.use(look);
		for (int[] screen : SCREENS) {
			setUp(SplitStates.F7);
			List<DungeonState> states = run(SplitStates.F7, 5);
			feed(states.subList(0, states.size() - 1));
			List<Rect> live = rects(screen);
			HudEditor editor = new HudEditor(panels, positions);
			editor.frame(screen[0], screen[1], 1f, 4);
			for (int i = 0; i < panels.size(); i++) editor.size(panels.get(i).id(), live.get(i).w(), live.get(i).h());
			for (int i = 0; i < panels.size(); i++) assertEquals(live.get(i), editor.rect(panels.get(i).id()));
		}
	}

	@Test
	void theTableGrowsFromItsOwnSpotWhenAPanelBeforeItWasMoved() {
		setUp(SplitStates.F7);
		positions.apply(Map.of(RunOverview.SPEC.id(), HudPosition.of(HudAnchor.BOTTOM_RIGHT, 10, 60)));
		feed(run(SplitStates.F7, 5));
		List<Rect> r = rects(SCREENS[0]);
		assertEquals(4, r.get(SPLITS).x());
		assertEquals(4, r.get(SPLITS).y(), "first in the column now");
		assertClear(r, SCREENS[0], r.toString());
	}

	@Test
	void aPanelTurnedOffIsNotDrawnAndLeavesNoHole() {
		setUp(SplitStates.F7);
		panels = List.of(new Shown(((Shown) panels.getFirst()).of(), false), splits, panels.get(2));
		feed(run(SplitStates.F7, 5));
		List<Rect> r = rects(SCREENS[0]);
		assertEquals(2, r.size());
		assertEquals(4, r.getFirst().y());
	}

	@Test
	void aMovedPanelKeepsItsCornerAndLeavesNoHole() {
		setUp(SplitStates.F7);
		positions.apply(Map.of(RunSplits.SPEC.id(), HudPosition.of(HudAnchor.BOTTOM_RIGHT, 10, 60)));
		feed(run(SplitStates.F7, 5));
		List<Rect> r = rects(SCREENS[0]);
		assertEquals(960 - 10, r.get(SPLITS).right());
		assertEquals(540 - 60, r.get(SPLITS).bottom());
		assertEquals(101, r.get(2).y(), "Score is right below Run overview");
	}

	/** In the boss fight and while the table is up: the times stay, and every panel gets the size and spot it had. */
	@Test
	void switchingTheThemeKeepsTheRun() {
		setUp(SplitStates.F7);
		List<DungeonState> states = run(SplitStates.F7, 5);
		feed(states.subList(0, states.size() - 1));
		for (int step = 0; step < 2; step++) {
			for (int[] screen : SCREENS) {
				List<Rect> before = rects(screen);
				List<String> rows = rowsOfSplits();
				Look.use(Look.COMPETITIVE);
				List<Rect> plain = rects(screen);
				assertEquals(rows, rowsOfSplits());
				for (int i = 0; i < before.size(); i++) assertTrue(plain.get(i).h() < before.get(i).h(), plain + "");
				Look.use(Look.CRYPTLIGHT);
				assertEquals(before, rects(screen));
				assertEquals(rows, rowsOfSplits());
			}
			splits.onState(states.getLast());
		}
	}

	private List<String> rowsOfSplits() {
		Panel p = splits.live();
		List<String> out = new ArrayList<>();
		for (int i = 0; i < p.rowCount(); i++) {
			Panel.Row r = p.rowAt(i);
			out.add(r.label() + " " + r.shownValue() + " " + r.note() + " " + r.column());
		}
		return out;
	}

	// The game's own sidebar

	/** Of the F7 sample (partly synthetic), in vanilla widths; its title is bold, one px more per letter. */
	private static SidebarSize sidebar() {
		List<String> lines = Samples.lines("scoreboard_f7_clearing.txt");
		int widest = 0;
		for (int i = 0; i < lines.size(); i++) {
			String plain = lines.get(i).replaceAll("§.", "");
			widest = Math.max(widest, HudEditorTest.vanillaWidth(plain) + (i == 0 ? plain.length() : 0));
		}
		return new SidebarSize(widest, lines.size() - 1);
	}

	/** What is drawn this frame, as {@code HudRenderer} and {@code GameSidebar} decide it: no text over another. */
	private Set<String> steppedAside(int[] screen, boolean dragons, String what) {
		List<Rect> all = rects(screen);
		Rect game = sidebar().on(screen[0], screen[1]);
		SidebarRule rule = new SidebarRule();
		rule.update(SidebarRule.Hide.IF_COVERED, sidebar(), true, dragons, layout.covers(game), clock.get());
		boolean covered = all.stream().anyMatch(game::overlaps);
		assertEquals(screen[0] == 480, covered, "only GUI scale 4 has no room beside it: " + what);
		assertEquals(covered && !dragons, rule.hidden(), what);
		Set<String> aside = new HashSet<>();
		for (int i = 0; i < all.size(); i++) {
			if (rule.room() != null && layout.covers(i, rule.room().on(screen[0], screen[1]))) {
				aside.add(panels.get(i).id());
			} else {
				assertTrue(rule.hidden() || !all.get(i).overlaps(game), panels.get(i).id() + " on the sidebar: " + what);
			}
		}
		return aside;
	}

	/** GUI scale 2 to 4, both palettes, F7 and M7, four and five panels, in the run and with the table after it. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void noDefaultPanelIsDrawnOverTheGamesSidebar(Look look) {
		Look.use(look);
		for (boolean colourblind : new boolean[] {false, true}) {
			List<HudElement> fifths = new ArrayList<>();
			fifths.add(null);
			for (List<HudElement> l : HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind)) fifths.add(l.getLast());
			for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
				for (HudElement fifth : fifths) {
					setUp(floor, HudEditorTest::vanillaWidth, colourblind);
					if (fifth != null) {
						panels = new ArrayList<>(panels);
						panels.add(new Shown(fifth));
					}
					List<DungeonState> states = run(floor, 5);
					feed(states.subList(0, states.size() - 1));
					for (int[] screen : SCREENS) {
						String what = floor.code() + (colourblind ? " colourblind" : "") + " on " + screen[0] + " with "
								+ (fifth == null ? "four" : fifth.id());
						assertEquals(Set.of(), steppedAside(screen, false, what), what);
						if (floor.master()) {
							// Competitive has Splits below Run, and Score where Splits stands in Cryptlight.
							String besideParty = look.plain() ? ScoreHud.SPEC.id() : RunSplits.SPEC.id();
							Set<String> aside = steppedAside(screen, true, what);
							// The two wide ones about puzzles stand there as well in Competitive, but are never up in that fight.
							if (look.plain()) aside.removeAll(Set.of("higher_or_lower", "puzzle_status"));
							assertEquals(screen[0] == 480 ? Set.of(besideParty, TeammateHud.SPEC.id()) : Set.of(), aside, what);
						}
					}
					splits.onState(states.getLast());
					for (int[] screen : SCREENS) steppedAside(screen, false, floor.code() + ", table, on " + screen[0]);
				}
			}
		}
	}

	/** To the pixel on every side, and by the size a scaled panel has on screen. */
	@Test
	void aPanelCoversWhatItsPixelsTouch() {
		setUp(SplitStates.F7);
		panels = List.of(panels.getFirst());
		for (float scale : new float[] {1f, 1.5f}) {
			layout.update(panels, positions, scale, 960, 540);
			int x = layout.x(0), y = layout.y(0);
			int right = x + HudScale.size(layout.panel(0).width(), scale), bottom = y + HudScale.size(layout.panel(0).height(), scale);
			for (Rect in : List.of(new Rect(x - 1, y, 2, 1), new Rect(right - 1, y, 1, 1), new Rect(x, y - 1, 1, 2),
					new Rect(x, bottom - 1, 1, 1))) assertTrue(layout.covers(in) && layout.covers(0, in), scale + " " + in);
			for (Rect out : List.of(new Rect(x - 1, y, 1, 1), new Rect(right, y, 1, 1), new Rect(x, y - 1, 1, 1),
					new Rect(x, bottom, 1, 1))) assertFalse(layout.covers(out) || layout.covers(0, out), scale + " " + out);
		}
	}

	/** Outside a dungeon it is always drawn, and at GUI scale 4 it reaches up to where the first toast stood. */
	@Test
	void aToastLeavesTheSidebarFree() {
		for (int[] s : SCREENS) {
			Rect game = sidebar().on(s[0], s[1]);
			ToastSpots spots = new ToastSpots().begin(s[0], s[1]);
			spots.panel(game.x(), game.y(), game.w(), game.h());
			int w = Toasts.cardWidth(HudEditorTest.vanillaWidth("DungeonKit ready")), h = 28;
			for (int i = 0; i < 2; i++) {
				Rect toast = new Rect(spots.left(w), spots.find(w, h), w, h);
				assertFalse(toast.overlaps(game), i + " " + toast + " on " + s[0]);
				assertTrue(toast.bottom() <= s[1], i + " " + toast + " on " + s[0]);
				spots.toast(toast.x(), toast.y(), toast.w(), toast.h());
			}
		}
	}

	/** The run info panels with no best time on any floor yet, or with those of {@link #setUp}. */
	private void setUp(Floor floor, boolean colourblind, boolean withBests) {
		setUp(floor, HudEditorTest::vanillaWidth, colourblind);
		if (withBests) return;
		splits = new RunSplits(new Config(), new SplitBests(), () -> true, toasts, clock::get, HudEditorTest::vanillaWidth,
				UiPrefs.fixed(false, colourblind));
		panels = List.of(panels.get(0), splits, panels.get(2), panels.get(3));
	}

	/** The score screen is printed there at the same moment. Seen in the staged run at GUI scale 4. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void theTableKeepsOffTheChat(Look look) {
		Look.use(look);
		Set<String> onChat = new TreeSet<>();
		for (boolean colourblind : new boolean[] {false, true}) {
			for (Floor floor : List.of(new Floor(false, 1), SplitStates.F7, SplitStates.M7)) {
				for (boolean withBests : new boolean[] {false, true}) {
					for (int[] screen : SCREENS) {
						setUp(floor, colourblind, withBests);
						List<DungeonState> states = floor.number() == 7 ? run(floor, 5) : SplitStates.run(floor, 61, 150, 225, 420);
						feed(states.subList(0, states.size() - 1));
						List<Rect> before = rects(screen);
						splits.onState(states.getLast());
						List<Rect> after = rects(screen);
						String what = screen[0] + " " + floor.code() + (withBests ? " with bests" : " first run") + (colourblind ? " colourblind" : "");
						for (int i = 0; i < panels.size(); i++) if (i != SPLITS) assertEquals(before.get(i), after.get(i), what);
						assertTrue(splits.live().columnName() != null, "the table is up: " + what);
						Rect chat = new Rect(0, screen[1] - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
						if (overlap(after.get(SPLITS), chat)) onChat.add(what + " " + after.get(SPLITS));
						for (int i = 0; i < panels.size(); i++) {
							if (i != SPLITS) assertFalse(overlap(after.get(i), after.get(SPLITS)), what);
						}
					}
				}
			}
		}
		assertEquals(Set.of(), onChat);
	}
}
