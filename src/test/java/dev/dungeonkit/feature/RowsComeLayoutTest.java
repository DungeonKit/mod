package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Splits and Score get their rows as the run goes on: nothing may jump for it, only what stands below moves down. */
class RowsComeLayoutTest {
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}};
	private static final int RUN = 0, SPLITS = 1, SCORE = 2, PARTY = 3;

	private final AtomicLong clock = new AtomicLong(1_000);
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final HudPositions positions = new HudPositions(() -> { });
	private final HudLayout layout = new HudLayout();
	private RunSplits splits;
	private List<HudElement> panels;

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	/** One that looks the same all through the run. */
	private record Still(HudElement of) implements HudElement {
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
		public boolean enabled() {
			return true;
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

	private void setUp(boolean colourblind, boolean still, HudElement fifth) {
		UiPrefs prefs = UiPrefs.fixed(still, colourblind);
		List<HudElement> all = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind).getFirst();
		splits = new RunSplits(new Config(), new SplitBests(), () -> true, null, clock::get, HudEditorTest::vanillaWidth, prefs);
		panels = new ArrayList<>(List.of(new Still(all.get(RUN)), splits,
				new ScoreHud(new Config(), state::get, null, clock::get, HudEditorTest::vanillaWidth, prefs), new Still(all.get(PARTY))));
		if (fifth != null) panels.add(new Still(fifth));
	}

	private void feed(DungeonState s) {
		state.set(s);
		splits.onState(s);
	}

	private List<Rect> rects(int[] screen) {
		layout.update(panels, positions, 1f, screen[0], screen[1]);
		List<Rect> out = new ArrayList<>();
		for (int i = 0; i < layout.count(); i++) {
			out.add(new Rect(layout.x(i), layout.y(i), layout.panel(i).width(), layout.panel(i).height()));
		}
		return out;
	}

	private static List<DungeonState> run(Floor floor) {
		return floor.master() ? SplitStates.bossRun(floor, 520, 212, 250, 300, 380, 430) : SplitStates.bossRun(floor, 400, 212, 250, 300, 380);
	}

	private static void assertNoOverlap(List<Rect> rects, String what) {
		for (int i = 0; i < rects.size(); i++) {
			for (int j = 0; j < i; j++) assertFalse(rects.get(i).overlaps(rects.get(j)), i + " on " + j + ": " + what);
		}
	}

	/** From the lobby to the boss, beside each panel that can join them, on F7 and M7, in both palettes. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void onlyWhatStandsBelowMovesAndOnlyDown(Look look) {
		Look.use(look);
		boolean partyMoved = false;
		for (boolean cb : new boolean[] {false, true}) {
			for (List<HudElement> five : HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, cb)) {
				for (Floor floor : List.of(SplitStates.F7, SplitStates.M7)) {
					for (int[] screen : SCREENS) {
						setUp(cb, true, five.getLast());
						List<DungeonState> states = run(floor);
						feed(states.getFirst()); // the lobby: Splits and Score aren't up yet, from Mort's line on they are
						states = states.subList(1, states.size() - 1);
						List<List<Rect>> seen = new ArrayList<>();
						for (DungeonState s : states) {
							feed(s);
							seen.add(rects(screen));
						}
						List<Rect> end = seen.getLast();
						String what = five.getLast().id() + " on " + screen[0] + ", " + floor.code() + ": " + seen;
						for (int k = 0; k < seen.size(); k++) {
							List<Rect> now = seen.get(k);
							assertNoOverlap(now, what);
							for (int i = 0; i < now.size(); i++) {
								assertEquals(end.get(i).x(), now.get(i).x(), what);
								if (i != SCORE || k > 0) assertEquals(end.get(i).w(), now.get(i).w(), i + " keeps its width: " + what);
								assertTrue(now.get(i).y() <= end.get(i).y(), what);
								if (k > 0) assertTrue(now.get(i).y() >= seen.get(k - 1).get(i).y(), what);
							}
							assertEquals(end.get(SPLITS).y() - end.get(RUN).y() > 0 && now.get(SPLITS).x() == now.get(RUN).x(),
									now.get(SPLITS).x() == now.get(RUN).x(), what);
							assertEquals(end.get(SPLITS).y(), now.get(SPLITS).y(), "Run is as tall as ever: " + what);
							partyMoved |= now.get(PARTY).y() < end.get(PARTY).y();
						}
					}
				}
			}
		}
		assertTrue(partyMoved, "or this test says nothing");
	}

	/** Every frame on the way, with motion: the one below goes with the edge above it. */
	@Test
	void theOnesBelowGoWithTheEdge() {
		setUp(false, false, null);
		int[] screen = {480, 270};
		List<DungeonState> states = run(SplitStates.F7);
		int boss = 5;
		for (DungeonState s : states.subList(0, boss)) {
			feed(s);
			rects(screen);
		}
		for (int i = 0; i < 40; i++) {
			clock.addAndGet(10);
			rects(screen);
		}
		Rect before = rects(screen).get(PARTY);
		int distance = before.y() - rects(screen).get(SPLITS).bottom();
		assertTrue(distance > 0 && distance <= Theme.SECTION_GAP, "right below: " + distance);
		feed(states.get(boss));
		Rect last = before;
		boolean between = false;
		for (int i = 0; i < 40; i++) {
			clock.addAndGet(10);
			List<Rect> now = rects(screen);
			assertEquals(distance, now.get(PARTY).y() - now.get(SPLITS).bottom());
			assertTrue(now.get(PARTY).y() >= last.y());
			last = now.get(PARTY);
			between |= last.y() > before.y() && last.y() < before.y() + 48;
		}
		assertTrue(between);
		assertEquals(before.y() + 4 * (Theme.LINE_HEIGHT + Theme.ROW_GAP), last.y(), "Storm, Goldor, Necron and End");
	}

	/** "Kit is short" comes at Mort's line, as Splits and Score come up and while the panels still grow. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void aToastStandsWhereNoRowWillCome(Look look) {
		Look.use(look);
		for (int[] screen : SCREENS) {
			setUp(false, true, null);
			List<DungeonState> states = run(SplitStates.F7);
			feed(states.getFirst());
			feed(states.get(1));
			rects(screen);
			ToastSpots spots = new ToastSpots().begin(screen[0], screen[1]);
			layout.occupy(spots);
			int w = 130, h = 28;
			assertTrue(spots.fits(w, h));
			Rect toast = new Rect(spots.left(w), spots.find(w, h), w, h);
			for (DungeonState s : states.subList(0, states.size() - 1)) {
				feed(s);
				rects(screen);
				assertFalse(layout.covers(toast), toast + " on " + screen[0] + " " + s.phase());
			}
		}
	}

	/** The table is there at once, and what stands below it doesn't stay under it. */
	@Test
	void theTableOfARunLostInTheClearCoversNothing() {
		for (int[] screen : SCREENS) {
			setUp(false, false, null);
			for (DungeonState s : run(SplitStates.F7).subList(0, 5)) feed(s);
			List<Rect> before = rects(screen);
			clock.addAndGet(10);
			feed(SplitStates.at(SplitStates.F7, RunPhase.END, 200, true, true));
			List<Rect> table = rects(screen);
			assertNoOverlap(table, "on " + screen[0] + ": " + table);
			for (int i : new int[] {RUN, SCORE, PARTY}) assertEquals(before.get(i).x(), table.get(i).x());
		}
	}

	/** Wherever it is anchored. */
	@Test
	void aMovedPanelKeepsItsTopEdge() {
		for (HudAnchor anchor : HudAnchor.values()) {
			setUp(false, true, null);
			positions.apply(Map.of(RunSplits.SPEC.id(), HudPosition.of(anchor, 10, 20)));
			List<DungeonState> states = run(SplitStates.F7);
			List<Integer> tops = new ArrayList<>();
			feed(states.getFirst()); // the lobby, where Splits isn't up
			for (DungeonState s : states.subList(1, states.size() - 1)) {
				feed(s);
				tops.add(rects(SCREENS[0]).get(SPLITS).y());
			}
			assertEquals(1, tops.stream().distinct().count(), anchor + " " + tops);
		}
	}

	/** Moved while the editor shows the clear, it stands there in the boss, too. */
	@Test
	void theEditorPlacesByTheRoomInEveryScene() {
		List<HudElement> all = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
		for (int y : new int[] {40, 220, 500}) {
			HudEditor e = new HudEditor(all, new HudPositions(() -> { }));
			e.showScene(HudScene.CLEARING);
			e.frame(960, 540, 1f, 4);
			e.measure();
			Rect r = e.rect("run_splits");
			e.press(r.x() + 2, r.y() + 2);
			e.drag(402, y + 2, false);
			e.release();
			Rect clearing = e.rect("run_splits");
			assertTrue(y == 500 || clearing.y() == y, "where it was dropped: " + clearing);
			if (y != 500) {
				assertTrue(e.nudge(0, 1));
				assertEquals(y + 1, e.rect("run_splits").y());
				clearing = e.rect("run_splits");
			}
			e.showScene(HudScene.BOSS);
			e.frame(960, 540, 1f, 4);
			e.measure();
			Rect boss = e.rect("run_splits");
			assertEquals(clearing.x(), boss.x());
			assertEquals(clearing.y(), boss.y());
			assertTrue(boss.h() > clearing.h());
			assertTrue(boss.bottom() <= 540);
		}
	}

	/** Compared with the chat as before: what keeps off it in the boss does so from the lobby on. */
	@Test
	void nothingLiesOnTheChatThatDoesNotInTheBoss() {
		Rect chat = new Rect(0, 270 - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
		for (boolean cb : new boolean[] {false, true}) {
			setUp(cb, true, null);
			for (DungeonState s : run(SplitStates.F7).subList(0, 8)) {
				feed(s);
				for (Rect r : rects(new int[] {480, 270})) assertFalse(r.overlaps(chat), s.phase() + " " + r);
			}
		}
	}
}
