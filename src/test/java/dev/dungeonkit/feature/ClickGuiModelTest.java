package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.clickgui.ClickGuiLayout;
import dev.dungeonkit.ui.clickgui.ClickGuiModel;
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Hit;
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Kind;
import dev.dungeonkit.ui.clickgui.ClickModule;
import dev.dungeonkit.ui.clickgui.ClickPanel;
import dev.dungeonkit.ui.clickgui.PanelPlace;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.OptionEdits;
import dev.dungeonkit.ui.config.OptionRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The ClickGUI model over every real feature (docs/DESIGN.md "ClickGUI"). */
class ClickGuiModelTest {
	private static final UiPrefs PREFS = UiPrefs.fixed(true, false);

	private Config config;
	private ClickGuiModel gui;

	@BeforeEach
	void setUp() {
		config = new Config();
		for (FeatureSpec f : SettingsWordingTest.SPECS) config.register(f);
		gui = new ClickGuiModel(config, PREFS);
	}

	/** GUI-pixel screens: 16:9 at GUI scales 2, 3, 4 (1920x1080), 854x480 at 2, 1280x720 at 2 and 3, 21:9 (2560x1080) at 2, 3, 4. */
	@ParameterizedTest
	@CsvSource({"960,540", "640,360", "480,270", "427,240", "640,360", "427,240", "1280,540", "853,360", "640,270",
			"320,240"})
	void panelsNeverOverlapAtTheStartAndStayOnTheScreen(int w, int h) {
		gui.layout(w, h);
		Rect search = gui.search();
		List<Rect> cells = new ArrayList<>();
		for (ClickPanel p : gui.panels()) {
			// The most a panel can take: its whole cell, as if every module were open.
			for (ClickModule m : p.modules()) gui.toggleExpanded(p, m);
			Rect box = p.box();
			assertTrue(box.x() >= 0 && box.right() <= w && box.y() >= 0, p.title() + " off the screen at " + w + "x" + h);
			assertTrue(box.bottom() <= ClickGuiLayout.roomBottom(h), p.title() + " runs into the search");
			assertFalse(box.overlaps(search), p.title() + " on the search box");
			assertTrue(box.w() >= Math.min(ClickGuiLayout.MIN_W, w - 2 * ClickGuiLayout.MARGIN), p.title() + " too narrow");
			cells.add(box);
		}
		for (int i = 0; i < cells.size(); i++) {
			for (int j = i + 1; j < cells.size(); j++) {
				assertFalse(cells.get(i).overlaps(cells.get(j)),
						gui.panels().get(i).title() + " overlaps " + gui.panels().get(j).title() + " at " + w + "x" + h);
			}
		}
	}

	@Test
	void panelsAreOneRowOfColumnsWhenTheyFit() {
		gui.layout(960, 540);
		int y = gui.panels().getFirst().box().y();
		int x = -1;
		for (ClickPanel p : gui.panels()) {
			assertEquals(y, p.box().y());
			assertTrue(p.box().x() > x);
			assertEquals(ClickGuiLayout.PREF_W, p.box().w());
			x = p.box().x();
		}
	}

	@Test
	void everyOptionOfEveryFeatureIsReachableAsInTheClassicScreen() {
		ConfigScreenModel classic = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, PREFS);
		classic.layout(960, 540);
		List<String> classicCards = new ArrayList<>();
		List<String> classicRows = new ArrayList<>();
		for (Card c : classic.cards()) {
			classicCards.add(c.id());
			for (OptionRow r : c.rows()) classicRows.add(c.id() + "/" + r.spec().key());
		}
		gui.layout(960, 540);
		List<String> modules = new ArrayList<>();
		List<String> rows = new ArrayList<>();
		for (ClickPanel p : gui.panels()) {
			for (ClickModule m : p.modules()) {
				assertEquals(p.category(), m.category());
				modules.add(m.id());
				gui.toggleExpanded(p, m);
				for (OptionRow r : m.rows()) rows.add(m.id() + "/" + r.spec().key());
			}
		}
		assertEquals(classicCards, modules, "same features in the same order");
		// The classic screen puts General's theme samples last (they filled the first screen at GUI scale 3 and 4); the
		// ClickGUI cycles the theme in one line, at the top.
		String theme = ConfigScreenModel.GLOBAL_ID + "/" + Config.THEME;
		assertEquals(theme, rows.getFirst());
		rows.remove(theme);
		rows.add(rows.indexOf(classicRows.get(classicRows.indexOf(theme) - 1)) + 1, theme);
		assertEquals(classicRows, rows, "same options in the same order");
		assertEquals(SettingsWordingTest.SPECS.size() + 1, modules.size());
	}

	@ParameterizedTest
	@ValueSource(strings = {"secret", "terminal", "sound", "Blood", "  crypt ", "zzzz", "hud scale"})
	void theSearchFindsWhatTheClassicScreenFinds(String query) {
		ConfigScreenModel classic = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, PREFS);
		classic.paste(query);
		classic.layout(960, 540);
		Set<String> expected = new TreeSet<>();
		for (Card c : classic.cards()) expected.add(c.id());

		gui.paste(query);
		gui.layout(960, 540);
		Set<String> found = new TreeSet<>();
		for (ClickPanel p : gui.panels()) {
			assertEquals(!p.shown().isEmpty(), gui.shows(p), p.title());
			for (ClickModule m : p.shown()) found.add(m.id());
		}
		assertEquals(expected, found);
	}

	@Test
	void clearingTheSearchShowsEverythingAgain() {
		gui.paste("terminal");
		gui.layout(960, 540);
		assertTrue(gui.searching());
		assertTrue(gui.panels().stream().anyMatch(p -> !gui.shows(p)), "a panel without a match is hidden");
		assertTrue(gui.clearSearch());
		assertFalse(gui.clearSearch(), "a second Escape closes");
		for (ClickPanel p : gui.panels()) {
			assertTrue(gui.shows(p));
			assertEquals(p.modules(), p.shown());
		}
	}

	@Test
	void rightClickOpensAModuleAndItsPanelGrows() {
		gui.layout(960, 540);
		ClickPanel p = gui.panel(Category.BOSS);
		ClickModule m = p.modules().stream().filter(x -> x.rows().size() >= 2).findFirst().orElseThrow();
		int before = p.box().h();
		Rect row = p.moduleRow(m);
		gui.press(row.x() + 5, row.y() + 5, ClickGuiModel.RIGHT);
		assertTrue(m.expanded());
		assertEquals(before + m.height() - ClickGuiLayout.MODULE_H, p.box().h());
		Rect second = p.optionRow(m, m.rows().get(1));
		assertEquals(second.y(), row.bottom() + ClickGuiLayout.rowHeight(m.rows().get(0).spec()));
		Hit option = gui.hit(second.x() + 15, second.y() + 1);
		assertEquals(Kind.OPTION, option.kind());
		assertSame(m.rows().get(1), option.row());
		gui.press(row.x() + 5, row.y() + 5, ClickGuiModel.RIGHT);
		assertFalse(m.expanded());
		assertEquals(before, p.box().h());
	}

	@Test
	void leftClickSwitchesAFeatureAndOpensTheGlobalOptions() {
		gui.layout(960, 540);
		ClickPanel general = gui.panel(Category.GENERAL);
		ClickModule global = general.modules().getFirst();
		assertFalse(global.switchable());
		Rect row = general.moduleRow(global);
		gui.press(row.x() + 3, row.y() + 3, ClickGuiModel.LEFT);
		assertTrue(global.expanded(), "the global options have no switch: a left click opens them");

		ClickPanel boss = gui.panel(Category.BOSS);
		ClickModule m = boss.modules().getFirst();
		boolean was = m.feature().enabled();
		Rect r = boss.moduleRow(m);
		gui.press(r.x() + 3, r.y() + 3, ClickGuiModel.LEFT);
		assertEquals(!was, m.feature().enabled(), "the same config the classic screen edits");
		assertEquals(!was, config.feature(m.id()).orElseThrow().enabled());
		assertFalse(m.expanded());
	}

	@Test
	void aDragMovesThePanelByWhereItWasGrabbedAndClampsOnTheScreen() {
		gui.layout(960, 540);
		ClickPanel p = gui.panel(Category.PUZZLES);
		Rect header = p.header();
		gui.press(header.x() + 10, header.y() + 5, ClickGuiModel.LEFT);
		assertSame(p, gui.dragging());
		assertSame(p, gui.drawOrder().getLast(), "a pressed panel comes to the front");
		gui.drag(header.x() + 10 + 100, header.y() + 5 + 40);
		assertEquals(header.x() + 100, p.box().x());
		assertEquals(header.y() + 40, p.box().y());
		gui.drag(5000, 5000);
		assertEquals(960 - p.box().w(), p.box().x());
		assertEquals(ClickGuiLayout.roomBottom(540) - ClickGuiLayout.HEADER_H, p.box().y());
		gui.drag(-5000, -5000);
		assertEquals(0, p.box().x());
		assertEquals(0, p.box().y());
		gui.release();
		assertEquals(null, gui.dragging());
		assertEquals(Set.of(Category.PUZZLES), gui.places().keySet());
	}

	@Test
	void aMovedPanelKeepsItsPlaceAcrossGuiScales() {
		gui.layout(960, 540);
		ClickPanel p = gui.panel(Category.ALERTS);
		Rect header = p.header();
		gui.press(header.x() + 1, header.y() + 1, ClickGuiModel.LEFT);
		gui.drag(5000, 5000);
		gui.release();
		PanelPlace place = gui.places().get(Category.ALERTS);
		assertEquals(1.0, place.fx());
		assertEquals(1.0, place.fy());
		gui.layout(480, 270);
		assertEquals(480 - p.box().w(), p.box().x(), "still in the bottom-right corner at GUI scale 4");
		assertEquals(ClickGuiLayout.roomBottom(270) - ClickGuiLayout.HEADER_H, p.box().y());

		ClickGuiModel again = new ClickGuiModel(config, PREFS);
		again.restore(gui.places(), gui.folds());
		again.layout(427, 240);
		assertEquals(427 - again.panel(Category.ALERTS).box().w(), again.panel(Category.ALERTS).box().x());
		again.resetPlaces();
		again.layout(427, 240);
		assertTrue(again.places().isEmpty());
		assertEquals(ClickGuiLayout.start(again.panels().size(), 427, 240).get(again.panels().indexOf(again.panel(Category.ALERTS))).x(),
				again.panel(Category.ALERTS).box().x());
	}

	@Test
	void rightClickOnTheHeaderFoldsWithoutCountingAsAMove() {
		gui.layout(480, 270);
		ClickPanel p = gui.panel(Category.RUN_INFO);
		Rect header = p.header();
		gui.press(header.x() + 5, header.y() + 5, ClickGuiModel.RIGHT);
		assertTrue(p.folded());
		assertEquals(ClickGuiLayout.HEADER_H, p.box().h());
		assertEquals(Kind.HEADER, gui.hit(header.x() + 5, header.y() + 5).kind());
		assertTrue(gui.places().isEmpty());
		assertEquals(Set.of(Category.RUN_INFO), gui.folds());
		gui.press(header.x() + 5, header.y() + 5, ClickGuiModel.RIGHT);
		assertFalse(p.folded());
		assertTrue(gui.folds().isEmpty());
	}

	@Test
	void aTallPanelScrollsInsideAndNeverPassesTheSearch() {
		gui.layout(427, 240);
		ClickPanel p = gui.panels().stream().max((a, b) -> a.modules().size() - b.modules().size()).orElseThrow();
		for (ClickModule m : p.modules()) gui.toggleExpanded(p, m);
		assertTrue(p.maxScroll() > 0);
		Rect body = p.body();
		assertTrue(gui.scroll(body.x() + 4, body.y() + 4, -1000));
		assertEquals(p.maxScroll(), p.scroll());
		assertFalse(gui.scroll(body.x() + 4, body.y() + 4, -1));
		assertTrue(gui.scroll(body.x() + 4, body.y() + 4, 1000));
		assertEquals(0, p.scroll());
		assertTrue(p.box().bottom() <= ClickGuiLayout.roomBottom(240));
		// Closing everything again leaves nothing to scroll.
		gui.scroll(body.x() + 4, body.y() + 4, -1000);
		for (ClickModule m : p.modules()) gui.toggleExpanded(p, m);
		assertTrue(p.scroll() <= p.maxScroll());
	}

	@Test
	void theTopmostPanelGetsTheMouse() {
		gui.layout(960, 540);
		ClickPanel a = gui.panel(Category.GENERAL);
		ClickPanel b = gui.panel(Category.RUN_INFO);
		Rect ha = a.header();
		Rect hb = b.header();
		gui.press(hb.x() + 2, hb.y() + 2, ClickGuiModel.LEFT);
		gui.drag(ha.x() + 40 + 2, ha.y() + 2);
		gui.release();
		assertSame(b, gui.hit(ha.x() + 50, ha.y() + 4).panel(), "the moved panel lies on top");
		assertSame(a, gui.hit(ha.x() + 4, ha.y() + 4).panel());
		gui.press(ha.x() + 4, ha.y() + 4, ClickGuiModel.LEFT);
		gui.release();
		assertSame(a, gui.drawOrder().getLast());
		assertSame(a, gui.hit(ha.x() + 50, ha.y() + 4).panel(), "pressed, it comes to the front");
	}

	@Test
	void theSearchBoxIsAtTheBottomCentre() {
		gui.layout(960, 540);
		Rect s = gui.search();
		assertEquals(Kind.SEARCH, gui.hit(s.centreX(), s.centreY()).kind());
		assertEquals(540 - ClickGuiLayout.MARGIN, s.bottom());
		assertEquals(480, s.centreX());
	}

	@Test
	void aPlaceIsAlwaysAFractionOfTheRoom() {
		assertEquals(new PanelPlace(0, 1), new PanelPlace(-3, 7));
		assertEquals(new PanelPlace(0, 0), new PanelPlace(Double.NaN, Double.POSITIVE_INFINITY));
	}

	// Option editing: the same edits as the classic screen, through OptionEdits.

	/** The first module with an option of this kind, opened, with the panel laid out at 960x540. */
	private record Found(ClickPanel panel, ClickModule module, OptionRow row) {
		Rect rect() {
			return panel.optionRow(module, row);
		}
	}

	private Found open(Class<?> kind) {
		gui.layout(960, 540);
		for (ClickPanel p : gui.panels()) {
			for (ClickModule m : p.modules()) {
				for (OptionRow r : m.rows()) {
					if (!kind.isInstance(r.spec())) continue;
					gui.toggleExpanded(p, m);
					gui.layout(960, 540);
					return new Found(p, m, r);
				}
			}
		}
		throw new AssertionError("no option of " + kind);
	}

	@Test
	void aLeftClickOnASwitchRowFlipsItAndTheResetGlyphPutsItBack() {
		Found f = open(OptionSpec.BoolOption.class);
		String key = f.row().spec().key();
		boolean was = f.module().options().bool(key);
		Rect r = f.rect();
		assertEquals(Kind.OPTION, gui.hit(r.x() + 30, r.y() + 3).kind());
		assertEquals(Kind.OPTION, gui.hit(r.x() + 3, r.y() + 3).kind(), "no reset glyph while it is the default");
		gui.press(r.x() + 30, r.y() + 3, ClickGuiModel.RIGHT);
		assertEquals(was, f.module().options().bool(key), "a right click doesn't flip a switch");
		gui.press(r.x() + 30, r.y() + 3, ClickGuiModel.LEFT);
		assertEquals(!was, f.module().options().bool(key));
		assertTrue(f.module().changed(f.row()));
		assertEquals(Kind.OPTION_RESET, gui.hit(r.x() + 3, r.y() + 3).kind());
		gui.press(r.x() + 3, r.y() + 3, ClickGuiModel.LEFT);
		assertEquals(was, f.module().options().bool(key));
		assertFalse(f.module().changed(f.row()));
	}

	@Test
	void aChoiceCyclesForwardOnLeftAndBackOnRightLikeTheClassicScreen() {
		Found f = open(OptionSpec.EnumOption.class);
		OptionSpec.EnumOption<?> e = (OptionSpec.EnumOption<?>) f.row().spec();
		Object[] values = e.type().getEnumConstants();
		Object start = f.module().options().get(e.key());
		Rect r = f.rect();
		gui.press(r.x() + 30, r.centreY(), ClickGuiModel.LEFT);
		assertEquals(values[(((Enum<?>) start).ordinal() + 1) % values.length], f.module().options().get(e.key()));
		gui.press(r.x() + 30, r.centreY(), ClickGuiModel.RIGHT);
		assertEquals(start, f.module().options().get(e.key()));
		gui.press(r.x() + 30, r.centreY(), ClickGuiModel.RIGHT);
		assertEquals(values[Math.floorMod(((Enum<?>) start).ordinal() - 1, values.length)],
				f.module().options().get(e.key()));
	}

	@Test
	void theThemeRowCyclesThroughTheInstalledThemes() {
		Found f = open(OptionSpec.ThemeOption.class);
		List<String> ids = ((OptionSpec.ThemeOption) f.row().spec()).ids();
		String start = config.global().themeId(Config.THEME);
		Rect r = f.rect();
		gui.press(r.x() + 30, r.centreY(), ClickGuiModel.LEFT);
		assertEquals(ids.get((ids.indexOf(start) + 1) % ids.size()), config.global().themeId(Config.THEME));
		gui.press(r.x() + 30, r.centreY(), ClickGuiModel.RIGHT);
		assertEquals(start, config.global().themeId(Config.THEME));
	}

	@Test
	void aSliderFollowsTheDragAndSavesOnceOnRelease() {
		Found f = open(OptionSpec.IntOption.class);
		OptionSpec.IntOption spec = (OptionSpec.IntOption) f.row().spec();
		Rect row = f.rect();
		assertEquals(ClickGuiLayout.SLIDER_H, row.h());
		Rect track = ClickGuiLayout.track(row);
		int[] saves = {0};
		config.addListener(() -> saves[0]++);
		gui.press(row.x() + 30, row.y() + 3, ClickGuiModel.LEFT);
		assertEquals(null, gui.sliding(), "the label's line is not the track");
		gui.press(track.x(), track.centreY(), ClickGuiModel.LEFT);
		assertSame(f.row(), gui.sliding());
		assertEquals(f.module().sharpOnly(f.row()) ? f.module().options().integer(spec.key()) : spec.min(),
				f.module().options().integer(spec.key()));
		gui.drag(track.right() + 50, 0);
		gui.drag(track.right() + 60, 0);
		assertEquals(0, saves[0], "batched while dragging");
		gui.release();
		assertEquals(null, gui.sliding());
		assertEquals(1, saves[0], "saved once, on release");
		if (!f.module().sharpOnly(f.row())) assertEquals(spec.max(), f.module().options().integer(spec.key()));
		assertTrue(f.module().changed(f.row()) || spec.defaultValue() == spec.max());
	}

	@Test
	void hudScaleStopsOnlyWhereTheHudIsSharp() {
		gui.layout(960, 540);
		ClickPanel general = gui.panel(Category.GENERAL);
		ClickModule global = general.modules().getFirst();
		OptionRow scale = global.rows().stream().filter(r -> r.spec().key().equals(Config.HUD_SCALE)).findFirst()
				.orElseThrow();
		assertTrue(global.sharpOnly(scale));
		gui.toggleExpanded(general, global);
		gui.layout(960, 540);
		gui.guiScale(2);
		Rect track = ClickGuiLayout.track(general.optionRow(global, scale));
		OptionSpec.IntOption spec = (OptionSpec.IntOption) scale.spec();
		for (int x = track.x(); x <= track.right(); x += 7) {
			gui.press(x, track.centreY(), ClickGuiModel.LEFT);
			gui.release();
			int v = global.options().integer(spec.key());
			assertEquals(HudScale.nearestSharp(OptionEdits.sliderValue(spec, track, x), 2), v);
		}
	}

	@Test
	void theButtonsSitBesideTheSearchAndResetShowsOnlyAfterAMove() {
		gui.layout(960, 540);
		Rect search = gui.search();
		Rect classic = gui.button(Kind.CLASSIC);
		Rect editor = gui.button(Kind.HUD_EDITOR);
		assertEquals(search.y(), classic.y());
		assertEquals(search.x() - ClickGuiLayout.GAP, classic.right());
		assertEquals(search.right() + ClickGuiLayout.GAP, editor.x());
		assertEquals(null, gui.button(Kind.RESET), "nothing moved: nothing to reset");
		assertEquals(Kind.CLASSIC, gui.hit(classic.x() + 2, classic.y() + 2).kind());
		assertEquals(Kind.HUD_EDITOR, gui.press(editor.x() + 2, editor.y() + 2, ClickGuiModel.LEFT).kind());

		Rect header = gui.panel(Category.BOSS).header();
		gui.press(header.x() + 5, header.y() + 5, ClickGuiModel.RIGHT);
		Rect reset = gui.button(Kind.RESET);
		assertEquals(classic.x() - ClickGuiLayout.GAP, reset.right());
		assertEquals(Kind.RESET, gui.press(reset.x() + 2, reset.y() + 2, ClickGuiModel.LEFT).kind());
		assertTrue(gui.folds().isEmpty());
		assertFalse(gui.panel(Category.BOSS).folded());
		assertEquals(null, gui.button(Kind.RESET));
	}

	@ParameterizedTest
	@CsvSource({"960,540", "480,270", "427,240", "320,240"})
	void theButtonsStayOnTheScreenAndOffTheSearchAndPanels(int w, int h) {
		gui.layout(w, h);
		Rect header = gui.panel(Category.BOSS).header();
		gui.press(header.x() + 5, header.y() + 5, ClickGuiModel.RIGHT);
		for (Kind k : ClickGuiModel.BUTTONS) {
			Rect b = gui.button(k);
			if (b == null) continue;
			assertTrue(b.x() >= ClickGuiLayout.MARGIN && b.right() <= w - ClickGuiLayout.MARGIN, k + " at " + w);
			assertFalse(b.overlaps(gui.search()), k + " on the search");
			for (ClickPanel p : gui.panels()) assertFalse(b.overlaps(p.box()), k + " on " + p.title());
		}
		assertTrue(gui.button(Kind.CLASSIC) != null && gui.button(Kind.HUD_EDITOR) != null, "both fit at " + w);
	}

	@Test
	void aCategoryWithoutFeaturesHasNoPanelAndItsSavedPlaceIsIgnored() {
		assertEquals(null, gui.panel(Category.HUD), "HUD is the \"HUD editor\" button, not a panel saying \"Nothing here yet\"");
		assertEquals(Category.values().length - 1, gui.panels().size());
		gui.restore(Map.of(Category.HUD, new PanelPlace(0.5, 0.5)), Set.of(Category.HUD));
		gui.layout(960, 540);
		assertTrue(gui.places().isEmpty() && gui.folds().isEmpty());
		assertEquals(null, gui.button(Kind.RESET), "a stale HUD place doesn't count as a moved panel");
	}

	/** 1920x1080 at GUI scales 2, 3 and 4, and the 854x480 window at 2. */
	@ParameterizedTest
	@CsvSource({"960,540", "640,360", "480,270", "427,240"})
	void noNameIsCutWithEveryModuleOpen(int w, int h) {
		ClickGuiModel fit = new ClickGuiModel(config, PREFS, HudEditorTest::vanillaWidth);
		fit.layout(w, h);
		for (ClickPanel p : fit.panels()) {
			String where = w + "x" + h + " " + p.title();
			assertTrue(p.box().w() >= fit.need(), where);
			assertTrue(p.box().right() <= w, where + " off the screen");
			assertTrue(ClickGuiLayout.NAME_X + HudEditorTest.vanillaWidth(p.title()) + ClickGuiLayout.NAME_PAD <= p.box().w(), where);
			for (ClickModule m : p.modules()) {
				fit.toggleExpanded(p, m);
				int chevron = m.rows().isEmpty() ? 0 : ClickGuiLayout.CHEVRON_W + ClickGuiLayout.CHEVRON_GAP;
				assertTrue(ClickGuiLayout.NAME_X + HudEditorTest.vanillaWidth(m.title()) + chevron + ClickGuiLayout.NAME_PAD
						<= p.box().w(), where + ": " + m.title());
				for (OptionRow r : m.rows()) {
					int room = p.box().w() - ClickGuiLayout.INDENT - ClickGuiLayout.PAD;
					int label = HudEditorTest.vanillaWidth(r.spec().name());
					int control = switch (r.spec()) {
						case OptionSpec.BoolOption b -> ClickGuiLayout.CONTROL_GAP + ClickGuiLayout.SWITCH_W;
						case OptionSpec.ColourOption c -> ClickGuiLayout.CONTROL_GAP + ClickGuiLayout.SWATCH;
						case OptionSpec.IntOption i -> ClickGuiLayout.LABEL_GAP + HudEditorTest.vanillaWidth(r.valueText() + r.spec().unit());
						default -> ClickGuiLayout.LABEL_GAP + ClickGuiLayout.CYCLE + HudEditorTest.vanillaWidth(r.valueText());
					};
					assertTrue(label + control <= room, where + ", " + m.title() + ": " + r.spec().name() + " " + r.valueText());
					if (!(r.spec() instanceof OptionSpec.BoolOption || r.spec() instanceof OptionSpec.ColourOption
							|| r.spec() instanceof OptionSpec.IntOption)) {
						assertEquals(HudEditorTest.vanillaWidth(r.valueText()), ClickGuiLayout.valueRoom(label,
								HudEditorTest.vanillaWidth(r.valueText()), room - ClickGuiLayout.CYCLE), "the value isn't cut either: " + r.valueText());
					}
				}
			}
		}
	}

	@Test
	void namesStayShortEnoughForThreeColumnsAtGuiScaleFour() {
		ClickGuiModel fit = new ClickGuiModel(config, PREFS, HudEditorTest::vanillaWidth);
		assertEquals(3, ClickGuiLayout.columns(fit.panels().size(), 480, fit.need()),
				"need " + fit.need() + ": a longer name halves what a panel shows at 1920x1080, GUI scale 4");
		assertEquals(fit.panels().size(), ClickGuiLayout.columns(fit.panels().size(), 960, fit.need()), "one row at scale 2");
	}

	@Test
	void aSearchWithNoMatchSaysSo() {
		assertFalse(gui.noMatch(), "no search");
		gui.paste("blaze");
		assertFalse(gui.noMatch());
		gui.clearSearch();
		gui.paste("zzqx");
		assertTrue(gui.noMatch());
		assertEquals("No settings match \"zzqx\"", gui.noMatchText(400, HudEditorTest::vanillaWidth));
		String cut = gui.noMatchText(110, HudEditorTest::vanillaWidth);
		assertTrue(HudEditorTest.vanillaWidth(cut) <= 110 && cut.endsWith("\""), cut);
	}

	@Test
	void everyChoiceValueFitsNotJustTheDefault() {
		ClickGuiModel fit = new ClickGuiModel(config, PREFS, HudEditorTest::vanillaWidth);
		for (ClickPanel p : fit.panels()) {
			for (ClickModule m : p.modules()) {
				for (OptionRow r : m.rows()) {
					if (!(r.spec() instanceof OptionSpec.EnumOption<?> e)) continue;
					for (Object v : e.defaultValue().getDeclaringClass().getEnumConstants()) {
						m.options().set(e.key(), v);
						int need = ClickGuiLayout.INDENT + HudEditorTest.vanillaWidth(r.spec().name()) + ClickGuiLayout.LABEL_GAP
								+ ClickGuiLayout.CYCLE + HudEditorTest.vanillaWidth(r.valueText()) + ClickGuiLayout.PAD;
						assertTrue(need <= fit.need(), m.title() + ": " + r.spec().name() + " " + r.valueText());
					}
				}
			}
		}
	}

	@Test
	void aChoiceGetsItsOwnWidthUpToSixtyPercent() {
		int room = 106;
		assertEquals(30, ClickGuiLayout.valueRoom(40, 30, room), "both fit: the value's own width");
		assertEquals(room * 3 / 5, ClickGuiLayout.valueRoom(80, 90, room), "both long: 60 % for the value");
		assertEquals(room - ClickGuiLayout.LABEL_GAP - 10, ClickGuiLayout.valueRoom(10, 200, room),
				"a short label leaves the value more than 60 %");
		assertEquals(50, ClickGuiLayout.valueRoom(90, 50, room), "a short value is never cut for a long label");
	}

	@Test
	void theClickGuiIsAModuleOfGeneralWithItsOptions() {
		ClickPanel general = gui.panel(Category.GENERAL);
		assertEquals(List.of(ConfigScreenModel.GLOBAL_ID, "click_gui", "debug_logging", "screens"),
				general.modules().stream().map(ClickModule::id).toList());
		ClickModule m = general.modules().get(1);
		assertTrue(m.switchable() && m.on());
		assertEquals(List.of("blur", "animations", "glow", "sounds", "remember"),
				m.rows().stream().map(r -> r.spec().key()).toList());
	}

	// Motion.

	private ClickGuiModel moving() {
		return new ClickGuiModel(config, UiPrefs.fixed(false, false));
	}

	@Test
	void aModuleOpensAndClosesEasedAndHitsFollowTheDrawnHeight() {
		ClickGuiModel m = moving();
		m.now(0, true);
		m.layout(960, 540);
		ClickPanel general = m.panel(Category.GENERAL);
		ClickModule global = general.modules().getFirst();
		ClickModule next = general.modules().get(1);
		m.toggleExpanded(general, global);
		assertEquals(ClickGuiLayout.MODULE_H, global.height(), "nothing shows on the first frame");
		m.now(Theme.MOTION_OPEN_MS / 3, true);
		int mid = global.height();
		assertTrue(mid > ClickGuiLayout.MODULE_H, "opening at a third: " + mid);
		m.now(10_000, true);
		int full = global.height();
		assertTrue(full > mid, "open: " + full);

		// Mid-close the next module starts right under the drawn part, and a press there hits it, not a hidden row.
		m.toggleExpanded(general, global);
		m.now(10_000 + Theme.MOTION_OPEN_MS / 3, true);
		int closing = global.height();
		assertTrue(closing > ClickGuiLayout.MODULE_H && closing < full, "closing: " + closing);
		Rect nextRow = general.moduleRow(next);
		assertEquals(general.moduleRow(global).y() + closing, nextRow.y());
		Hit h = m.hit(nextRow.x() + 30, nextRow.y() + 2);
		assertEquals(Kind.MODULE, h.kind());
		assertSame(next, h.module());
		Rect first = general.optionRow(global, global.rows().getFirst());
		assertEquals(Kind.OPTION, m.hit(first.x() + 30, first.y() + 2).kind(), "the uncovered rows still take presses");
		m.now(20_000, true);
		assertEquals(ClickGuiLayout.MODULE_H, global.height());
		assertFalse(global.showsRows());
	}

	@Test
	void reduceMotionOrAnimationsOffOpenAtOnce() {
		ClickGuiModel reduced = gui;
		reduced.now(0, true);
		reduced.layout(960, 540);
		ClickPanel p = reduced.panel(Category.GENERAL);
		ClickModule global = p.modules().getFirst();
		reduced.toggleExpanded(p, global);
		assertTrue(global.height() > ClickGuiLayout.MODULE_H, "Reduce motion: open at once");

		ClickGuiModel off = moving();
		off.now(0, false);
		off.layout(960, 540);
		ClickPanel q = off.panel(Category.GENERAL);
		off.toggleExpanded(q, q.modules().getFirst());
		assertEquals(global.height(), q.modules().getFirst().height(), "Animations off: open at once");
		off.fold(q, true);
		assertEquals(ClickGuiLayout.HEADER_H, q.box().h());
	}

	@Test
	void aPanelFoldsEasedAndARestoredFoldIsInstant() {
		ClickGuiModel m = moving();
		m.now(0, true);
		m.layout(960, 540);
		ClickPanel p = m.panel(Category.GENERAL);
		int open = p.box().h();
		m.fold(p, true);
		m.now(Theme.MOTION_OPEN_MS / 3, true);
		int mid = p.box().h();
		assertTrue(mid > ClickGuiLayout.HEADER_H && mid < open, "folding: " + mid + " of " + open);
		m.now(10_000, true);
		assertEquals(ClickGuiLayout.HEADER_H, p.box().h());

		ClickGuiModel restored = moving();
		restored.now(0, true);
		restored.restore(Map.of(), Set.of(Category.GENERAL));
		restored.now(1, true);
		restored.layout(960, 540);
		assertEquals(ClickGuiLayout.HEADER_H, restored.panel(Category.GENERAL).box().h(), "no fold ease on open");
	}
}
