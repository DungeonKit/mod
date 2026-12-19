package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.feature.puzzles.PuzzleStatusFeature;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.VanillaHud;
import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The scenes of the HUD editor with the mod's own panels: what is in them, where it stands, and how one gets around. */
class HudSceneTest {
	private static final ToIntFunction<String> WIDTH = HudEditorTest::vanillaWidth;
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}};
	private static final List<HudScene> MOMENTS = List.of(HudScene.CLEARING, HudScene.BOSS, HudScene.AFTER_RUN);

	private final List<HudElement> all = StartWithoutFontTest.ELEMENTS.stream().map(make -> make.apply(WIDTH)).toList();
	private final HudPositions positions = new HudPositions(() -> { });

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private HudEditor editor(int w, int h) {
		HudEditor e = new HudEditor(all, positions);
		sync(e, w, h);
		return e;
	}

	/** What the screen does before every frame and every input. */
	private static void sync(HudEditor e, int w, int h) {
		e.frame(w, h, 1f, 4);
		e.measure();
	}

	private static void press(HudEditor e, int w, int h) {
		e.pressButton(HudEditor.BUTTON_SCENE);
		sync(e, w, h);
	}

	private static List<String> ids(HudEditor e) {
		return e.shown().stream().map(HudElement::id).toList();
	}

	private static void tabTo(HudEditor e, String id) {
		for (int i = 0; i < 30 && !id.equals(e.selected()); i++) e.selectNext(1);
		assertEquals(id, e.selected());
		sync(e, 960, 540);
	}

	@Test
	void theButtonGoesThroughTheScenesAndRound() {
		HudEditor e = editor(960, 540);
		assertSame(HudScene.ALL, e.scene());
		assertEquals(all, e.shown());
		press(e, 960, 540);
		assertEquals(List.of("run_overview", "run_splits", "score_estimate", "teammates", "three_weirdos", "starred_mobs",
				"room_secrets", "target_card"), ids(e), "one of the four puzzles; Puzzle status is off");
		press(e, 960, 540);
		assertEquals(List.of("run_overview", "run_splits", "score_estimate", "teammates", "maxor_crystals", "second_life",
				"target_card"), ids(e));
		press(e, 960, 540);
		assertEquals(List.of("run_overview", "run_splits", "score_estimate", "teammates"), ids(e));
		press(e, 960, 540);
		assertSame(HudScene.ALL, e.scene());
		assertEquals(all, e.shown());
	}

	/** A new panel has to be in the layout tests for GUI scale 4, unless it is never up in a run. */
	@Test
	void everyPanelOfARunIsInTheDefaultLayoutTests() {
		Set<String> tested = new HashSet<>();
		for (List<HudElement> l : HudEditorTest.fivePanelLayouts(WIDTH, false)) for (HudElement p : l) tested.add(p.id());
		Set<String> inAScene = new HashSet<>();
		// A floating element (the target card) is not in the column; TargetCardLayoutTest places it.
		for (HudElement p : all) if (!p.scenes().isEmpty() && !p.floats()) inAScene.add(p.id());
		assertEquals(inAScene, tested);
	}

	/** The panels that go by the state alone are up in their scenes and in no other. */
	@Test
	void theScenesAreWhenThePanelsAreUp() {
		AtomicReference<DungeonState> state = new AtomicReference<>();
		UiPrefs prefs = UiPrefs.fixed(false, false);
		Config config = new Config();
		Map<HudScene, RunPhase> phases = Map.of(HudScene.CLEARING, RunPhase.CLEARING, HudScene.BOSS, RunPhase.BOSS,
				HudScene.AFTER_RUN, RunPhase.END);
		for (HudElement p : List.of(new RunOverview(config, state::get, WIDTH, prefs),
				new ScoreHud(config, state::get, null, () -> 0L, WIDTH, prefs),
				new TeammateHud(config, state::get, WIDTH, prefs),
				new PuzzleStatusFeature(config, state::get, WIDTH, prefs, () -> 0L))) {
			for (HudScene scene : MOMENTS) {
				state.set(SplitStates.at(SplitStates.F7, phases.get(scene), 100, true, true));
				assertEquals(p.scenes().contains(scene), p.live() != null, p.id() + " " + scene);
			}
		}
	}

	@Test
	void theSecondLifeTimerFollowsItsOption() {
		Config config = new Config();
		HudElement p = new SecondLifeFeature(config, null, null, null, () -> 0L, WIDTH, UiPrefs.fixed(false, false));
		HudEditor e = new HudEditor(List.of(p), positions);
		e.showScene(HudScene.CLEARING);
		sync(e, 960, 540);
		assertEquals(List.of(), ids(e));
		config.feature(p.id()).orElseThrow().options().set("while_clearing", true);
		assertTrue(p.scenes().contains(HudScene.CLEARING), "the option's key");
		sync(e, 960, 540);
		assertEquals(List.of("second_life"), ids(e), "while the editor is open, too");
		config.feature(p.id()).orElseThrow().setEnabled(false);
		sync(e, 960, 540);
		assertEquals(List.of(), ids(e), "off is never on screen");
		e.showScene(HudScene.ALL);
		assertEquals(List.of("second_life"), ids(e), "but can be placed");
	}

	/** Shows its sample data as if it were live, with the form it has in the scene. */
	record Live(HudElement of, HudScene scene) implements HudElement {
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
			return of.preview(scene);
		}

		private boolean other() {
			return of.altPreview() != null && of.altPreview().scene() == scene;
		}

		@Override
		public Panel live() {
			return other() ? of.altPreview().panel() : of.preview(scene);
		}

		@Override
		public Panel usual() {
			return other() ? of.preview(scene) : null;
		}

		@Override
		public Panel narrow() {
			return other() ? of.altPreview().narrow() : null;
		}
	}

	private static boolean overlap(Rect a, Rect b) {
		return a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom();
	}

	/** Compares the editor with the live layout of the same panels, and returns what lies on the game or on another panel. */
	private Set<String> check(HudEditor e, int w, int h) {
		HudLayout live = new HudLayout();
		live.update(e.shown().stream().<HudElement>map(p -> new Live(p, e.scene())).toList(), positions, 1f, w, h);
		Map<String, Rect> game = VanillaHud.all(w, h);
		Set<String> over = new TreeSet<>();
		assertEquals(e.shown().size(), live.count());
		for (int i = 0; i < live.count(); i++) {
			String id = e.shown().get(i).id();
			Rect r = e.rect(id);
			assertEquals(new Rect(live.x(i), live.y(i), live.panel(i).width(), live.panel(i).height()), r, id + " in " + e.scene());
			assertTrue(r.x() >= 0 && r.y() >= 0 && r.right() <= w && r.bottom() <= h, "on screen: " + id + " " + r);
			boolean floats = e.shown().get(i).floats();
			game.forEach((what, where) -> {
				// TargetCardLayoutTest checks the floating card against the game (it may reach the chat at GUI scale 4).
				if (floats && what.equals("chat")) return;
				if (overlap(r, where)) over.add(id + " on " + what);
			});
			for (int j = 0; j < i; j++) {
				// The target card floats: panels under it step back while it is up (docs/DESIGN.md "Type and spacing").
				if (e.shown().get(i).floats() || e.shown().get(j).floats()) continue;
				if (overlap(r, e.rect(e.shown().get(j).id()))) over.add(id + " on " + e.shown().get(j).id());
			}
		}
		return over;
	}

	/** Every scene, with each panel that takes turns: as the live HUD has it, and clear of everything at GUI scale 2 and 3; at 4 all but the chat is. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void aSceneIsWhatTheGameShows(Look look) {
		Look.use(look);
		Map<String, Set<String>> atScale4 = new TreeMap<>();
		for (int[] s : SCREENS) {
			for (HudScene scene : MOMENTS) {
				HudEditor e = editor(s[0], s[1]);
				e.showScene(scene);
				sync(e, s[0], s[1]);
				Set<String> seen = new HashSet<>();
				for (int i = 0; i < all.size(); i++) {
					e.selectNext(1);
					sync(e, s[0], s[1]);
					seen.addAll(ids(e));
					Set<String> over = check(e, s[0], s[1]);
					if (s[0] > 480) assertEquals(Set.of(), over, scene + " on " + s[0] + ": " + ids(e));
					else if (!over.isEmpty()) atScale4.put(scene + " with " + ids(e).get(Math.min(4, ids(e).size() - 1)), over);
				}
				Set<String> expected = new HashSet<>();
				for (HudElement p : all) if (p.enabled() && p.scenes().contains(scene)) expected.add(p.id());
				assertEquals(expected, seen, "Tab reaches every panel of the scene");
			}
		}
		// Known limits (docs/DESIGN.md "Type and spacing"): a sixth and seventh panel.
		Map<String, Set<String>> known = look.plain() ? Map.of()
				: Map.of("CLEARING with three_weirdos", Set.of("starred_mobs on chat"),
						"CLEARING with tic_tac_toe", Set.of("starred_mobs on chat"),
						"CLEARING with higher_or_lower", Set.of("starred_mobs on chat"),
						"CLEARING with creeper_beams", Set.of("starred_mobs on chat"));
		// With no header sigils (3 px less per panel) the second-life timer beside the terminals is clear of the chat.
		assertEquals(known, atScale4);
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void afterARunSplitsIsTheTable(Look look) {
		Look.use(look);
		HudElement splits = all.get(1);
		for (int[] s : SCREENS) {
			HudEditor e = editor(s[0], s[1]);
			e.showScene(HudScene.BOSS);
			sync(e, s[0], s[1]);
			assertSame(splits.preview(HudScene.BOSS), e.panel(splits));
			List<Rect> before = new ArrayList<>();
			for (HudElement p : all.subList(0, 4)) before.add(e.rect(p.id()));
			e.showScene(HudScene.AFTER_RUN);
			sync(e, s[0], s[1]);
			// Beside Score at GUI scale 4 Competitive has room for the narrow one only.
			HudElement.AltPreview table = splits.altPreview();
			Panel shown = look.plain() && s[0] == 480 ? table.narrow() : table.panel();
			assertSame(shown, e.panel(splits), "on " + s[0]);
			assertEquals(shown.width(), e.rect("run_splits").w());
			for (int i : new int[] {0, 2, 3}) assertEquals(before.get(i), e.rect(all.get(i).id()), "the others stay, on " + s[0]);
			e.showScene(HudScene.ALL);
			sync(e, s[0], s[1]);
			assertEquals(splits.preview().width(), e.rect("run_splits").w(), "and back");
		}
	}

	/** The window gets bigger while the editor is open. */
	@Test
	void theFullTableIsBackWhenThereIsRoomForIt() {
		Look.use(Look.COMPETITIVE);
		HudElement splits = all.get(1);
		HudEditor e = editor(480, 270);
		e.showScene(HudScene.AFTER_RUN);
		for (int[] s : new int[][] {{480, 270}, {960, 540}, {480, 270}}) {
			sync(e, s[0], s[1]);
			Panel shown = s[0] == 480 ? splits.altPreview().narrow() : splits.altPreview().panel();
			assertSame(shown, e.panel(splits), "on " + s[0]);
			assertEquals(shown.width(), e.rect("run_splits").w());
		}
	}

	private Panel in(HudScene scene, String id) {
		HudEditor e = editor(960, 540);
		e.showScene(scene);
		sync(e, 960, 540);
		return e.panel(e.shown().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow());
	}

	/** Every panel of a scene is about the same run at the same moment. */
	@Test
	void aSceneShowsOneRun() {
		List<List<String>> runs = new ArrayList<>();
		for (HudScene scene : MOMENTS) {
			Panel run = in(scene, "run_overview"), score = in(scene, "score_estimate"), party = in(scene, "teammates");
			runs.add(List.of(run.hero().shownValue(), run.hero().label(), run.rowAt(0).shownValue(), score.hero().shownValue(), party.status()));
			assertEquals(run.rowAt(1).shownValue(), score.rowAt(4).shownValue(), "secrets");
			int deaths = 0;
			for (int i = 0; i < party.rowCount(); i++) {
				String note = party.rowAt(i).note();
				if (note != null) deaths += Integer.parseInt(note.substring(2));
			}
			assertEquals("Deaths", run.rowAt(3).label());
			assertEquals(run.rowAt(3).shownValue(), Integer.toString(deaths), scene + ": every death is somebody's");
		}
		assertEquals(List.of(List.of("3:05", "Clear", "82%", "245", "5/5 alive"), List.of("4:07", "Boss", "100%", "289", "4/5 alive"),
				List.of("6:47", "Done", "100%", "289", "5/5 alive")), runs);
	}

	@Test
	void theSplitsOfASceneAreThoseKnownByThen() {
		List<String> clearing = values(in(HudScene.CLEARING, "run_splits")), boss = values(in(HudScene.BOSS, "run_splits"));
		assertEquals(List.of("1:02", "2:31", "—", "≈6:36"), clearing);
		assertEquals(List.of("1:02", "2:31", "3:40", "—", "—", "—", "≈6:45"), boss);
		assertEquals("6:47.2", values(in(HudScene.AFTER_RUN, "run_splits")).getLast(), "the time Run ends at");
	}

	private static List<String> values(Panel p) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < p.rowCount(); i++) out.add(p.rowAt(i).shownValue());
		return out;
	}

	/** Who is dead in the boss carries no crystal, and no failed puzzle stands beside a score that counts none. */
	@Test
	void theSmallerPanelsFitTheRunToo() {
		Panel party = in(HudScene.BOSS, "teammates"), crystals = in(HudScene.BOSS, "maxor_crystals");
		Set<String> dead = new HashSet<>();
		for (int i = 0; i < party.rowCount(); i++) if (party.rowAt(i).shownValue().equals("Dead")) dead.add(party.rowAt(i).label());
		assertEquals(Set.of("jeb_"), dead);
		for (int i = 0; i < crystals.rowCount(); i++) assertFalse(dead.contains(crystals.rowAt(i).label()));
		HudElement puzzles = all.stream().filter(p -> p.id().equals("puzzle_status")).findFirst().orElseThrow();
		assertEquals("2/3", puzzles.preview(HudScene.CLEARING).status());
		assertEquals("-10", puzzles.preview().status(), "the card shows one of each");
	}

	/** A settings card and the editor can ask for different moments in one frame. */
	@Test
	void everyMomentHasItsOwnPanel() {
		HudElement run = all.getFirst();
		Panel boss = run.preview(HudScene.BOSS), clearing = run.preview(HudScene.CLEARING);
		assertSame(boss, run.preview());
		assertSame(boss, run.preview(HudScene.ALL));
		assertEquals("Boss", boss.hero().label());
		assertEquals("Clear", clearing.hero().label());
		assertSame(clearing, run.preview(HudScene.CLEARING));
	}

	/** A moved table keeps the corner its panel was given, as in the game. */
	@Test
	void aPanelMovedInOneSceneIsMovedInAll() {
		HudEditor e = editor(960, 540);
		e.showScene(HudScene.AFTER_RUN);
		sync(e, 960, 540);
		Rect table = e.rect("run_splits");
		e.press(table.x() + 1, table.y() + 1);
		e.drag(960 - table.w() - 10 + 1, 540 - table.h() - 20 + 1, false);
		e.release();
		HudPosition moved = e.position("run_splits");
		assertEquals(HudAnchor.BOTTOM_RIGHT, moved.anchor());
		e.showScene(HudScene.ALL);
		sync(e, 960, 540);
		assertEquals(950, e.rect("run_splits").right());
		assertEquals(520, e.rect("run_splits").bottom());
		assertEquals(moved, e.changes().get("run_splits"));
		positions.apply(e.changes());
		e.showScene(HudScene.AFTER_RUN);
		sync(e, 960, 540);
		assertEquals(Set.of(), check(e, 960, 540));
	}

	@Test
	void onlyWhatIsShownCanBeReached() {
		HudEditor e = editor(960, 540);
		Rect lineup = e.rect("party_lineup");
		assertNotNull(lineup);
		e.showScene(HudScene.AFTER_RUN);
		sync(e, 960, 540);
		assertNull(e.rect("party_lineup"));
		for (int x = 0; x < 960; x += 5) {
			for (int y = 0; y < 540; y += 5) {
				String id = e.elementAt(x, y);
				assertTrue(id == null || ids(e).contains(id), id);
			}
		}
		List<String> stops = new ArrayList<>();
		for (int i = 0; i < 4 + HudEditor.BUTTONS.size(); i++) {
			e.selectNext(1);
			stops.add(e.focusedButton() == HudEditor.NO_BUTTON ? e.selected() : HudEditor.BUTTONS.get(e.focusedButton()));
		}
		assertEquals(List.of("run_overview", "run_splits", "score_estimate", "teammates", "Reset element", "Reset all", "Scene",
				"Grid", "Done"), stops);
	}

	/** The selection goes with its panel, the focus stays on the button, so Enter goes on through the scenes. */
	@Test
	void theSelectionStaysWhileItsPanelDoes() {
		HudEditor e = editor(960, 540);
		tabTo(e, "run_splits");
		e.enter();
		e.arrow(1, 0, false);
		e.arrow(1, 0, false);
		assertEquals(HudEditor.BUTTON_SCENE, e.enter());
		press(e, 960, 540);
		assertEquals("run_splits", e.selected());
		assertEquals(HudEditor.BUTTON_SCENE, e.focusedButton());
		e.arrow(0, -1, false);
		tabTo(e, "room_secrets");
		e.showScene(HudScene.BOSS);
		assertNull(e.selected());
		assertNull(e.tagged());
		assertFalse(e.resetSelected());
		e.showScene(HudScene.ALL);
		assertNull(e.selected(), "it doesn't come back by itself");
	}

	@Test
	void tabBringsTheNextPuzzleIntoThePlaceOfTheOneBefore() {
		HudEditor e = editor(960, 540);
		e.showScene(HudScene.CLEARING);
		sync(e, 960, 540);
		tabTo(e, "three_weirdos");
		Rect first = e.rect("three_weirdos");
		for (String id : List.of("tic_tac_toe", "higher_or_lower", "creeper_beams")) {
			e.selectNext(1);
			sync(e, 960, 540);
			assertEquals(id, e.selected());
			assertEquals(8, e.shown().size(), "the run info panels, Mobs, the target card, the puzzle and the room's secrets");
			assertTrue(ids(e).contains(id) && !ids(e).contains("three_weirdos"));
			assertEquals(first.y(), e.rect(id).y());
		}
		e.selectNext(1);
		assertEquals("starred_mobs", e.selected());
		assertTrue(ids(e).contains("creeper_beams"), "the last one chosen stays");
		e.selectNext(-1);
		assertEquals("creeper_beams", e.selected());
	}

	/** Undo of something that isn't in the scene would look like nothing happened. */
	@Test
	void undoShowsWhatItDid() {
		HudEditor e = editor(960, 540);
		tabTo(e, "room_secrets");
		assertTrue(e.nudge(3, 0));
		tabTo(e, "run_overview");
		assertTrue(e.nudge(3, 0));
		e.showScene(HudScene.BOSS);
		sync(e, 960, 540);
		assertTrue(e.undo());
		assertSame(HudScene.BOSS, e.scene(), "Run is here");
		assertTrue(e.undo());
		assertSame(HudScene.ALL, e.scene(), "Room secrets isn't");
		e.showScene(HudScene.BOSS);
		assertFalse(e.undo());
		assertSame(HudScene.BOSS, e.scene(), "nothing to undo");
	}

	@Test
	void resetAllMeansEveryPanelInAnyScene() {
		HudEditor e = editor(960, 540);
		tabTo(e, "room_secrets");
		e.nudge(3, 0);
		e.showScene(HudScene.BOSS);
		e.resetAll();
		assertNull(e.changes().get("room_secrets"));
		assertEquals(all.size(), e.changes().size(), "saved is always everything");
	}

	@Test
	void theSceneWaitsWhileTheMouseDrags() {
		HudEditor e = editor(960, 540);
		e.press(10, 10);
		e.pressButton(HudEditor.BUTTON_SCENE);
		assertSame(HudScene.ALL, e.scene());
	}

	/** What isn't shown is in nobody's way: not in the button row's, and no guide snaps to it. */
	@Test
	void whatIsNotShownIsNotInTheWay() {
		HudEditor e = editor(960, 540);
		Rect lineup = e.rect("party_lineup");
		assertTrue(e.anyElementIn(lineup.x(), lineup.y(), 1, 1));
		e.showScene(HudScene.AFTER_RUN);
		sync(e, 960, 540);
		assertFalse(e.anyElementIn(lineup.x(), lineup.y(), 1, 1));
		Rect run = e.rect("run_overview");
		e.press(run.x() + 1, run.y() + 1);
		e.drag(lineup.x() + 3, 400, true);
		assertEquals(lineup.x() + 2, e.rect("run_overview").x(), "2 px beside its edge, and free");
		e.release();
	}

	@Test
	void theMouseLetsGoOfWhatGoes() {
		Config config = new Config();
		HudElement p = new RunOverview(config, () -> DungeonState.OUTSIDE, WIDTH, UiPrefs.fixed(false, false));
		HudEditor e = new HudEditor(List.of(p), positions);
		e.showScene(HudScene.BOSS);
		sync(e, 960, 540);
		e.press(10, 10);
		e.drag(300, 300, false);
		assertEquals("run_overview", e.hovered());
		config.feature(p.id()).orElseThrow().setEnabled(false);
		sync(e, 960, 540);
		assertNull(e.dragging());
		assertNull(e.hovered());
		assertNull(e.selected());
		assertTrue(e.canUndo(), "the drag so far is a step");
	}

	/** The screen asks for the rectangle of what is hovered, and one that isn't shown has none. */
	@Test
	void theWheelLetsGoOfWhatGoes() {
		Config config = new Config();
		HudElement p = new RunOverview(config, () -> DungeonState.OUTSIDE, WIDTH, UiPrefs.fixed(false, false));
		HudEditor e = new HudEditor(List.of(p), positions);
		e.showScene(HudScene.BOSS);
		sync(e, 960, 540);
		assertTrue(e.scroll(10, 10, 1));
		config.feature(p.id()).orElseThrow().setEnabled(false);
		sync(e, 960, 540);
		e.hover(10, 10);
		assertNull(e.hovered());
		assertFalse(e.scroll(10, 10, 1));
	}

	@Test
	void anIdleFrameInASceneBuildsNothing() {
		HudEditor e = editor(480, 270);
		e.showScene(HudScene.AFTER_RUN);
		sync(e, 480, 270);
		List<HudElement> shown = e.shown();
		Rect r = e.rect("run_splits");
		sync(e, 480, 270);
		assertSame(shown, e.shown());
		assertSame(r, e.rect("run_splits"));
	}

	/** The button says which scene it is, and is as wide as the longest, so nothing moves under the mouse. */
	@Test
	void theButtonSaysTheSceneAndKeepsItsWidth() {
		for (int w : new int[] {320, 427, 480, 640, 960}) {
			ButtonBar bar = HudEditor.buttonBar();
			bar.room(w - 2 * EditorChrome.MARGIN);
			Rect first = null;
			for (HudScene scene : HudScene.values()) {
				bar.say(HudEditor.BUTTON_SCENE, scene.ordinal());
				bar.layout(s -> s.length() * 6, w / 2, 200);
				Rect done = bar.rect(HudEditor.BUTTON_DONE);
				assertTrue(first == null || first.equals(done), "nothing moves");
				first = done;
				assertTrue(bar.slab().x() >= EditorChrome.MARGIN && bar.slab().right() <= w - EditorChrome.MARGIN, w + " " + bar.slab());
				assertEquals(w == 320 ? scene.label() : "Scene: " + scene.label(), bar.label(HudEditor.BUTTON_SCENE));
				assertEquals(w == 320 ? "Reset" : "Reset element", bar.label(HudEditor.BUTTON_RESET_ELEMENT));
				assertTrue(bar.textX(HudEditor.BUTTON_SCENE) + bar.label(HudEditor.BUTTON_SCENE).length() * 6
						<= bar.rect(HudEditor.BUTTON_SCENE).right());
			}
		}
	}

	@Test
	void aButtonIsAsWideAsTheLongestItCanSay() {
		ButtonBar bar = new ButtonBar(List.of(List.of("Longest", "No")), List.of(List.of("L", "N")));
		bar.say(0, 1);
		bar.layout(s -> s.length() * 6, 100, 100);
		assertEquals("No", bar.label(0));
		assertEquals(7 * 6 + 2 * dev.dungeonkit.ui.Theme.PAD_X, bar.rect(0).w());
	}

	/** A window that gets wider while the editor is open has room for the long names again. */
	@Test
	void theButtonsTakeTheirFormFromTheWindow() {
		ButtonBar bar = HudEditor.buttonBar();
		ToIntFunction<String> w = s -> s.length() * 6;
		for (int width : new int[] {304, 411, 304}) {
			bar.room(width);
			bar.measure(w);
			assertTrue(bar.slabWidth() <= width);
			assertEquals(width == 304 ? "All" : "Scene: All", bar.label(HudEditor.BUTTON_SCENE));
		}
	}
}
