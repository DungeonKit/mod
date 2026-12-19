package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.VanillaHud;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The default layout: a fresh install's panels in every scene of a run, with each panel that takes turns, at GUI scale 2, 3, 4
 * and Auto on 16:9 and 21:9 and in a small window, in both themes and palettes, on F7 and M7. No panel ever lies on another one, on the
 * hotbar, the crosshair or the boss bar, or off screen. The chat is left alone everywhere but where docs/DESIGN.md "Type and spacing" says it can't be.
 */
class DefaultLayoutTest {
	private static final ToIntFunction<String> WIDTH = HudEditorTest::vanillaWidth;
	/** 1920×1080 at GUI scale 2, 3 and 4; 2560×1080 (21:9) at 2, 3 and 4; 854×480 at Auto, which is 2 there. */
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1280, 540}, {853, 360}, {640, 270}, {427, 240}};
	private static final List<HudScene> MOMENTS = List.of(HudScene.CLEARING, HudScene.BOSS, HudScene.AFTER_RUN);
	/** M7 has one split more than F7 (the dragons), in the boss and in the table after it. */
	private static final int SPLIT_ROW = Theme.LINE_HEIGHT + Theme.ROW_GAP;

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	static Stream<Arguments> looks() {
		return Stream.of(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)
				.flatMap(look -> Stream.of(Arguments.of(look, false), Arguments.of(look, true)));
	}

	@ParameterizedTest(name = "{0}, colourblind {1}")
	@MethodSource("looks")
	void theDefaultPanelsCoverNeitherTheGameNorEachOther(Look look, boolean colourblind) {
		Look.use(look);
		List<HudElement> all = StartWithoutFontTest.elements(WIDTH, UiPrefs.fixed(false, colourblind));
		Set<String> onTheChatAtGuiScale4 = new TreeSet<>();
		for (int[] s : SCREENS) {
			int w = s[0], h = s[1];
			for (HudScene scene : MOMENTS) {
				for (boolean m7 : new boolean[] {false, true}) {
					String floor = m7 ? "M7" : "F7";
					HudEditor e = new HudEditor(all, new HudPositions(() -> { }));
					e.showScene(scene);
					for (int i = 0; i < all.size(); i++) {
						e.selectNext(1); // brings each panel that takes turns
						sync(e, w, h, m7 && scene != HudScene.CLEARING);
						String what = w + "x" + h + " " + scene + " " + floor + " " + rects(e);
						if (!m7) sameAsLive(e, w, h, what);
						for (String over : over(e, w, h)) {
							boolean chat = over.endsWith(" on chat");
							assertTrue(chat, over + ": " + what);
							if (w == 480 && h == 270) onTheChatAtGuiScale4.add(scene + " " + floor + ": " + over);
							else assertTrue(w == 427 && !over.startsWith("run_overview"), over + ": " + what);
						}
					}
				}
			}
		}
		assertEquals(knownAtGuiScale4(look, colourblind), onTheChatAtGuiScale4);
	}

	/**
	 * docs/DESIGN.md "Type and spacing": at GUI scale 4 on 16:9 a sixth or seventh panel may lie on the chat (in colourblind mode Terminals rather than the Second-life
	 * timer), and colourblind Splits on M7 (158 px) reaches 10 px past
	 * its right edge in the boss, because it can't go higher than the effect icons. Competitive is small enough for all of it.
	 */
	private static Set<String> knownAtGuiScale4(Look look, boolean colourblind) {
		if (look.plain()) return Set.of();
		Set<String> known = new TreeSet<>(Set.of("CLEARING F7: starred_mobs on chat", "CLEARING M7: starred_mobs on chat"));
		// Colourblind Splits (158 px) leaves the terminals no room beside Score; the timer takes theirs.
		String beside = colourblind ? "terminal_progress" : "second_life";
		// Without header sigils the panels are 3 px lower each: on F7 the timer fits above the chat, unless colourblind.
		if (colourblind) known.add("BOSS F7: " + beside + " on chat");
		known.add("BOSS M7: " + beside + " on chat");
		if (colourblind) known.add("BOSS M7: run_splits on chat");
		// The Dragons panel (six lines) in the boss phase's turn leaves the timer no room above the chat either.
		if (colourblind) known.add("BOSS M7: second_life on chat");
		return known;
	}

	private static void sync(HudEditor e, int w, int h, boolean m7) {
		e.frame(w, h, 1f, 4);
		e.measure();
		if (m7) {
			Rect splits = e.rect("run_splits");
			e.size("run_splits", splits.w(), splits.h() + SPLIT_ROW);
		}
	}

	/** The live HUD puts the same panels in the same places, in the same form. */
	private static void sameAsLive(HudEditor e, int w, int h, String what) {
		HudLayout live = new HudLayout();
		live.update(e.shown().stream().<HudElement>map(p -> new HudSceneTest.Live(p, e.scene())).toList(), new HudPositions(() -> { }), 1f, w, h);
		assertEquals(e.shown().size(), live.count(), what);
		for (int i = 0; i < live.count(); i++) {
			HudElement p = e.shown().get(i);
			assertSame(e.panel(p), live.panel(i), p.id() + ": " + what);
			assertEquals(e.rect(p.id()), new Rect(live.x(i), live.y(i), live.panel(i).width(), live.panel(i).height()), p.id() + ": " + what);
		}
	}

	private static String rects(HudEditor e) {
		StringBuilder b = new StringBuilder();
		for (HudElement p : e.shown()) b.append(' ').append(p.id()).append(e.rect(p.id()));
		return b.toString();
	}

	/** What lies on the game or on another panel; every panel is on screen. */
	private static Set<String> over(HudEditor e, int w, int h) {
		Map<String, Rect> game = VanillaHud.all(w, h);
		Set<String> over = new TreeSet<>();
		List<HudElement> shown = e.shown();
		List<Rect> rects = new ArrayList<>();
		for (HudElement p : shown) {
			Rect r = e.rect(p.id());
			assertTrue(r.x() >= 0 && r.y() >= 0 && r.right() <= w && r.bottom() <= h, "on screen: " + p.id() + " " + r);
			game.forEach((what, where) -> {
				// TargetCardLayoutTest checks the floating card against the game (it may reach the chat at GUI scale 4).
				if (p.floats() && what.equals("chat")) return;
				if (VanillaHud.overlap(r, where)) over.add(p.id() + " on " + what);
			});
			for (int j = 0; j < rects.size(); j++) {
				// The target card floats: panels under it step back while it is up (docs/DESIGN.md "Type and spacing").
				if (p.floats() || shown.get(j).floats()) continue;
				if (VanillaHud.overlap(r, rects.get(j))) over.add(p.id() + " on " + shown.get(j).id());
			}
			rects.add(r);
		}
		return over;
	}
}
