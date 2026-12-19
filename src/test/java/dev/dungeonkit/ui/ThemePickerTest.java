package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.ThemePicker;
import dev.dungeonkit.ui.config.ThemePicker.Sample;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** "Theme" at the top of General: a sample of each theme, and a click picks one (docs/DESIGN.md "Themes", Choosing). */
class ThemePickerTest {
	private Config config;
	private AtomicInteger measured;
	private ConfigScreenModel model;
	private int w;
	private int h;

	@BeforeEach
	void setUp() {
		open(480, 270, UiPrefs.fixed(true, false));
	}

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private void open(int w, int h, UiPrefs prefs) {
		this.w = w;
		this.h = h;
		config = new Config();
		Look.follow(config);
		measured = new AtomicInteger();
		model = new ConfigScreenModel(config, Map.of(), s -> {
			measured.incrementAndGet();
			return HudEditorTest.vanillaWidth(s);
		}, prefs);
		model.layout(w, h);
	}

	private Card general() {
		return model.cards().getFirst();
	}

	private OptionRow row() {
		return general().rows().getLast();
	}

	private Sample sample(HudTheme theme) {
		return row().picker().samples().stream().filter(s -> s.theme() == theme).findFirst().orElseThrow();
	}

	private HudTheme theme() {
		return HudTheme.valueOf(config.global().themeId(Config.THEME).toUpperCase(java.util.Locale.ROOT));
	}

	private static double midX(Rect r) {
		return r.x() + r.w() / 2.0;
	}

	private static double midY(Rect r) {
		return r.y() + r.h() / 2.0;
	}

	private static boolean within(Rect outer, int x, int y, int w, int h) {
		return x >= outer.x() && y >= outer.y() && x + w <= outer.right() && y + h <= outer.bottom();
	}

	private static boolean within(Rect outer, Rect r) {
		return within(outer, r.x(), r.y(), r.w(), r.h());
	}

	/** Puts the mouse on a theme's sample, scrolled into the list first. */
	private void click(HudTheme theme, boolean secondary) {
		Rect r = sample(theme).box();
		model.press(midX(r), r.y() + 5, secondary);
		model.layout(w, h);
	}

	private void focusTheme() {
		for (int i = 0; i < 50; i++) {
			model.focusNext(1);
			model.layout(w, h);
			if (model.focus().kind() == Kind.OPTION && model.focus().row() == row()) return;
		}
		throw new AssertionError("Tab never reached the picker");
	}

	private static void assertFits(Sample s, String where) {
		Panel p = s.panel();
		assertTrue(within(s.box(), s.plate()), where);
		assertTrue(within(s.plate(), s.panelX(), s.panelY(), (int) Math.ceil(p.width() * s.panelScale()),
				(int) Math.ceil(p.height() * s.panelScale())), where + ": panel");
		int alertY = s.alertTop();
		assertTrue(alertY >= s.panelY() + Math.ceil(p.height() * s.panelScale()), where + ": alert below the panel");
		for (String text : List.of(s.alert().title(), s.alertSubtitle())) {
			int tw = Math.round(HudEditorTest.vanillaWidth(text) * (text.equals(s.alert().title()) ? s.titleScale() : 1));
			assertTrue(within(s.plate(), s.plate().centreX() - tw / 2, alertY, tw, Alerts.HEIGHT), where + ": " + text);
		}
	}

	@ParameterizedTest
	@CsvSource({"480, 270, false", "427, 240, false", "480, 270, true", "427, 240, true", "960, 540, false"})
	void theSamplesStandSideBySideAndNothingIsClipped(int w, int h, boolean colourblind) {
		open(w, h, UiPrefs.fixed(true, colourblind));
		List<Sample> all = row().picker().samples();
		Sample left = all.getFirst(), right = all.get(1), last = all.getLast();
		assertEquals(left.box().y(), right.box().y(), "the first two side by side at least");
		for (int i = 1; i < all.size(); i++) {
			Rect a = all.get(i - 1).box(), b = all.get(i).box();
			assertTrue(a.y() == b.y() ? a.right() < b.x() : a.bottom() < b.y() && b.x() == left.box().x(), "in rows: " + a + " " + b);
			assertEquals(a.w(), b.w());
			assertEquals(a.h(), b.h());
		}
		// Rows as even as they can be: four stand 4 × 1 or 2 × 2, never 3 + 1.
		int columns = (int) all.stream().filter(s -> s.box().y() == left.box().y()).count();
		int inLast = (int) all.stream().filter(s -> s.box().y() == last.box().y()).count();
		assertTrue(columns - inLast <= 1, "even rows: " + columns + " then " + inLast + " at " + w);
		if (w >= 960) assertEquals(2, columns, "four stand 2 × 2 in the settings window's General card at 960 × 540");
		for (Sample s : all) {
			assertTrue(within(general().box(), s.box()));
			assertFits(s, s.name() + " at " + w);
			assertEquals(1f, s.panelScale(), "the panel at its real size");
			assertEquals(Theme.DISPLAY_SCALE, s.titleScale(), "the alert, too");
			assertTrue(s.box().h() + 2 * SelectionFrame.OUT <= model.list().h(), "seen as a whole: " + s.box().h() + " of " + model.list().h());
		}
		assertTrue(row().y() + 10 <= left.box().y(), "below the name of the option");
		List<OptionRow> rows = general().rows();
		assertTrue(rows.get(rows.size() - 2).y() + ConfigLayout.OPTION_HEIGHT <= row().y(), "under the other options");
		assertTrue(last.box().bottom() < general().box().bottom(), "the card's end");
	}

	/** At GUI scale 3 and 4 the samples took the first screen; General's other options now stand above them, all in sight. */
	@ParameterizedTest
	@CsvSource({"480, 270", "640, 360"})
	void generalsOtherOptionsAreAboveTheFold(int w, int h) {
		open(w, h, UiPrefs.fixed(true, false));
		for (OptionRow r : general().rows()) {
			if (r.picker() != null) continue;
			assertTrue(r.y() + ConfigLayout.OPTION_HEIGHT <= model.list().bottom(), r.spec().name() + " in the first screen at " + w);
		}
		assertTrue(row().y() + ConfigLayout.OPTION_HEIGHT <= model.list().bottom(), "and the Theme line under them");
	}

	/** As narrow as the game gets (320 px). */
	@Test
	void withoutRoomForTwoTheyStandOneBelowTheOther() {
		open(320, 240, UiPrefs.fixed(true, true));
		Sample first = sample(HudTheme.CRYPTLIGHT), second = sample(HudTheme.COMPETITIVE);
		assertEquals(first.box().x(), second.box().x());
		assertTrue(first.box().bottom() < second.box().y());
		assertTrue(second.box().bottom() < general().box().bottom());
		for (Sample s : List.of(first, second)) {
			assertTrue(within(general().box(), s.box()));
			assertFits(s, s.name());
		}
	}

	@Test
	void eachSampleHasItsOwnLookWhateverIsChosen() {
		for (HudTheme chosen : HudTheme.values()) {
			config.global().set(Config.THEME, chosen);
			model.layout(w, h);
			assertEquals(Look.CRYPTLIGHT, sample(HudTheme.CRYPTLIGHT).panel().look());
			assertEquals(Look.CRYPTLIGHT, sample(HudTheme.CRYPTLIGHT).look());
			assertEquals(Look.COMPETITIVE, sample(HudTheme.COMPETITIVE).panel().look());
			assertEquals(Look.COMPETITIVE, sample(HudTheme.COMPETITIVE).look());
			assertEquals(Look.VIGIL, sample(HudTheme.VIGIL).panel().look());
			assertEquals(Look.VIGIL, sample(HudTheme.VIGIL).look());
			assertEquals(Look.of(chosen, true), Look.current(), "the HUD's is not touched");
			for (Sample s : row().picker().samples()) assertEquals(s.theme() == chosen, row().picker().isChosen(s));
		}
	}

	@Test
	void bothSayTheSame() {
		Sample a = sample(HudTheme.CRYPTLIGHT), b = sample(HudTheme.COMPETITIVE);
		assertSame(a.alert(), b.alert());
		assertEquals("Wither key", a.alert().title());
		assertEquals("Picked up by Steve", a.alertSubtitle());
		assertEquals("Picked up by Steve", b.alertSubtitle());
		assertEquals(a.panel().title(), b.panel().title());
		assertEquals(a.panel().hero().shownValue(), b.panel().hero().shownValue());
		assertEquals(a.panel().rowCount(), b.panel().rowCount());
		for (int i = 0; i < a.panel().rowCount(); i++) {
			assertEquals(a.panel().rowAt(i).label(), b.panel().rowAt(i).label());
			assertEquals(a.panel().rowAt(i).shownValue(), b.panel().rowAt(i).shownValue());
		}
		assertEquals(a.alertTop() - a.box().y(), b.alertTop() - b.box().y(), "the title stands in the same place, as in the game");
	}

	@Test
	void competitivesSampleFollowsPanelBackground() {
		config.global().set(Config.PANEL_BACKGROUND, false);
		model.layout(w, h);
		assertEquals(Look.COMPETITIVE_BARE, sample(HudTheme.COMPETITIVE).panel().look());
		assertEquals(Look.COMPETITIVE_BARE, sample(HudTheme.COMPETITIVE).look());
		assertEquals(Look.CRYPTLIGHT, sample(HudTheme.CRYPTLIGHT).panel().look());
	}

	@Test
	void aClickPicksTheOneUnderTheMouseAtOnce() {
		AtomicInteger saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
		click(HudTheme.ORBIT, false);
		assertEquals(HudTheme.ORBIT, theme());
		assertEquals(Look.ORBIT, Look.current());
		click(HudTheme.ORBIT, false);
		assertEquals(HudTheme.ORBIT, theme(), "again changes nothing");
		assertEquals(1, saves.get());
		click(HudTheme.CRYPTLIGHT, true);
		assertEquals(HudTheme.ORBIT, theme(), "there is no back to go to with the right button");
		click(HudTheme.CRYPTLIGHT, false);
		assertEquals(HudTheme.CRYPTLIGHT, theme());
	}

	@Test
	void betweenTheSamplesAndBesideTheNameThereIsNothingToPress() {
		Rect a = sample(HudTheme.CRYPTLIGHT).box(), b = sample(HudTheme.ORBIT).box();
		assertEquals(Kind.CARD, model.hit((a.right() + b.x()) / 2.0, a.y() + 5).kind());
		assertEquals(Kind.CARD, model.hit(a.x() + 2, row().y() + 2).kind());
		assertNull(model.hoveredTheme());
		assertEquals(Kind.OPTION, model.hit(b.x() + 5, b.y() + 5).kind());
		assertSame(sample(HudTheme.ORBIT), model.hoveredTheme());
	}

	@Test
	void theArrowsGoTheWayTheyPointAndTheBracketsFollow() {
		focusTheme();
		assertEquals(sample(HudTheme.CRYPTLIGHT).box(), model.focusRect());
		assertTrue(model.adjust(-1, false));
		assertEquals(HudTheme.CRYPTLIGHT, theme(), "nothing is left of it");
		assertTrue(model.adjust(1, false));
		model.layout(w, h);
		assertEquals(HudTheme.ORBIT, theme());
		assertEquals(sample(HudTheme.ORBIT).box(), model.focusRect());
		assertTrue(model.adjust(1, false));
		model.layout(w, h);
		assertEquals(HudTheme.VIGIL, theme());
		assertEquals(sample(HudTheme.VIGIL).box(), model.focusRect());
		assertTrue(model.adjust(1, false));
		model.layout(w, h);
		assertEquals(HudTheme.COMPETITIVE, theme());
		assertEquals(sample(HudTheme.COMPETITIVE).box(), model.focusRect());
		assertTrue(model.adjust(1, false));
		assertEquals(HudTheme.COMPETITIVE, theme(), "nothing is right of the last");
		model.activate();
		model.layout(w, h);
		assertEquals(HudTheme.CRYPTLIGHT, theme(), "Enter goes on to the next, round at the end, as with every choice");
	}

	@ParameterizedTest
	@CsvSource({"480, 270", "427, 240", "320, 240"})
	void theFocusedSampleIsSeenAsAWhole(int w, int h) {
		open(w, h, UiPrefs.fixed(true, false));
		focusTheme();
		for (int dir : new int[] {1, -1}) {
			Rect r = model.focusRect();
			assertTrue(r.y() - SelectionFrame.OUT >= model.list().y() && r.bottom() + SelectionFrame.OUT <= model.list().bottom(),
					r + " in " + model.list());
			model.adjust(dir, false);
			model.layout(w, h);
		}
	}

	@Test
	void theTooltipSaysWhatAClickDoesAndChangesFromOneSampleToTheOther() {
		Rect a = sample(HudTheme.CRYPTLIGHT).box(), b = sample(HudTheme.ORBIT).box();
		assertEquals(List.of("Cryptlight is in use"), model.tooltip(a.x() + 5, a.y() + 5));
		assertEquals(List.of("Click to use Orbit"), model.tooltip(b.x() + 5, b.y() + 5));
		click(HudTheme.ORBIT, false);
		assertEquals(List.of("Orbit is in use"), model.tooltip(b.x() + 5, b.y() + 5));
		focusTheme();
		assertTrue(String.join(" ", model.focusTooltip()).endsWith("Left and Right to change."));
	}

	@Test
	void theResetGlyphStandsBesideTheNameAndWorks() {
		click(HudTheme.ORBIT, false);
		Rect r = row().reset();
		assertEquals(row().y(), r.y());
		Hit hit = model.hit(midX(r), midY(r));
		assertEquals(Kind.OPTION_RESET, hit.kind());
		model.press(midX(r), midY(r), false);
		assertEquals(HudTheme.CRYPTLIGHT, theme());
	}

	@Test
	void theSearchFindsIt() {
		for (String word : List.of("theme", "competitive", "vigil", "cryptlight")) {
			model.clearSearch();
			model.paste(word);
			model.layout(w, h);
			assertEquals(ConfigScreenModel.GLOBAL_ID, general().id(), word);
			assertEquals(HudTheme.values().length, row().picker().samples().size());
		}
	}

	@Test
	void onlyTheThemeHasSamples() {
		List<String> with = new ArrayList<>();
		for (OptionRow r : general().rows()) if (r.picker() != null) with.add(r.spec().key());
		assertEquals(List.of(Config.THEME), with);
	}

	/** Colourblind mode is switched on this very card. */
	@Test
	void theSamplesTakeTheGlyphsOfColourblindMode() {
		boolean[] colourblind = {false};
		open(480, 270, new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return true;
			}

			@Override
			public boolean colourblind() {
				return colourblind[0];
			}
		});
		Panel p = sample(HudTheme.CRYPTLIGHT).panel();
		String before = p.rowAt(p.rowCount() - 1).shownValue();
		colourblind[0] = true;
		config.global().set(Config.COLOURBLIND, true);
		model.layout(w, h);
		p = sample(HudTheme.CRYPTLIGHT).panel();
		assertEquals(Theme.GLYPH_BAD + " " + before, p.rowAt(p.rowCount() - 1).shownValue());
		assertNotEquals(Theme.DANGER, p.rowAt(p.rowCount() - 1).shownColour());
	}

	/** A theme that changes while the card is still opening. */
	@Test
	void aSwitchWhileTheCardMovesKeepsItWhole() {
		AtomicLong clock = new AtomicLong(1_000);
		config = new Config();
		Look.follow(config);
		model = new ConfigScreenModel(config, Map.of(), HudEditorTest::vanillaWidth, UiPrefs.fixed(false, false)).clock(clock::get);
		model.layout(w, h);
		int open = general().box().h();
		model.toggleExpanded(ConfigScreenModel.GLOBAL_ID);
		clock.addAndGet(5_000);
		model.layout(w, h);
		model.toggleExpanded(ConfigScreenModel.GLOBAL_ID);
		clock.addAndGet(Theme.MOTION_MOVE_MS / 2);
		model.layout(w, h);
		assertTrue(general().clipping());
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		model.layout(w, h);
		assertTrue(row().picker().isChosen(sample(HudTheme.COMPETITIVE)));
		clock.addAndGet(5_000);
		model.layout(w, h);
		assertFalse(general().clipping());
		assertEquals(open, general().box().h(), "as high in both themes, so nothing below moves with the choice");
	}

	@Test
	void nothingIsMeasuredOrBuiltAgainInAnUnchangedFrame() {
		Sample s = sample(HudTheme.ORBIT);
		Rect box = s.box();
		model.tooltip(box.x() + 5, box.y() + 5);
		int before = measured.get();
		List<String> tip = model.tooltip(box.x() + 5, box.y() + 5);
		for (int i = 0; i < 5; i++) {
			model.layout(w, h);
			assertSame(tip, model.tooltip(box.x() + 5, box.y() + 5));
			assertSame(s, model.hoveredTheme());
		}
		assertEquals(before, measured.get());
		assertSame(box, s.box());
	}

	private void assertFocusSeen(String why) {
		Rect r = model.focusRect(), list = model.list();
		assertTrue(r.y() - SelectionFrame.OUT >= list.y() && r.bottom() + SelectionFrame.OUT <= list.bottom(), why + ": " + r + " in " + list);
	}

	/** The glyph is beside the option's name, and the focus goes from there to a sample that may be below the list's edge. */
	@Test
	void enterOnTheResetGlyphBringsTheChosenSampleIntoSight() {
		open(320, 240, UiPrefs.fixed(true, false));
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		model.layout(w, h);
		focusTheme();
		model.focusNext(1);
		model.layout(w, h);
		assertEquals(Kind.OPTION_RESET, model.focus().kind());
		model.scrollBy(100);
		model.layout(w, h);
		model.activate();
		model.layout(w, h);
		assertEquals(HudTheme.CRYPTLIGHT, theme());
		assertEquals(Kind.OPTION, model.focus().kind());
		assertEquals(sample(HudTheme.CRYPTLIGHT).box(), model.focusRect());
		assertFocusSeen("after the reset");
	}

	@Test
	void aWindowThatGetsNarrowerKeepsTheFocusedSampleInSight() {
		open(480, 270, UiPrefs.fixed(true, false));
		focusTheme();
		model.adjust(1, false);
		model.layout(480, 270);
		for (int[] size : new int[][] {{320, 240}, {480, 270}, {427, 240}, {320, 240}}) {
			model.layout(size[0], size[1]);
			assertEquals(sample(HudTheme.ORBIT).box(), model.focusRect());
			assertFocusSeen(size[0] + " px");
			assertFits(sample(HudTheme.ORBIT), size[0] + " px");
		}
	}

	/** {@code /dk set theme} and {@code /dk reset general} while a sample has the focus or its tooltip is up. */
	@Test
	void aChangeFromOutsideMovesBracketsAndTooltip() {
		focusTheme();
		config.global().set(Config.THEME, HudTheme.ORBIT);
		model.layout(w, h);
		assertEquals(sample(HudTheme.ORBIT).box(), model.focusRect());
		config.global().reset();
		model.layout(w, h);
		assertEquals(sample(HudTheme.CRYPTLIGHT).box(), model.focusRect());

		model.mouseMoved();
		Rect b = sample(HudTheme.ORBIT).box();
		assertEquals(List.of("Click to use Orbit"), model.tooltip(b.x() + 5, b.y() + 5));
		config.global().set(Config.THEME, HudTheme.ORBIT);
		model.layout(w, h);
		assertEquals(List.of("Orbit is in use"), model.tooltip(b.x() + 5, b.y() + 5), "the mouse didn't move");
	}

	@Test
	void resetOnTheCardGoesBackToCryptlightAndTabGoesOnFromThere() {
		focusTheme();
		model.adjust(1, false);
		config.global().set(Config.PANEL_BACKGROUND, false);
		model.layout(w, h);
		model.scrollBy(-100);
		model.layout(w, h);
		Rect r = general().reset();
		model.press(midX(r), midY(r), false);
		model.layout(w, h);
		assertEquals(HudTheme.CRYPTLIGHT, theme());
		assertEquals(Look.COMPETITIVE, sample(HudTheme.COMPETITIVE).look());
		assertNull(model.focusRect());
		model.focusNext(-1);
		model.layout(w, h);
		assertSame(general(), model.focus().card());
		assertEquals(Kind.OPTION, model.focus().kind(), "the last option of the card");
	}

	@Test
	void anotherFontIsMeasuredAgainForBothSamples() {
		int[] wide = {1};
		config = new Config();
		Look.follow(config);
		model = new ConfigScreenModel(config, Map.of(), s -> HudEditorTest.vanillaWidth(s) * wide[0], UiPrefs.fixed(true, false));
		model.layout(w, h);
		int before = sample(HudTheme.CRYPTLIGHT).panel().width();
		Rect box = sample(HudTheme.COMPETITIVE).box();
		wide[0] = 2;
		FontVersion.changed();
		model.layout(w, h);
		assertTrue(sample(HudTheme.CRYPTLIGHT).panel().width() > before);
		for (Sample s : row().picker().samples()) assertTrue(within(general().box(), s.box()));
		assertTrue(sample(HudTheme.CRYPTLIGHT).box().bottom() < sample(HudTheme.COMPETITIVE).box().y(), "no room for two any more");
		wide[0] = 1;
		FontVersion.changed();
		model.layout(w, h);
		assertEquals(before, sample(HudTheme.CRYPTLIGHT).panel().width());
		assertEquals(box, sample(HudTheme.COMPETITIVE).box());
	}

	/** Both are switches on the card with the samples. */
	@Test
	void colourblindModeAndPanelBackgroundTogetherFitAndLeaveNothingBehind() {
		config = new Config();
		Look.follow(config);
		model = new ConfigScreenModel(config, Map.of(), HudEditorTest::vanillaWidth, UiPrefs.of(config));
		model.layout(w, h);
		List<Rect> before = row().picker().samples().stream().map(s -> new Rect(s.panelX(), s.panelY(), s.panel().width(), s.panel().height())).toList();
		config.global().set(Config.COLOURBLIND, true);
		config.global().set(Config.PANEL_BACKGROUND, false);
		model.layout(w, h);
		for (Sample s : row().picker().samples()) {
			assertFits(s, s.name());
			assertTrue(s.panel().rowAt(s.panel().rowCount() - 1).shownValue().startsWith(Theme.GLYPH_BAD), s.name());
		}
		assertEquals(Look.COMPETITIVE_BARE, sample(HudTheme.COMPETITIVE).look());
		config.global().set(Config.COLOURBLIND, false);
		config.global().set(Config.PANEL_BACKGROUND, true);
		model.layout(w, h);
		assertEquals(before, row().picker().samples().stream().map(s -> new Rect(s.panelX(), s.panelY(), s.panel().width(), s.panel().height())).toList());
	}

	/** The backdrop stands for the world behind the HUD: light enough to show a black background, dark enough for bare text. */
	@Test
	void theBackdropShowsTheBackgroundAndLeavesTheTextReadable() {
		int world = Theme.rgb(Theme.SAMPLE_WORLD);
		assertTrue(Contrast.ratio(Theme.SAMPLE_WORLD, Contrast.over(Theme.PLAIN_BG, world)) >= 1.5);
		for (int c : new int[] {Theme.PLAIN_PRIMARY, Theme.PLAIN_SECONDARY, Theme.TEXT_PRIMARY, Theme.TEXT_SECONDARY}) {
			assertTrue(Contrast.ratio(c, world) >= 4.5, Integer.toHexString(c));
		}
		assertTrue(Contrast.ratio(Theme.DANGER, world) >= 3);
	}
}
