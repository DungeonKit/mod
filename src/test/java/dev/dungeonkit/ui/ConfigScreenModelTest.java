package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Action;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.BoardSample;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.SlotPreview;
import dev.dungeonkit.ui.config.SlotSample;
import dev.dungeonkit.ui.config.TextFit;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.List;
import java.util.TreeSet;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConfigScreenModelTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;

	enum Mode { COMPACT, FULL, MINIMAL }

	private static final FeatureSpec ALPHA = FeatureSpec.of("alpha", "Alpha timer", "Counts the alpha phase.",
			Category.RUN_INFO, true,
			OptionSpec.bool("showMs", "Show tenths", "Adds a tenth of a second.", false),
			OptionSpec.range("size", "Size", "How big it is.", 100, 50, 150, "%"),
			OptionSpec.choice("mode", "Layout", "Compact or full.", Mode.COMPACT),
			OptionSpec.colour("tint", "Colour", "Accent bar colour.", Theme.ACCENT));
	private static final FeatureSpec BETA = FeatureSpec.of("beta", "Beta alert", "Warns about lasers.", Category.BOSS,
			false);
	private static final FeatureSpec DEBUG = FeatureSpec.of("debug_logging", "Debug logging", "Raw lines to the log.",
			Category.GENERAL, false);

	private Config config;
	private FeatureSettings alpha;
	private FeatureSettings beta;
	private AtomicInteger saves;
	private ConfigScreenModel model;
	private Panel previewPanel;
	private HudElement.AltPreview altPreview;

	/** HUD element owned by "alpha", with a preview panel. */
	private final class AlphaElement implements HudElement {
		@Override
		public String id() {
			return "alpha";
		}

		@Override
		public String name() {
			return "Alpha timer";
		}

		@Override
		public HudPosition defaultPosition() {
			return HudPosition.of(HudAnchor.TOP_LEFT, 4, 4);
		}

		@Override
		public boolean enabled() {
			return alpha.enabled();
		}

		@Override
		public Panel preview() {
			return previewPanel.layout();
		}

		@Override
		public AltPreview altPreview() {
			return altPreview;
		}

		@Override
		public Panel live() {
			return null;
		}
	}

	@BeforeEach
	void setUp() {
		config = new Config();
		config.register(DEBUG);
		alpha = config.register(ALPHA);
		beta = config.register(BETA);
		saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
		previewPanel = new Panel(WIDTH).header("Alpha", "1:23", Theme.TEXT_SECONDARY);
		previewPanel.row("Phase", "Boss");
		model = new ConfigScreenModel(config, Map.of("alpha", new AlphaElement()), WIDTH, UiPrefs.fixed(true, false));
		model.layout(400, 1000);
	}

	private List<String> ids() {
		return model.cards().stream().map(Card::id).toList();
	}

	private Card card(String id) {
		model.layout(400, 1000);
		return model.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	/** As {@link #card} without laying out again. */
	private Card shown(String id) {
		return model.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	private OptionRow row(Card c, String key) {
		return c.rows().stream().filter(r -> r.spec().key().equals(key)).findFirst().orElseThrow();
	}

	private void clickHeader(String id) {
		Card c = card(id);
		model.press(c.box().x() + 2, c.headerY() + 1, false);
		model.layout(400, 1000);
	}

	private static double midX(Rect r) {
		return r.x() + r.w() / 2.0;
	}

	private static double midY(Rect r) {
		return r.y() + r.h() / 2.0;
	}

	// Filtering and categories

	@Test
	void allShowsGlobalsFirstThenFeaturesInCategoryOrder() {
		assertNull(model.category());
		assertEquals(List.of(ConfigScreenModel.GLOBAL_ID, "debug_logging", "alpha", "beta"), ids());
		assertNull(model.emptyMessage());
	}

	@Test
	void sidebarCountsCardsPerCategory() {
		var sidebar = model.sidebar();
		assertEquals(Category.values().length + 1, sidebar.size());
		assertEquals(ConfigScreenModel.ALL, sidebar.get(0).label());
		assertEquals(4, sidebar.get(0).count());
		assertEquals(2, sidebar.get(1).count()); // General: globals + debug
		assertEquals("Run info", sidebar.get(2).label());
		assertEquals(1, sidebar.get(2).count());
		assertEquals(0, sidebar.get(3).count()); // Puzzles
	}

	@Test
	void clickingASidebarEntrySelectsItsCategory() {
		var boss = model.sidebar().get(1 + Category.BOSS.ordinal());
		model.press(midX(boss.rect()), midY(boss.rect()), false);
		model.layout(400, 1000);
		assertEquals(Category.BOSS, model.category());
		assertEquals(List.of("beta"), ids());
		assertTrue(model.isSelected(boss));
		assertFalse(model.isSelected(model.sidebar().get(0)));

		model.selectCategory(Category.GENERAL);
		model.layout(400, 1000);
		assertEquals(List.of(ConfigScreenModel.GLOBAL_ID, "debug_logging"), ids());
	}

	@Test
	void emptyCategorySaysSo() {
		model.selectCategory(Category.PUZZLES);
		model.layout(400, 1000);
		assertTrue(model.cards().isEmpty());
		assertEquals("Nothing in Puzzles yet", model.emptyMessage());
		assertEquals(0, model.contentHeight());
		assertEquals(0, model.maxScroll());
	}

	@Test
	void searchMatchesNameDescriptionCategoryAndOptionsCaseInsensitive() {
		model.selectCategory(Category.BOSS);
		for (char ch : "ALPHA".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertEquals(List.of("alpha"), ids(), "search ignores the selected category");

		model.clearSearch();
		for (char ch : "lasers".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertEquals(List.of("beta"), ids(), "description");

		model.clearSearch();
		for (char ch : "tenths".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertEquals(List.of("alpha"), ids(), "option name");

		model.clearSearch();
		for (char ch : "colourblind".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertEquals(List.of(ConfigScreenModel.GLOBAL_ID), ids(), "global option");

		model.clearSearch();
		for (char ch : "boss".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertEquals(List.of("beta"), ids(), "category label");
	}

	@Test
	void whileSearchingNoSidebarEntryIsSelectedAndSelectingClearsTheSearch() {
		model.type('x');
		for (var e : model.sidebar()) assertFalse(model.isSelected(e));
		model.selectCategory(Category.RUN_INFO);
		assertEquals("", model.query());
		assertFalse(model.searching());
	}

	@Test
	void noMatchShowsTheQuery() {
		for (char ch : "zzz ".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		assertTrue(model.cards().isEmpty());
		assertEquals("No settings match \"zzz\"", model.emptyMessage());
	}

	@Test
	void typingRejectsControlCharsLeadingSpaceAndOverlongQueries() {
		assertFalse(model.type('\n'));
		assertFalse(model.type(' '));
		assertEquals("", model.query());
		for (int i = 0; i < ConfigScreenModel.MAX_QUERY; i++) assertTrue(model.type('a'));
		assertFalse(model.type('a'));
		assertEquals(ConfigScreenModel.MAX_QUERY, model.query().length());
	}

	@Test
	void backspaceDeletesACharacterOrAWord() {
		assertFalse(model.backspace(false));
		for (char ch : "run time".toCharArray()) model.type(ch);
		assertTrue(model.backspace(false));
		assertEquals("run tim", model.query());
		assertTrue(model.backspace(true));
		assertEquals("run ", model.query());
		assertTrue(model.backspace(true));
		assertEquals("", model.query());
		assertFalse(model.clearSearch(), "Escape with an empty box falls through to closing");
	}

	@Test
	void backspaceRemovesAWholeSurrogatePair() {
		model.type(0x1F600);
		assertEquals(2, model.query().length());
		model.backspace(false);
		assertEquals("", model.query());
	}

	@Test
	void clearButtonOnlyHitsWhileSearching() {
		Rect clear = model.searchClear();
		assertEquals(Kind.SEARCH, model.hit(midX(clear), midY(clear)).kind());
		model.type('a');
		model.layout(400, 1000);
		assertEquals(Kind.SEARCH_CLEAR, model.hit(midX(clear), midY(clear)).kind());
		model.press(midX(clear), midY(clear), false);
		assertEquals("", model.query());
	}

	// Expand / collapse

	@Test
	void globalsStartExpandedFeaturesCollapsed() {
		assertTrue(card(ConfigScreenModel.GLOBAL_ID).expanded());
		assertFalse(card("alpha").expanded());
		assertNull(card("alpha").preview());
		assertNull(card("alpha").reset());
	}

	@Test
	void clickingTheHeaderExpandsAndCollapses() {
		int collapsed = card("alpha").box().h();
		clickHeader("alpha");
		Card c = card("alpha");
		assertTrue(c.expanded());
		assertTrue(c.box().h() > collapsed);
		assertEquals(4, c.rows().size());
		for (OptionRow r : c.rows()) {
			assertTrue(r.control().y() >= c.box().y() && r.control().bottom() <= c.box().bottom());
			assertEquals(c.box().right() - Theme.PAD_X, r.reset().right(), "reset column at the right edge");
		}
		assertNotNull(c.preview());
		assertNotNull(c.moveHud());
		assertNotNull(c.reset());
		assertEquals(Kind.OPTION, model.hit(midX(row(c, "showMs").control()), midY(row(c, "showMs").control())).kind());

		clickHeader("alpha");
		assertFalse(card("alpha").expanded());
		assertEquals(collapsed, card("alpha").box().h());
	}

	@Test
	void collapsedCardsDontReactToOptionPositions() {
		clickHeader("alpha");
		Rect ctl = row(card("alpha"), "showMs").control();
		clickHeader("alpha");
		model.press(midX(ctl), midY(ctl), false);
		assertFalse(alpha.options().bool("showMs"));
	}

	@Test
	void cardsStackWithASectionGapAndBetaFollowsAnExpandedAlpha() {
		Card a = card("alpha");
		Card b = card("beta");
		assertEquals(a.box().bottom() + Theme.SECTION_GAP, b.box().y());
		clickHeader("alpha");
		assertEquals(card("alpha").box().bottom() + Theme.SECTION_GAP, card("beta").box().y());
	}

	// Toggles and options

	@Test
	void switchTogglesTheFeatureAndSavesOnce() {
		Card c = card("beta");
		Rect sw = c.toggle();
		assertNotNull(sw);
		assertEquals(Kind.TOGGLE, model.hit(midX(sw), midY(sw)).kind());
		assertEquals(0f, c.switchPosition(0));
		model.press(midX(sw), midY(sw), false);
		assertTrue(beta.enabled());
		assertEquals(1, saves.get());
		assertEquals(1f, c.switchPosition(0), "reduce motion: instant");
	}

	@Test
	void switchAnimatesWithFrameTimeWhenMotionIsOn() {
		ConfigScreenModel animated = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(false, false));
		animated.layout(400, 1000);
		Card c = animated.cards().stream().filter(x -> x.id().equals("beta")).findFirst().orElseThrow();
		assertEquals(0f, c.switchPosition(1000));
		beta.setEnabled(true);
		assertEquals(0f, c.switchPosition(1000));
		float mid = c.switchPosition(1000 + Theme.MOTION_MOVE_MS / 2);
		assertTrue(mid > 0f && mid < 1f, "eases between");
		assertEquals(1f, c.switchPosition(1000 + Theme.MOTION_MOVE_MS));
	}

	@Test
	void globalCardHasNoSwitch() {
		Card g = card(ConfigScreenModel.GLOBAL_ID);
		assertNull(g.toggle());
		assertNull(g.feature());
		assertNull(g.moveHud());
		assertEquals(7, g.rows().size());
		assertEquals(Config.THEME, g.rows().getLast().spec().key(), "the samples last: General's switches above the fold");
		assertEquals(Config.PANEL_BACKGROUND, g.rows().getFirst().spec().key());
	}

	@Test
	void boolOptionFlipsAndResetGlyphAppearsOnlyWhenChanged() {
		clickHeader("alpha");
		OptionRow r = row(card("alpha"), "showMs");
		assertEquals(Kind.CARD, model.hit(midX(r.reset()), midY(r.reset())).kind(), "default: no reset");
		model.press(midX(r.control()), midY(r.control()), false);
		assertTrue(alpha.options().bool("showMs"));
		assertEquals(Kind.OPTION_RESET, model.hit(midX(r.reset()), midY(r.reset())).kind());
		model.press(midX(r.reset()), midY(r.reset()), false);
		assertFalse(alpha.options().bool("showMs"));
		assertEquals(2, saves.get());
	}

	@Test
	void sliderDragSetsClampedValuesAndSavesOnceOnRelease() {
		clickHeader("alpha");
		OptionRow r = row(card("alpha"), "size");
		Rect t = r.track();
		assertNotNull(t);
		model.press(t.x(), midY(t), false);
		assertSame(r, model.sliding());
		assertEquals(50, alpha.options().integer("size"));
		model.drag(t.right() - 1);
		assertEquals(150, alpha.options().integer("size"));
		model.drag(t.right() + 500);
		assertEquals(150, alpha.options().integer("size"), "clamped past the end");
		model.drag(t.x() - 500);
		assertEquals(50, alpha.options().integer("size"), "clamped before the start");
		model.drag(t.x() + (t.w() - 1) / 2.0);
		assertEquals(100, alpha.options().integer("size"));
		assertEquals(0, saves.get(), "nothing written while dragging");
		model.drag(t.x());
		model.release();
		assertNull(model.sliding());
		assertEquals(1, saves.get(), "one save on release");
		model.release();
		assertEquals(1, saves.get());
	}

	/** The number beside a slider is not its right end: a click on "70%" may not turn the volume up to 100%. */
	@Test
	void aClickOnASlidersNumberChangesNothing() {
		clickHeader("alpha");
		OptionRow r = row(card("alpha"), "size");
		alpha.options().set("size", 60);
		model.layout(400, 1000);
		int before = saves.get();
		for (int x = r.control().right() - ConfigLayout.VALUE_WIDTH; x < r.control().right(); x++) {
			assertEquals(Kind.OPTION, model.hit(x, midY(r.control())).kind(), "it still has the option's tooltip");
			model.press(x, midY(r.control()), false);
			assertNull(model.sliding());
			model.release();
		}
		assertEquals(60, alpha.options().integer("size"));
		assertEquals(before, saves.get());
		model.press(r.track().right() + 1, midY(r.control()), false); // half of the knob stands out here
		assertEquals(150, alpha.options().integer("size"));
		model.release();
	}

	/** A resource pack the server sends, or F3+T, changes the font while the screen is open. */
	@Test
	void aNewFontIsLaidOutAtOnce() {
		int[] letter = {6};
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * letter[0], UiPrefs.fixed(true, false));
		model.type('a');
		model.layout(400, 1000);
		assertEquals(6, model.searchCaretX());
		Rect done = model.doneButton();
		letter[0] = 9;
		FontVersion.changed();
		model.layout(400, 1000);
		assertEquals(done.w() + 4 * 3, model.doneButton().w());
		assertEquals(9, model.searchCaretX());
		Rect same = model.doneButton();
		model.layout(400, 1000);
		assertSame(same, model.doneButton(), "once per font, not per frame");
	}

	@Test
	void closingMidDragStillSaves() {
		clickHeader("alpha");
		Rect t = row(card("alpha"), "size").track();
		model.press(t.right() - 1, midY(t), false);
		model.close();
		assertEquals(150, alpha.options().integer("size"));
		assertEquals(1, saves.get());
		assertFalse(config.inBatch());
	}

	@Test
	void sliderPressThatChangesNothingDoesNotSave() {
		clickHeader("alpha");
		Rect t = row(card("alpha"), "size").track();
		model.press(t.x() + (t.w() - 1) / 2.0, midY(t), false); // 100 = default
		model.release();
		assertEquals(0, saves.get());
	}

	@Test
	void sliderValueMapsTrackEndsToMinAndMaxAndRounds() {
		OptionSpec.IntOption spec = OptionSpec.range("k", "K", "d", 0, 0, 10);
		Rect track = new Rect(100, 0, 41, 12);
		assertEquals(0, ConfigScreenModel.sliderValue(spec, track, 100));
		assertEquals(10, ConfigScreenModel.sliderValue(spec, track, 140));
		assertEquals(5, ConfigScreenModel.sliderValue(spec, track, 120));
		assertEquals(1, ConfigScreenModel.sliderValue(spec, track, 102));
		assertEquals(0, ConfigScreenModel.sliderValue(spec, track, 101.9));
		assertEquals(0.5f, ConfigScreenModel.sliderFraction(spec, 5));
		assertEquals(1f, ConfigScreenModel.sliderFraction(OptionSpec.range("z", "Z", "d", 3, 3, 3), 3));
	}

	@Test
	void enumCyclesForwardOnClickAndBackOnRightClickWrapping() {
		clickHeader("alpha");
		Rect ctl = row(card("alpha"), "mode").control();
		model.press(midX(ctl), midY(ctl), false);
		assertEquals(Mode.FULL, alpha.options().choice("mode", Mode.class));
		model.press(midX(ctl), midY(ctl), false);
		model.press(midX(ctl), midY(ctl), false);
		assertEquals(Mode.COMPACT, alpha.options().choice("mode", Mode.class), "wraps");
		model.press(midX(ctl), midY(ctl), true);
		assertEquals(Mode.MINIMAL, alpha.options().choice("mode", Mode.class), "right click goes back and wraps");
	}

	@Test
	void colourCyclesThroughThePaletteFromACustomValue() {
		clickHeader("alpha");
		Rect ctl = row(card("alpha"), "tint").control();
		model.press(midX(ctl), midY(ctl), false);
		assertEquals(ConfigScreenModel.PALETTE.get(1), alpha.options().integer("tint"));
		alpha.options().set("tint", 0xFF123456);
		model.press(midX(ctl), midY(ctl), false);
		assertEquals(ConfigScreenModel.PALETTE.get(0), alpha.options().integer("tint"));
		alpha.options().set("tint", 0xFF123456);
		model.press(midX(ctl), midY(ctl), true);
		assertEquals(ConfigScreenModel.PALETTE.getLast(), alpha.options().integer("tint"));
	}

	@Test
	void rightClickDoesNothingOutsideCyclingOptions() {
		Card c = card("beta");
		assertEquals(Action.NONE, model.press(midX(c.toggle()), midY(c.toggle()), true));
		assertFalse(beta.enabled());
		clickHeader("alpha");
		Rect ctl = row(card("alpha"), "showMs").control();
		model.press(midX(ctl), midY(ctl), true);
		assertFalse(alpha.options().bool("showMs"));
	}

	@Test
	void valueTextIsCachedUntilTheValueChanges() {
		clickHeader("alpha");
		Card c = card("alpha");
		OptionRow r = row(c, "size");
		String first = r.valueText();
		assertEquals("100", first);
		assertSame(first, r.valueText());
		alpha.options().set("size", 75);
		assertEquals("75", r.valueText());
		assertEquals("%", r.spec().unit());
	}

	// Reset

	@Test
	void featureResetIsInertAtDefaultsAndResetsEverythingWithOneSave() {
		clickHeader("alpha");
		Card c = card("alpha");
		assertTrue(model.isDefault(c));
		assertEquals(Kind.CARD, model.hit(midX(c.reset()), midY(c.reset())).kind());

		config.beginBatch();
		alpha.setEnabled(false);
		alpha.options().set("size", 60);
		alpha.options().set("mode", Mode.FULL);
		config.endBatch();
		saves.set(0);
		assertFalse(model.isDefault(c));
		assertEquals(Kind.FEATURE_RESET, model.hit(midX(c.reset()), midY(c.reset())).kind());
		model.press(midX(c.reset()), midY(c.reset()), false);
		assertTrue(alpha.enabled());
		assertEquals(100, alpha.options().integer("size"));
		assertEquals(Mode.COMPACT, alpha.options().choice("mode", Mode.class));
		assertEquals(1, saves.get());
	}

	@Test
	void globalCardResetPutsGlobalOptionsBack() {
		config.global().set(Config.HUD_SCALE, 150);
		config.global().set(Config.REDUCE_MOTION, true);
		Card g = card(ConfigScreenModel.GLOBAL_ID);
		saves.set(0);
		model.press(midX(g.reset()), midY(g.reset()), false);
		assertEquals(100, config.global().integer(Config.HUD_SCALE));
		assertFalse(config.global().bool(Config.REDUCE_MOTION));
		assertEquals(1, saves.get());
		assertTrue(model.isDefault(g));
	}

	// HUD scale

	private OptionRow hudScale(int guiScale) {
		model.guiScale(guiScale);
		model.layout(640, 1000); // the General card is tall
		return row(model.cards().stream().filter(c -> c.id().equals(ConfigScreenModel.GLOBAL_ID)).findFirst().orElseThrow(), Config.HUD_SCALE);
	}

	@Test
	void theHudScaleSliderStopsOnlyWhereTheHudIsSharp() {
		for (int gui = 1; gui <= 4; gui++) {
			Rect t = hudScale(gui).track();
			Set<Integer> seen = new TreeSet<>();
			model.press(t.x(), midY(t), false);
			for (int x = t.x(); x <= t.right(); x++) {
				model.drag(x);
				seen.add(config.global().integer(Config.HUD_SCALE));
			}
			model.release();
			assertEquals(HudScale.sharpPercents(gui), List.copyOf(seen), "GUI scale " + gui);
		}
	}

	@Test
	void theArrowsGoFromOneSharpHudScaleToTheNext() {
		OptionRow r = hudScale(4);
		config.global().set(Config.HUD_SCALE, 70);
		model.layout(640, 1000);
		for (int i = 0; i < 100 && model.focus().row() != r; i++) model.focusNext(1);
		assertSame(r, model.focus().row());
		assertEquals(70, config.global().integer(Config.HUD_SCALE), "looking at it changes nothing");
		model.adjust(1, false);
		assertEquals(75, config.global().integer(Config.HUD_SCALE));
		model.adjust(1, true);
		assertEquals(100, config.global().integer(Config.HUD_SCALE));
		model.guiScale(3);
		model.adjust(-1, false);
		assertEquals(67, config.global().integer(Config.HUD_SCALE), "the window's GUI scale as it is now");
		model.keyReleased();
	}

	@Test
	void theHudScaleTooltipNamesTheSharpSizes() {
		OptionRow r = hudScale(4);
		double x = midX(r.control()), y = midY(r.control());
		assertEquals("Makes DungeonKit's panels bigger or smaller than the game's GUI scale, in percent. Drag to set. "
				+ "Sharp at GUI scale 4: 50, 75, 100, 125, 150, 175, 200%.", String.join(" ", model.tooltip(x, y)));
		config.global().set(Config.HUD_SCALE, 70);
		assertTrue(String.join(" ", model.tooltip(x, y)).endsWith("200%. 70% is blurry."));
		config.global().set(Config.HUD_SCALE, 75);
		hudScale(2);
		assertTrue(String.join(" ", model.tooltip(x, y)).endsWith("Sharp at GUI scale 2: 50, 100, 150, 200%. 75% is blurry."),
				"another GUI scale under a mouse at rest");
		hudScale(6);
		assertTrue(String.join(" ", model.tooltip(x, y)).contains("GUI scale 6: 50, 67, 83, ..., 200%."), "not a list of ten");
	}

	// Scrolling

	@Test
	void scrollIsClampedToTheContent() {
		clickHeader("alpha");
		model.layout(400, 120);
		int max = model.maxScroll();
		assertTrue(max > 0, "content taller than a short window");
		assertFalse(model.scrollBy(1), "already at the top");
		assertTrue(model.scrollBy(-1000));
		assertEquals(max, model.scroll());
		assertFalse(model.scrollBy(-1));
		model.layout(400, 120);
		Card last = model.cards().getLast();
		assertEquals(model.list().bottom(), last.box().bottom(), "last card ends at the list bottom");
		assertTrue(model.scrollBy(1));
		assertEquals(max - ConfigScreenModel.SCROLL_STEP, model.scroll());
	}

	@Test
	void scrollResetsOnFilterChangeAndReclampsWhenTheWindowGrows() {
		clickHeader("alpha");
		model.layout(400, 120);
		model.scrollBy(-1000);
		model.layout(400, 120);
		model.layout(400, 2000);
		assertEquals(0, model.scroll(), "everything fits: clamped back to 0");

		model.layout(400, 120);
		model.scrollBy(-1000);
		model.type('a');
		assertEquals(0, model.scroll());
	}

	@Test
	void aResizeKeepsTheCardAtTheTopOfTheListInPlace() {
		// General's theme samples take more rows in a narrower window: every card below it moves down.
		model.layout(400, 140);
		int by = shown("debug_logging").box().y() - model.list().y() - 7;
		assertTrue(model.scrollBy(-by / (double) ConfigScreenModel.SCROLL_STEP));
		model.layout(400, 140);
		assertEquals(model.list().y() + 7, shown("debug_logging").box().y());

		model.layout(300, 140);
		assertEquals(model.list().y() + 7, shown("debug_logging").box().y(), "Debug logging stays where it was in the list");
		model.layout(400, 140);
		assertEquals(model.list().y() + 7, shown("debug_logging").box().y(), "and back");
	}

	@Test
	void aResizeAtTheTopStaysAtTheTop() {
		model.layout(400, 140);
		model.layout(300, 140);
		assertEquals(0, model.scroll());
	}

	@Test
	void aResizeWithATallCardAcrossTheListTopKeepsItsHiddenPart() {
		clickHeader("alpha");
		model.layout(400, 140);
		int by = shown("alpha").box().y() - model.list().y() + 10;
		model.scrollBy(-by / (double) ConfigScreenModel.SCROLL_STEP);
		model.layout(400, 140);
		Card open = shown("alpha");
		assertEquals(model.list().y() - 10, open.box().y());
		assertTrue(open.box().bottom() > model.list().bottom(), "no other card's top is in sight");
		model.layout(300, 140);
		assertEquals(model.list().y() - 10, open.box().y(), "the part above the list is as tall as before");
	}

	@Test
	void cardsScrolledOutOfTheListAreNotHit() {
		clickHeader("alpha");
		model.layout(400, 120);
		model.scrollBy(-1000);
		model.layout(400, 120);
		Card first = model.cards().getFirst();
		assertTrue(first.box().y() < model.list().y());
		Rect s = model.search();
		assertEquals(Kind.SEARCH, model.hit(midX(s), midY(s)).kind());
		assertEquals(Kind.NONE, model.hit(model.list().x() + 1, model.list().y() - 1).kind());
	}

	// Buttons, preview, layout

	@Test
	void moveHudAndEditHudOpenTheEditorDoneCloses() {
		clickHeader("alpha");
		Card c = card("alpha");
		assertEquals(Action.OPEN_HUD_EDITOR, model.press(midX(c.moveHud()), midY(c.moveHud()), false));
		Rect edit = model.editHudButton();
		assertEquals(Action.OPEN_HUD_EDITOR, model.press(midX(edit), midY(edit), false));
		Rect done = model.doneButton();
		assertEquals(Action.CLOSE, model.press(midX(done), midY(done), false));
		assertNull(card("beta").element());
		clickHeader("beta");
		assertNull(card("beta").moveHud(), "no HUD element, no HUD editor button");
		assertNull(card("beta").preview());
	}

	@Test
	void previewKeepsScaleOneWhenItFitsAndShrinksWhenItDoesnt() {
		clickHeader("alpha");
		Card c = card("alpha");
		assertEquals(1f, c.previewScale());
		assertEquals(previewPanel.width(), c.preview().w());

		previewPanel.row("A very long label that will not fit", "and an even longer value here");
		model.toggleExpanded("alpha");
		model.toggleExpanded("alpha");
		c = card("alpha");
		assertTrue(c.previewScale() < 1f);
		assertTrue(c.preview().right() <= c.box().right() - Theme.PAD_X);
	}

	@Test
	void aSecondFormOfTheElementGoesBelowTheFirstWithItsCaption() {
		clickHeader("alpha");
		assertNull(card("alpha").altPreview());
		int without = card("alpha").box().h();

		Panel second = new Panel(WIDTH).header("Alpha", null, 0);
		second.row("Phase", "Boss");
		altPreview = new HudElement.AltPreview(dev.dungeonkit.ui.hud.HudScene.AFTER_RUN, second.layout());
		model.toggleExpanded("alpha");
		model.toggleExpanded("alpha");
		Card c = card("alpha");
		assertEquals("After a run", c.altCaption());
		assertEquals(c.preview().bottom() + Theme.SECTION_GAP, c.altCaptionY());
		assertEquals(c.altCaptionY() + Theme.LINE_HEIGHT + Theme.ROW_GAP, c.altPreview().y());
		assertEquals(second.width(), c.altPreview().w());
		assertEquals(1f, c.altPreviewScale());
		assertTrue(c.altPreview().bottom() <= c.moveHud().y() - Theme.SECTION_GAP);
		assertEquals(without + Theme.SECTION_GAP + Theme.LINE_HEIGHT + Theme.ROW_GAP + second.height(), c.box().h());

		second.row("A very long label that will not fit", "and an even longer value here");
		second.layout();
		model.toggleExpanded("alpha");
		model.toggleExpanded("alpha");
		c = card("alpha");
		assertTrue(c.altPreviewScale() < 1f);
		assertTrue(c.altPreview().right() <= c.box().right() - Theme.PAD_X);
	}

	@Test
	void windowIsCentredAndCappedAndTinyScreensDontBreak() {
		model.layout(1000, 500);
		Rect w = model.window();
		assertEquals(ConfigLayout.MAX_WIDTH, w.w());
		assertEquals((1000 - ConfigLayout.MAX_WIDTH) / 2, w.x());
		assertEquals(ConfigLayout.MARGIN, w.y());
		assertTrue(model.list().x() > w.x() + ConfigLayout.SIDEBAR_WIDTH);
		assertTrue(model.doneButton().right() <= w.right());
		model.layout(0, 0);
		model.layout(60, 40);
		model.press(10, 10, false);
		assertEquals(Kind.NONE, model.hit(-5, -5).kind());
	}

	@Test
	void longTitlesAreEllipsizedBeforeTheSwitch() {
		model.layout(200, 300);
		for (Card c : model.cards()) {
			int titleEnd = c.titleX() + WIDTH.applyAsInt(c.shownTitle());
			if (c.toggle() != null) assertTrue(titleEnd <= c.toggle().x(), c.id());
		}
	}

	// Tooltips

	@Test
	void tooltipsExplainEachControl() {
		clickHeader("alpha");
		Card c = card("alpha");
		OptionRow size = row(c, "size");
		String tip = String.join(" ", model.tooltip(midX(size.control()), midY(size.control())));
		assertTrue(tip.startsWith("How big it is."), tip);
		assertTrue(tip.contains("50%–150%"), tip);
		alpha.options().set("size", 60);
		tip = String.join(" ", model.tooltip(midX(size.reset()), midY(size.reset())));
		assertEquals("Reset to default (100%)", tip);
		tip = String.join(" ", model.tooltip(midX(c.toggle()), midY(c.toggle())));
		assertEquals("Alpha timer is on. Click to turn it off.", tip);
		alpha.setEnabled(false);
		tip = String.join(" ", model.tooltip(midX(c.toggle()), midY(c.toggle())));
		assertEquals("Alpha timer is off. Click to turn it on.", tip, "state-dependent text refreshes");
		assertTrue(model.tooltip(-50, -50).isEmpty());
		for (String line : model.tooltip(midX(size.control()), midY(size.control()))) {
			assertTrue(WIDTH.applyAsInt(line) <= ConfigScreenModel.TOOLTIP_WIDTH, line);
		}
	}

	@Test
	void everySidebarEntryAndButtonHasATooltip() {
		for (var e : model.sidebar()) assertFalse(model.tooltip(midX(e.rect()), midY(e.rect())).isEmpty(), e.label());
		Rect done = model.doneButton();
		assertFalse(model.tooltip(midX(done), midY(done)).isEmpty());
		Rect search = model.search();
		assertFalse(model.tooltip(midX(search), midY(search)).isEmpty());
	}

	@Test
	void searchCursorEditsInTheMiddleAndFiltersAtOnce() {
		for (char ch : "alha".toCharArray()) model.type(ch);
		assertFalse(model.moveCursor(1, false), "already at the end");
		assertTrue(model.moveCursor(-1, false));
		assertTrue(model.moveCursor(-1, false));
		assertEquals(2, model.searchCursor());
		assertEquals(12, model.searchCaretX(), "two 6px characters before the cursor");
		model.type('p');
		assertEquals("alpha", model.query());
		assertEquals(18, model.searchCaretX(), "caret follows the cursor");
		model.layout(400, 1000);
		assertEquals(List.of("alpha"), ids());
		assertTrue(model.moveCursor(Integer.MIN_VALUE, false));
		assertEquals(0, model.searchCaretX());
		assertTrue(model.deleteForward(true));
		assertEquals("", model.query());
		assertFalse(model.moveCursor(-1, false), "empty box: arrows fall through");
		assertFalse(model.moveCursor(Integer.MAX_VALUE, false));
	}

	@Test
	void pasteFiltersAndScrollsToTop() {
		assertTrue(model.paste("lasers\n"));
		assertEquals("lasers", model.query());
		model.layout(400, 1000);
		assertEquals(List.of("beta"), ids());
	}

	@Test
	void hitIsCachedForTheSamePointUntilSomethingChanges() {
		clickHeader("alpha");
		Card c = card("alpha");
		OptionRow size = row(c, "size");
		double x = midX(size.reset()), y = midY(size.reset());
		var first = model.hit(x, y);
		assertSame(first, model.hit(x, y), "same point, nothing changed: no new Hit");
		assertEquals(Kind.CARD, first.kind());
		alpha.options().set("size", 60);
		assertEquals(Kind.OPTION_RESET, model.hit(x, y).kind(), "a config change invalidates the cache");
		assertEquals(Kind.NONE, model.hit(-5, -5).kind(), "a new point is tested afresh");
	}

	@Test
	void sliderDragInvalidatesTheHitCacheEvenInsideABatch() {
		clickHeader("alpha");
		Card c = card("alpha");
		OptionRow size = row(c, "size");
		double rx = midX(size.reset()), ry = midY(size.reset());
		assertEquals(Kind.CARD, model.hit(rx, ry).kind());
		Rect t = size.track();
		model.press(t.x(), midY(t), false);
		model.drag(t.x());
		assertTrue(config.inBatch(), "no listener fires mid-drag");
		assertEquals(Kind.OPTION_RESET, model.hit(rx, ry).kind());
		model.release();
	}

	@Test
	void tooltipIsReusedWhileNothingChangesAndRebuiltWhenStateDoes() {
		Card c = card("alpha");
		double x = midX(c.toggle()), y = midY(c.toggle());
		List<String> first = model.tooltip(x, y);
		assertSame(first, model.tooltip(x, y), "hovering still: no rebuild");
		model.press(x, y, false);
		assertEquals("Alpha timer is off. Click to turn it on.", String.join(" ", model.tooltip(x, y)));
	}

	@Test
	void emptyMessageIsBuiltOncePerQuery() {
		for (char ch : "zzz".toCharArray()) model.type(ch);
		model.layout(400, 1000);
		String msg = model.emptyMessage();
		model.layout(400, 1000);
		assertSame(msg, model.emptyMessage());
		model.type('q');
		model.layout(400, 1000);
		assertEquals("No settings match \"zzzq\"", model.emptyMessage());
	}

	@Test
	void boolOptionSwitchSitsAtTheRightOfItsControl() {
		clickHeader("alpha");
		Card c = card("alpha");
		OptionRow show = row(c, "showMs");
		Rect sw = show.switchRect();
		assertEquals(show.control().right(), sw.right());
		assertEquals(ConfigLayout.SWITCH_W, sw.w());
		assertTrue(sw.y() >= show.y() && sw.bottom() <= show.y() + ConfigLayout.OPTION_HEIGHT);
		assertNull(row(c, "size").switchRect(), "only on/off options have a switch");
	}

	@Test
	void cardHoverOutlineEasesInAndOut() {
		ConfigScreenModel animated = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(false, false));
		animated.layout(400, 1000);
		Card c = animated.cards().get(0);
		var on = animated.hit(c.box().x() + 1, c.box().bottom() - 1);
		assertSame(c, on.card());
		assertEquals(0f, c.hover(false, 0));
		assertEquals(0f, c.hover(true, 1000), 1e-6, "target set at 1000");
		float mid = c.hover(true, 1000 + Theme.MOTION_ENTER_MS / 2);
		assertTrue(mid > 0f && mid < 1f, "part way: " + mid);
		assertEquals(1f, c.hover(true, 1000 + Theme.MOTION_ENTER_MS));
		assertEquals(1f, c.hover(false, 2000), "mouse left at 2000");
		float out = c.hover(false, 2000 + Theme.MOTION_ENTER_MS / 2);
		assertTrue(out > 0f && out < 1f, "fades back out: " + out);
		Card other = animated.cards().get(1);
		assertEquals(0f, other.hover(false, 3000), "only the hovered card");
	}

	@Test
	void drawListsAreTheSameViewEveryFrame() {
		assertSame(model.cards(), model.cards());
		assertSame(model.sidebar(), model.sidebar());
		Card c = card("alpha");
		assertSame(c.rows(), c.rows());
	}

	@Test
	void cardHoverIsInstantWithReduceMotion() {
		Card c = card("alpha");
		assertEquals(1f, c.hover(true, 0));
		assertEquals(0f, c.hover(false, 1));
	}

	// Cryptlight: header, sidebar, cards (docs/DESIGN.md "Identity")

	/** GUI scale 4 on 1080p, the smallest window Minecraft lays out for, and a big one. */
	private static final int[][] SCREENS = {{480, 270}, {320, 240}, {960, 540}};

	@Test
	void theHeaderHoldsTheWordmarkAndTheSearchBoxSideBySide() {
		for (int[] s : SCREENS) {
			model.layout(s[0], s[1]);
			Rect w = model.window(), search = model.search();
			String where = s[0] + "x" + s[1];
			assertTrue(model.brandRight() + Theme.SECTION_GAP <= search.x(), where);
			assertTrue(search.right() <= w.right() - Theme.PAD_X, where);
			int kit = model.brandRight() - w.x() - WIDTH.applyAsInt(Brand.KIT) * 2;
			assertTrue(kit * 8 >= w.w(), where + ": accent is not for the light's first step (ThemeTest)");
			assertTrue(search.bottom() < model.seamY(), where);
			int placeholder = ConfigLayout.SEARCH_TEXT_X + WIDTH.applyAsInt(ConfigScreenModel.SEARCH_PLACEHOLDER);
			assertTrue(placeholder <= search.w(), where + ": placeholder fits beside its icon");
			assertTrue(model.list().y() > model.seamY(), where);
			assertTrue(model.list().bottom() <= model.footerSeamY(), where);
			assertTrue(model.footerSeamY() < model.doneButton().y(), where);
		}
	}

	@Test
	void aNarrowWindowTakesItsRoomFromTheSearchBoxNotFromTheWordmark() {
		model.layout(260, 240);
		assertTrue(model.search().w() > 0 && model.search().w() < ConfigLayout.SEARCH_WIDTH);
		assertTrue(model.brandRight() + Theme.SECTION_GAP <= model.search().x());
	}

	@Test
	void aLongDescriptionWrapsBesideTheSigilNotUnderTheCardsEdge() {
		config.register(FeatureSpec.of("long", "Long", "word ".repeat(40).strip(), Category.HUD, true));
		model = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(true, false));
		for (int w = 320; w < 340; w++) { // some width ends a line near the edge
			model.layout(w, 600);
			Card c = cardIn(model, "long");
			assertTrue(c.descLines().size() > 1);
			for (String line : c.descLines()) {
				assertTrue(c.titleX() + WIDTH.applyAsInt(line) <= c.box().right() - Theme.PAD_X, w + ": " + line);
			}
		}
	}

	@Test
	void everySidebarEntryFitsWithItsSigilAndName() {
		for (int[] s : SCREENS) {
			model.layout(s[0], s[1]);
			int edge = model.window().x() + ConfigLayout.SIDEBAR_WIDTH;
			int bottom = model.seamY();
			for (var e : model.sidebar()) {
				Rect r = e.rect();
				assertTrue(r.y() > bottom, e.label());
				assertTrue(r.h() >= Theme.SIGIL, e.label());
				assertTrue(r.x() + ConfigLayout.ENTRY_TEXT_X + WIDTH.applyAsInt(e.label()) <= edge, e.label());
				bottom = r.bottom();
			}
			assertTrue(bottom <= model.footerSeamY(), s[0] + "x" + s[1]);
		}
	}

	@Test
	void everySidebarEntryHasASigilOfItsOwn() {
		var seen = new java.util.HashSet<Sigil>();
		for (var e : model.sidebar()) assertTrue(seen.add(e.sigil()), e.label());
		assertEquals(Sigil.MARK, model.sidebar().get(0).sigil());
		assertEquals(Sigil.BOSS, model.sidebar().get(1 + Category.BOSS.ordinal()).sigil());
	}

	/** No filler line under the global card's title. */
	@Test
	void theGlobalCardHasNoDescriptionLine() {
		Card c = card(ConfigScreenModel.GLOBAL_ID);
		assertTrue(c.descLines().isEmpty());
		Card beta = card("beta");
		assertEquals(beta.headerBottom() - beta.box().y() - Theme.LINE_HEIGHT, c.headerBottom() - c.box().y(),
				"its top is one line shorter than a card with a one-line description");
	}

	@Test
	void theLightSlidesToTheChosenCategory() {
		var clock = new java.util.concurrent.atomic.AtomicLong(1_000);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(false, false));
		int all = m.sidebar().get(0).rect().y();
		var boss = m.sidebar().get(1 + Category.BOSS.ordinal());
		assertEquals(all, m.highlightY(1_000));
		m.press(midX(boss.rect()), midY(boss.rect()), false);
		assertTrue(m.isSelected(boss), "the choice itself is instant");
		assertEquals(all, m.highlightY(1_000));
		int mid = m.highlightY(1_000 + Theme.MOTION_MOVE_MS / 4);
		assertTrue(mid > all && mid < boss.rect().y(), "on its way: " + mid);
		assertEquals(boss.rect().y(), m.highlightY(1_000 + Theme.MOTION_MOVE_MS));
	}

	@Test
	void noLightInTheSidebarWhileSearchingAndNoSlideOutOfASearch() {
		var clock = new java.util.concurrent.atomic.AtomicLong(1_000);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(false, false));
		assertTrue(m.highlightShown());
		m.type('a');
		assertFalse(m.highlightShown());
		m.selectCategory(Category.HUD);
		assertTrue(m.highlightShown());
		assertEquals(m.sidebar().get(1 + Category.HUD.ordinal()).rect().y(), m.highlightY(1_000),
				"it was nowhere, so it has nowhere to slide from");
	}

	@Test
	void theLightJumpsWithReduceMotion() {
		var clock = new java.util.concurrent.atomic.AtomicLong(1_000);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(true, false));
		m.selectCategory(Category.HUD);
		assertEquals(m.sidebar().get(1 + Category.HUD.ordinal()).rect().y(), m.highlightY(1_000));
	}

	@Test
	void titleChevronAndSwitchStandSideBySide() {
		for (int[] s : SCREENS) {
			model.layout(s[0], s[1]);
			for (Card c : model.cards()) {
				assertEquals(c.box().x() + Theme.PAD_X, c.titleX(), "no sigil on a card: the title at the padding");
				assertTrue(c.titleX() + WIDTH.applyAsInt(c.shownTitle()) <= c.chevronX(), c.id());
				int right = c.toggle() == null ? c.box().right() - Theme.PAD_X : c.toggle().x();
				assertTrue(c.chevronX() + ConfigLayout.CHEVRON_WIDTH <= right, c.id());
				for (String line : c.descLines()) {
					assertTrue(c.titleX() + WIDTH.applyAsInt(line) <= c.box().right() - Theme.PAD_X, line);
				}
			}
		}
	}

	@Test
	void theWholeTopOfACardOpensItNotOnlyItsTitle() {
		Card c = card("beta");
		assertEquals(Kind.CARD_HEADER, model.hit(c.box().x() + 3, c.box().y() + 3).kind());
		assertEquals(Kind.CARD_HEADER, model.hit(c.titleX() + 2, c.descY() + 2).kind());
		assertEquals(c.box().bottom(), c.headerBottom(), "closed: all of it");
		clickHeader("beta");
		c = card("beta");
		assertTrue(c.headerBottom() < c.reset().y());
		assertEquals(Kind.CARD, model.hit(c.titleX(), c.headerBottom() + 1).kind());
	}

	@Test
	void aHoveredCardStaysWhereItIs() {
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(false, false));
		m.layout(400, 1000);
		Card c = m.cards().get(1);
		Rect before = c.box();
		int bottom = before.bottom() - 1;
		var on = m.hit(before.x() + 20, bottom);
		assertSame(c, on.card());
		assertEquals(0f, c.hover(true, 1_000), 1e-6);
		assertEquals(1f, c.hover(true, 1_000 + Theme.MOTION_ENTER_MS), 1e-6, "the hover border fades in; nothing lifts");
		m.layout(400, 1000);
		assertEquals(before, c.box());
		assertSame(c, m.hit(before.x() + 20, bottom).card(), "no flicker at the bottom edge");
	}

	@Test
	void aCardIsLitWhileItsFeatureIsOn() {
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(false, false));
		m.layout(400, 1000);
		assertEquals(1f, cardIn(m, "alpha").lit(0));
		assertEquals(0f, cardIn(m, "beta").lit(0));
		assertEquals(1f, cardIn(m, ConfigScreenModel.GLOBAL_ID).lit(0), "nothing to turn off");
		beta.toggle();
		cardIn(m, "beta").lit(1_000);
		float mid = cardIn(m, "beta").lit(1_000 + Theme.MOTION_MOVE_MS / 4);
		assertTrue(mid > 0f && mid < 1f, "the light comes up with the knob: " + mid);
	}

	// TextFit

	@Test
	void ellipsizeKeepsFittingTextAndCutsWithAnEllipsis() {
		assertEquals("abc", TextFit.ellipsize("abc", 18, WIDTH));
		assertEquals("ab…", TextFit.ellipsize("abcdef", 18, WIDTH));
		assertEquals("…", TextFit.ellipsize("abcdef", 6, WIDTH));
		assertEquals("", TextFit.ellipsize("abcdef", 5, WIDTH));
		assertEquals("", TextFit.ellipsize(null, 50, WIDTH));
		assertEquals("a…", TextFit.ellipsize("a bcdef", 18, WIDTH), "no space before the ellipsis");
	}

	@Test
	void wrapBreaksAtSpacesAndEllipsizesLongWords() {
		assertEquals(List.of("one two", "three"), TextFit.wrap("one two three", 42, WIDTH));
		assertEquals(List.of("one", "abcd…"), TextFit.wrap("one abcdefghij", 30, WIDTH));
		assertEquals(List.of(""), TextFit.wrap("  ", 30, WIDTH));
		assertEquals(List.of("a b"), TextFit.wrap("  a   b ", 30, WIDTH));
	}

	// Alert preview and Test sound

	private record Played(dev.dungeonkit.core.alerts.Severity severity, float volume) {}

	private static final FeatureSpec GAMMA = FeatureSpec.of("gamma", "Gamma alert", "Shouts about gamma.",
			Category.ALERTS, true, dev.dungeonkit.core.alerts.AlertSounds.soundOption("the gamma alert"),
			dev.dungeonkit.core.alerts.AlertSounds.volumeOption());
	private static final dev.dungeonkit.ui.config.AlertSample GAMMA_SAMPLE = new dev.dungeonkit.ui.config.AlertSample(
			Sigil.KEY, "Gamma up", dev.dungeonkit.core.alerts.Subtitle.detail("Called by Steve"), Theme.SUCCESS, dev.dungeonkit.core.alerts.Severity.WARNING);

	/** A model over {@link #config} plus "gamma" (alert + sound options), with "alpha" also given an alert. */
	private ConfigScreenModel alertModel(List<Played> played, boolean reduceMotion, int screenW) {
		config.register(GAMMA);
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of("alpha", new AlphaElement()),
				Map.of("gamma", o -> GAMMA_SAMPLE, "alpha", o -> GAMMA_SAMPLE), Map.of(), Map.of(),
				(sev, vol) -> played.add(new Played(sev, vol)), WIDTH, UiPrefs.fixed(reduceMotion, false));
		m.layout(screenW, 1000);
		return m;
	}

	private static Card cardOf(ConfigScreenModel m, String id) {
		m.layout(400, 1000);
		return m.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	private static Card expand(ConfigScreenModel m, String id) {
		m.selectCategory(null);
		m.toggleExpanded(id);
		m.layout(400, 1000);
		return cardOf(m, id);
	}

	/** One right edge for a card's switch and its options' controls, and one chevron column in every card. */
	@Test
	void theCardSwitchEndsWithItsControlsAndEveryChevronSharesAColumn() {
		Card c = expand(model, "alpha");
		for (var r : c.rows()) assertEquals(c.toggle().right(), r.control().right(), r.label());
		var bool = c.rows().stream().filter(r -> r.switchRect() != null).findFirst().orElseThrow();
		assertEquals(c.toggle().x(), bool.switchRect().x(), "the card's switch stands over its options' switches");
		var all = model.cards();
		assertTrue(all.stream().anyMatch(k -> k.toggle() == null), "a card without a switch (General settings) is among them");
		for (Card k : all) assertEquals(c.chevronX(), k.chevronX(), k.title());
	}

	@Test
	void alertCardShowsAPreviewPlateAndATestSoundButton() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), true, 400);
		Card collapsed = cardOf(m, "gamma");
		assertNull(collapsed.alertPreview());
		assertNull(collapsed.testSound());
		Card c = expand(m, "gamma");
		Rect plate = c.alertPreview();
		assertNotNull(plate);
		assertEquals(ConfigLayout.alertPreviewHeight(), plate.h());
		assertTrue(c.previewLabelY() + Theme.LINE_HEIGHT <= plate.y(), "Preview label above the plate");
		assertTrue(plate.bottom() <= c.reset().y(), "plate above the buttons");
		assertEquals(c.reset().y(), c.testSound().y());
		assertEquals(c.reset().right() + Theme.SECTION_GAP, c.testSound().x());
		assertEquals(Theme.DISPLAY_SCALE, c.alertTitleScale());
		assertEquals("Called by Steve", c.alertSubtitle());
		assertEquals(plate.y() + Theme.SECTION_GAP, c.alertTop());
		assertEquals(plate.bottom() - Theme.SECTION_GAP, c.alertTop() + Alerts.HEIGHT);
		assertEquals(GAMMA_SAMPLE, c.alertSample());
	}

	/** Every alert of the feature is switched off: nothing to preview, and no sound to test. */
	@Test
	void anAlertCardWithNothingToShowHasNoPlateAndNoTestSound() {
		config.register(GAMMA);
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), Map.of("gamma", o -> null), Map.of(), Map.of(),
				(sev, vol) -> { }, WIDTH, UiPrefs.fixed(true, false));
		Card c = expand(m, "gamma");
		assertNull(c.alertPreview());
		assertNull(c.alertSample());
		assertNull(c.testSound());
		assertFalse(m.canTestSound(c));
		assertNotNull(c.reset());
	}

	@Test
	void alertSampleIsReadOncePerChangeNotPerFrame() {
		config.register(GAMMA);
		AtomicInteger reads = new AtomicInteger();
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), Map.of("gamma", o -> {
			reads.incrementAndGet();
			return GAMMA_SAMPLE;
		}), Map.of(), Map.of(), null, WIDTH, UiPrefs.fixed(true, false));
		Card c = expand(m, "gamma");
		int before = reads.get();
		for (int frame = 0; frame < 50; frame++) {
			m.layout(400, 1000);
			c.alertSample();
		}
		assertEquals(before, reads.get());
		alpha.toggle(); // any setting may change what a preview shows
		m.layout(400, 1000);
		assertEquals(before + 1, reads.get());
	}

	@Test
	void hudPreviewAndAlertPreviewStackUnderOneLabel() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), true, 400);
		Card c = expand(m, "alpha");
		assertNotNull(c.preview());
		assertEquals(c.preview().bottom() + Theme.SECTION_GAP, c.alertPreview().y());
		assertNull(c.testSound(), "no sound options, no Test sound");
		assertNull(cardOf(m, "beta").alertSample(), "features without an alert have none");
	}

	@Test
	void testSoundPlaysTheAlertSeverityAtTheChosenVolume() {
		List<Played> played = new java.util.ArrayList<>();
		ConfigScreenModel m = alertModel(played, true, 400);
		Card c = expand(m, "gamma");
		assertEquals(Kind.TEST_SOUND, m.hit(midX(c.testSound()), midY(c.testSound())).kind());
		assertEquals(Action.NONE, m.press(midX(c.testSound()), midY(c.testSound()), false));
		assertEquals(List.of(new Played(dev.dungeonkit.core.alerts.Severity.WARNING, 0.7f)), played);
		assertTrue(m.tooltip(midX(c.testSound()), midY(c.testSound())).get(0).startsWith("Play the alert sound at 70%"));
		m.press(midX(c.testSound()), midY(c.testSound()), true);
		assertEquals(1, played.size(), "right click does nothing");
	}

	private static final FeatureSpec DELTA = FeatureSpec.of("delta", "Delta alerts", "Shouts about delta.", Category.ALERTS, true,
			OptionSpec.bool("good", "Good", "Alerts when it is good.", true),
			OptionSpec.bool("bad", "Bad", "Alerts when it is bad.", true),
			dev.dungeonkit.core.alerts.AlertSounds.soundOption("each alert"), dev.dungeonkit.core.alerts.AlertSounds.volumeOption());

	private ConfigScreenModel twoAlerts(List<Played> played) {
		FeatureSettings delta = config.register(DELTA);
		dev.dungeonkit.ui.config.AlertPreview alerts = o -> {
			if (dev.dungeonkit.ui.config.AlertPreview.shows(delta.options(), "good", o)) return GAMMA_SAMPLE;
			return !dev.dungeonkit.ui.config.AlertPreview.shows(delta.options(), "bad", o) ? null
					: new dev.dungeonkit.ui.config.AlertSample(Sigil.SPEED, "Delta down", null, Theme.WARNING,
							dev.dungeonkit.core.alerts.Severity.INFO);
		};
		return new ConfigScreenModel(config, Map.of(), Map.of("delta", alerts), Map.of(), Map.of(),
				(sev, vol) -> played.add(new Played(sev, vol)), WIDTH, UiPrefs.fixed(false, false));
	}

	private static void rest(ConfigScreenModel m, Rect r) {
		m.hit(midX(r), midY(r));
		m.layout(400, 1000);
	}

	/** Every alert of a feature can be seen and heard without switching the others off. */
	@Test
	void thePreviewIsTheAlertOfTheOptionTheMouseWasOnLast() {
		List<Played> played = new java.util.ArrayList<>();
		ConfigScreenModel m = twoAlerts(played);
		Card c = expand(m, "delta");
		assertEquals("Gamma up", c.alertSample().title(), "the first that is on");
		assertEquals(1f, c.alertAlpha(0));
		rest(m, c.rows().get(0).control());
		assertEquals(1f, c.alertAlpha(0), "already shown: it doesn't come in again");
		Rect plate = c.alertPreview();

		rest(m, c.rows().get(1).control());
		assertEquals("Delta down", c.alertSample().title());
		assertEquals(0f, c.alertAlpha(5_000), "it comes in like a live one");
		assertEquals(plate, c.alertPreview(), "nothing on the card moves");
		rest(m, c.rows().get(2).control()); // over Sound and Volume to the button
		rest(m, c.rows().get(3).control());
		assertEquals("Delta down", c.alertSample().title());
		m.press(midX(c.testSound()), midY(c.testSound()), false);
		assertEquals(dev.dungeonkit.core.alerts.Severity.INFO, played.get(0).severity(), "its own sound");
		m.layout(400, 1000);
		assertEquals("Delta down", c.alertSample().title(), "and it stays after a click");

		FeatureSettings delta = config.feature("delta").orElseThrow();
		delta.options().set("bad", false);
		m.layout(400, 1000);
		assertEquals("Gamma up", c.alertSample().title(), "it is off, so the other one");
		delta.options().set("good", false);
		m.layout(400, 1000);
		assertNull(c.alertSample());
	}

	@Test
	void theKeyboardFocusChoosesThePreviewToo() {
		ConfigScreenModel m = twoAlerts(new java.util.ArrayList<>());
		Card c = expand(m, "delta");
		for (int i = 0; i < 50 && (m.focus().row() == null || m.focus().row() != c.rows().get(1)); i++) m.focusNext(1);
		m.layout(400, 1000);
		m.layout(400, 1000);
		assertEquals("Delta down", c.alertSample().title());
		m.hit(midX(c.rows().get(0).control()), midY(c.rows().get(0).control())); // the mouse rests there
		m.layout(400, 1000);
		assertEquals("Delta down", c.alertSample().title(), "until the mouse moves");
		m.mouseMoved();
		m.hit(midX(c.rows().get(0).control()) + 1, midY(c.rows().get(0).control()));
		m.layout(400, 1000);
		assertEquals("Gamma up", c.alertSample().title());
	}

	@Test
	void testSoundIsInertWhileSoundIsOffOrSilent() {
		List<Played> played = new java.util.ArrayList<>();
		ConfigScreenModel m = alertModel(played, true, 400);
		Card c = expand(m, "gamma");
		FeatureSettings gamma = config.feature("gamma").orElseThrow();
		gamma.options().set(dev.dungeonkit.core.alerts.AlertSounds.SOUND_KEY, false);
		assertFalse(m.canTestSound(c));
		m.press(midX(c.testSound()), midY(c.testSound()), false);
		assertEquals("Sound is off. Turn on Sound to test it.",
				String.join(" ", m.tooltip(midX(c.testSound()), midY(c.testSound()))));
		gamma.options().set(dev.dungeonkit.core.alerts.AlertSounds.SOUND_KEY, true);
		gamma.options().set(dev.dungeonkit.core.alerts.AlertSounds.VOLUME_KEY, 0);
		m.press(midX(c.testSound()), midY(c.testSound()), false);
		assertTrue(played.isEmpty());
		assertTrue(m.tooltip(midX(c.testSound()), midY(c.testSound())).get(0).startsWith("Volume is 0%"));
	}

	@Test
	void testSoundReplaysThePreviewEntrance() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), false, 400);
		Card c = expand(m, "gamma");
		assertEquals(1f, c.alertAlpha(5_000));
		assertEquals(0, c.alertDrop(5_000));
		m.press(midX(c.testSound()), midY(c.testSound()), false);
		assertEquals(0f, c.alertAlpha(10_000), 1e-6, "replay starts on the next frame");
		assertEquals(-Theme.MOTION_SLIDE, c.alertDrop(10_000));
		float mid = c.alertAlpha(10_060);
		assertTrue(mid > 0f && mid < 1f);
		assertEquals(1f, c.alertAlpha(10_000 + Theme.MOTION_ENTER_MS));
		assertEquals(0, c.alertDrop(10_000 + Theme.MOTION_ENTER_MS), "in place like the live one");
		assertEquals(0, c.alertDrop(20_000));
	}

	@Test
	void reduceMotionShowsTheReplayInstantly() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), true, 400);
		Card c = expand(m, "gamma");
		m.press(midX(c.testSound()), midY(c.testSound()), false);
		assertEquals(1f, c.alertAlpha(10_000));
		assertEquals(0, c.alertDrop(10_000));
	}

	@Test
	void narrowCardsShrinkTheTitleToFit() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), true, 400);
		m.selectCategory(null);
		m.toggleExpanded("gamma");
		m.layout(200, 600);
		Card c = m.cards().stream().filter(x -> x.id().equals("gamma")).findFirst().orElseThrow();
		int room = c.alertPreview().w() - Theme.PAD_X * 2;
		assertTrue(c.alertTitleScale() < Theme.DISPLAY_SCALE);
		assertTrue(WIDTH.applyAsInt("Gamma up") * c.alertTitleScale() <= room + 1e-3);
		assertTrue(WIDTH.applyAsInt(c.alertSubtitle()) <= room);
	}

	/** The sample is the live alert of the theme: the same plate, and nothing moves, although the menu does. */
	@Test
	void inCompetitiveTheAlertPreviewHasTheSameTitleAndStandsStill() {
		ConfigScreenModel m = alertModel(new java.util.ArrayList<>(), false, 400);
		try {
			Look.use(Look.COMPETITIVE);
			Card c = expand(m, "gamma");
			Rect plate = c.alertPreview();
			assertEquals(6 + 18 + 2 + 9 + 6, plate.h());
			assertEquals(plate.y() + Theme.SECTION_GAP, c.alertTop(), "the title is the first thing on it");
			assertEquals(plate.bottom() - Theme.SECTION_GAP, c.alertTop() + Alerts.SUBTITLE_Y + 9);
			assertEquals("Called by Steve", c.alertSubtitle());
			m.press(midX(c.testSound()), midY(c.testSound()), false);
			assertEquals(1f, c.alertAlpha(10_000));
			assertEquals(0, c.alertDrop(10_000));
			} finally {
			Look.use(Look.CRYPTLIGHT);
		}
	}

	// Toast preview

	private ConfigScreenModel toastModel(java.util.function.Supplier<dev.dungeonkit.ui.config.ToastSample> sample) {
		if (config.feature("gamma").isEmpty()) config.register(GAMMA);
		return new ConfigScreenModel(config, Map.of(), Map.of(), Map.of("gamma", sample), Map.of(), null, WIDTH,
				UiPrefs.fixed(true, false));
	}

	@Test
	void toastCardShowsTheToastAsWideAsTheLiveOne() {
		var sample = new dev.dungeonkit.ui.config.ToastSample(Sigil.SEAL, "Still open", "2 crypts, 1 puzzle", Theme.WARNING);
		ConfigScreenModel m = toastModel(() -> sample);
		assertNull(cardOf(m, "gamma").toastPreview(), "closed");
		Card c = expand(m, "gamma");
		assertEquals(sample, c.toastSample());
		Toasts live = new Toasts(UiPrefs.fixed(true, false));
		live.push(sample.sigil(), sample.title(), sample.body(), sample.colour(), 0);
		live.place(new dev.dungeonkit.core.hud.ToastSpots().begin(960, 540), 960, 540, WIDTH);
		assertEquals(live.visible().getFirst().width(), c.toastPreview().w());
		assertEquals(28, c.toastPreview().h());
		assertTrue(c.previewLabelY() + Theme.LINE_HEIGHT <= c.toastPreview().y(), "below the Preview label");
		assertTrue(c.toastPreview().bottom() <= c.reset().y(), "above the buttons");
		m.toggleExpanded("gamma");
		assertNull(cardOf(m, "gamma").toastPreview(), "closed again");
	}

	/** Chosen on this very screen: the open card takes the toast of the new theme on the next frame, as wide as the live one. */
	@Test
	void theToastPreviewFollowsTheTheme() {
		var sample = new dev.dungeonkit.ui.config.ToastSample(Sigil.SEAL, "Still open", "2 crypts, 1 puzzle", Theme.WARNING);
		ConfigScreenModel m = toastModel(() -> sample);
		Look.follow(config);
		try {
			Card c = expand(m, "gamma");
			assertEquals(28, c.toastPreview().h());
			config.global().set(Config.THEME, dev.dungeonkit.core.hud.HudTheme.COMPETITIVE);
			m.layout(400, 1000);
			assertEquals(23, c.toastPreview().h());
			assertEquals(3 + WIDTH.applyAsInt("2 crypts, 1 puzzle") + 3, c.toastPreview().w());
			assertTrue(c.toastPreview().bottom() <= c.reset().y());
		} finally {
			Look.use(Look.CRYPTLIGHT);
		}
	}

	@Test
	void aToastTooWideForTheCardIsShortenedAndWithoutBodyItIsLower() {
		Card c = expand(toastModel(() -> new dev.dungeonkit.ui.config.ToastSample(Sigil.SEAL, "T", "long ".repeat(40),
				Theme.WARNING)), "gamma");
		assertTrue(c.toastPreview().right() <= c.box().right() - Theme.PAD_X);
		assertTrue(c.toastSample().body().endsWith("…"));
		Card plain = expand(toastModel(() -> new dev.dungeonkit.ui.config.ToastSample(Sigil.SEAL, "T", null, Theme.WARNING)),
				"gamma");
		assertEquals(18, plain.toastPreview().h());
	}

	@Test
	void aToastWithNothingToShowLeavesNoGap() {
		Card none = expand(toastModel(() -> null), "gamma");
		assertNull(none.toastPreview());
		Card without = expand(new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(true, false)), "gamma");
		assertEquals(without.box().h(), none.box().h());
	}

	// Card expand/collapse motion (docs/DESIGN.md "Motion")

	private static Card cardIn(ConfigScreenModel m, String id) {
		return m.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	/** A model with motion on and a hand-driven clock; layout at {@code clock}'s time. */
	private ConfigScreenModel clocked(java.util.concurrent.atomic.AtomicLong clock, UiPrefs prefs) {
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of("alpha", new AlphaElement()), WIDTH, prefs)
				.clock(clock::get);
		m.layout(400, 1000);
		return m;
	}

	@Test
	void cardHeightEasesOpenAndCardsBelowMoveWithIt() {
		var clock = new java.util.concurrent.atomic.AtomicLong(1_000);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(false, false));
		int closedH = cardIn(m, "alpha").box().h();
		int betaY0 = cardIn(m, "beta").box().y();

		m.toggleExpanded("alpha");
		m.layout(400, 1000);
		Card a = cardIn(m, "alpha");
		assertTrue(a.expanded(), "chevron flips at once");
		assertTrue(a.clipping());
		assertTrue(a.contentShown());
		assertEquals(closedH, a.box().h(), "starts at the closed height");

		clock.set(1_000 + Theme.MOTION_MOVE_MS / 2);
		m.layout(400, 1000);
		int midH = cardIn(m, "alpha").box().h();
		assertTrue(midH > closedH, "growing: " + midH);
		assertEquals(betaY0 + midH - closedH, cardIn(m, "beta").box().y(), "the card below moves with it");

		clock.set(1_000 + Theme.MOTION_MOVE_MS);
		m.layout(400, 1000);
		a = cardIn(m, "alpha");
		assertFalse(a.clipping());
		assertTrue(a.box().h() > midH, "lands at the open height");
		Rect settled = a.box();
		clock.set(5_000);
		m.layout(400, 1000);
		assertSame(settled, cardIn(m, "alpha").box(), "settled: layout runs only on a change again");
	}

	@Test
	void optionsTakeNoClicksWhileTheCardMoves() {
		var clock = new java.util.concurrent.atomic.AtomicLong(0);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(false, false));
		m.toggleExpanded("alpha");
		clock.set(Theme.MOTION_MOVE_MS * 9 / 10);
		m.layout(400, 1000);
		Card a = cardIn(m, "alpha");
		Rect control = row(a, "showMs").control();
		assertTrue(a.box().contains(midX(control), midY(control)), "row is visible already");
		assertEquals(Kind.CARD, m.hit(midX(control), midY(control)).kind());
		clock.set(Theme.MOTION_MOVE_MS);
		m.layout(400, 1000);
		control = row(cardIn(m, "alpha"), "showMs").control();
		assertEquals(Kind.OPTION, m.hit(midX(control), midY(control)).kind());
	}

	@Test
	void closingKeepsContentDrawnUntilItIsShut() {
		var clock = new java.util.concurrent.atomic.AtomicLong(0);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(false, false));
		m.toggleExpanded("alpha");
		clock.set(Theme.MOTION_MOVE_MS);
		m.layout(400, 1000);
		int openH = cardIn(m, "alpha").box().h();

		m.toggleExpanded("alpha");
		clock.set(Theme.MOTION_MOVE_MS + 10);
		m.layout(400, 1000);
		Card a = cardIn(m, "alpha");
		assertFalse(a.expanded());
		assertTrue(a.contentShown(), "options still drawn while the card shuts");
		assertTrue(a.box().h() < openH);

		clock.set(Theme.MOTION_MOVE_MS * 3);
		m.layout(400, 1000);
		a = cardIn(m, "alpha");
		assertFalse(a.contentShown());
		assertFalse(a.clipping());
		assertNull(a.preview());
	}

	@Test
	void reduceMotionOpensInOneStep() {
		var clock = new java.util.concurrent.atomic.AtomicLong(0);
		ConfigScreenModel m = clocked(clock, UiPrefs.fixed(true, false));
		m.toggleExpanded("alpha");
		m.layout(400, 1000);
		Card a = cardIn(m, "alpha");
		assertFalse(a.clipping());
		assertTrue(a.contentShown());
		Rect control = row(a, "showMs").control();
		assertEquals(Kind.OPTION, m.hit(midX(control), midY(control)).kind());
	}

	private static SlotSample sample(String caption, int marked) {
		return new SlotSample(caption, 2,
				List.of(SlotSample.Cell.of("a", 1), SlotSample.Cell.of("b", 2), SlotSample.Cell.of("c", 3)),
				List.of(SlotHighlight.ranked(marked, 0, Theme.INFO)));
	}

	/** "beta" marks slots: 2-wide pieces of three cells, one per caption; which cell is marked comes from {@code marked}. */
	private ConfigScreenModel slotModel(AtomicInteger marked, String... captions) {
		return new ConfigScreenModel(config, Map.of(), Map.of(), Map.of(), Map.of("beta",
				() -> java.util.Arrays.stream(captions).map(s -> sample(s, marked.get())).toList()), null, WIDTH,
				UiPrefs.fixed(true, false));
	}

	@Test
	void slotPreviewIsACaptionedGridPlateBetweenTheLabelAndTheButtons() {
		ConfigScreenModel m = slotModel(new AtomicInteger(), "One");
		assertEquals(List.of(), cardOf(m, "beta").slotPreviews(), "collapsed");
		Card c = expand(m, "beta");
		SlotPreview p = c.slotPreviews().get(0);
		Rect plate = p.plate();
		assertEquals(2 * SlotHighlight.CELL + Theme.PAD_X * 2, plate.w());
		assertEquals(2 * SlotHighlight.CELL + Theme.PAD_Y * 2, plate.h(), "three cells need a second row");
		assertEquals("One", p.caption());
		// A captioned piece needs no "Preview" over its caption.
		assertEquals(-1, c.previewLabelY());
		assertEquals(c.headerBottom() + Theme.SECTION_GAP, p.captionY(), "no options: right under the header");
		assertEquals(p.captionY() + Theme.LINE_HEIGHT + Theme.ROW_GAP, plate.y());
		assertEquals(plate.bottom() + Theme.SECTION_GAP, c.reset().y());
		assertTrue(plate.right() <= c.box().right() - Theme.PAD_X);
		assertNull(c.testSound(), "marks have no sound");
	}

	@Test
	void slotPreviewsStandSideBySideWhileTheyFit() {
		Card c = expand(slotModel(new AtomicInteger(), "A longer caption", "Two"), "beta");
		SlotPreview a = c.slotPreviews().get(0), b = c.slotPreviews().get(1);
		assertEquals(a.captionY(), b.captionY());
		assertEquals(a.plate().y(), b.plate().y());
		assertEquals(a.plate().x() + WIDTH.applyAsInt("A longer caption") + Theme.SECTION_GAP, b.plate().x(),
				"the caption is wider than its plate");
		assertEquals(b.plate().bottom() + Theme.SECTION_GAP, c.reset().y());
	}

	@Test
	void slotPreviewsThatDoNotFitGoOnTheNextLine() {
		String wide = "x".repeat(25);
		Card c = expand(slotModel(new AtomicInteger(), wide, wide), "beta");
		SlotPreview a = c.slotPreviews().get(0), b = c.slotPreviews().get(1);
		assertEquals(a.plate().x(), b.plate().x());
		assertEquals(a.plate().bottom() + Theme.SECTION_GAP, b.captionY());
		assertEquals(b.plate().bottom() + Theme.SECTION_GAP, c.reset().y());
	}

	@Test
	void aSlotCaptionWiderThanTheCardIsShortened() {
		Card c = expand(slotModel(new AtomicInteger(), "x".repeat(200)), "beta");
		SlotPreview p = c.slotPreviews().get(0);
		assertTrue(p.plate().x() + WIDTH.applyAsInt(p.caption()) <= c.box().right() - Theme.PAD_X, p.caption());
	}

	@Test
	void slotPreviewCellsTouchAndStayInsideThePlate() {
		SlotPreview p = expand(slotModel(new AtomicInteger(), "One"), "beta").slotPreviews().get(0);
		Rect plate = p.plate();
		assertEquals(plate.x() + Theme.PAD_X + SlotHighlight.FRAME, p.itemX(0));
		assertEquals(plate.y() + Theme.PAD_Y + SlotHighlight.FRAME, p.itemY(0));
		assertEquals(p.itemX(0) + SlotHighlight.CELL, p.itemX(1));
		assertEquals(p.itemY(0), p.itemY(1));
		assertEquals(p.itemX(0), p.itemX(2));
		assertEquals(p.itemY(0) + SlotHighlight.CELL, p.itemY(2));
		assertEquals(plate.right() - Theme.PAD_X, p.itemX(1) + SlotHighlight.ITEM + SlotHighlight.FRAME);
	}

	@Test
	void slotPreviewFollowsASliderWhileItIsDragged() {
		AtomicInteger marked = new AtomicInteger();
		ConfigScreenModel m = slotModel(marked, "One");
		expand(m, "beta");
		Card a = expand(m, "alpha");
		OptionRow size = a.rows().stream().filter(r -> r.spec().key().equals("size")).findFirst().orElseThrow();
		m.press(size.track().x(), midY(size.track()), false);
		m.layout(400, 1000);
		marked.set(2);
		m.drag(size.track().right());
		assertEquals(2, cardOf(m, "beta").slotPreviews().get(0).sample().marks().get(0).slot(),
				"before the button is released");
		m.release();
	}

	/** "beta" shows a piece of a chest, then "Click in order" as a board at {@code size}. */
	private ConfigScreenModel boardModel(double size) {
		BoardSample board = new BoardSample(dev.dungeonkit.core.terminal.board.Boards.board(
				dev.dungeonkit.core.terminal.TerminalKind.IN_ORDER), true, size);
		return new ConfigScreenModel(config, Map.of(), Map.of(), Map.of(), Map.of("beta",
				() -> List.of(sample("One", 0), SlotSample.board("Terminal board", board))), null, WIDTH,
				UiPrefs.fixed(true, false));
	}

	@Test
	void aBoardPreviewTakesALineOfItsOwnInsideTheCard() {
		Card c = expand(boardModel(1.5), "beta");
		SlotPreview chest = c.slotPreviews().get(0), board = c.slotPreviews().get(1);
		assertNull(chest.board());
		assertNotNull(board.board());
		assertEquals(board.board().frame(), board.plate());
		assertEquals(chest.plate().bottom() + Theme.SECTION_GAP, board.captionY());
		assertEquals(board.captionY() + Theme.LINE_HEIGHT + Theme.ROW_GAP, board.plate().y());
		assertEquals(chest.plate().x(), board.plate().x());
		assertTrue(board.plate().right() <= c.box().right() - Theme.PAD_X, "inside the card");
		assertTrue(board.plate().h() <= ConfigLayout.BOARD_PREVIEW_HEIGHT);
		for (var p : board.board().placed()) {
			assertTrue(board.plate().contains(p.rect().x(), p.rect().y()), "tile inside the frame");
		}
		assertEquals(board.plate().bottom() + Theme.SECTION_GAP, c.reset().y());
	}

	@Test
	void theBoardPreviewFollowsTheSizeUntilTheCardIsFull() {
		int small = expand(boardModel(0.75), "beta").slotPreviews().get(1).board().tile();
		int usual = expand(boardModel(1.5), "beta").slotPreviews().get(1).board().tile();
		Card big = expand(boardModel(2.5), "beta");
		assertTrue(small < usual, small + " < " + usual);
		assertTrue(big.slotPreviews().get(1).plate().h() <= ConfigLayout.BOARD_PREVIEW_HEIGHT, "shrunk to fit");
	}

	@Test
	void slotSampleRejectsAMarkOutsideItsCells() {
		assertThrows(IllegalArgumentException.class, () -> sample("One", 3));
	}

	// Listening to the config only while the screen is open

	@Test
	void aClosedScreenNoLongerListensToTheConfig() {
		int before = config.listenerCount();
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), WIDTH, UiPrefs.fixed(true, false));
		assertEquals(before + 1, config.listenerCount());
		m.open();
		assertEquals(before + 1, config.listenerCount(), "opened by the game after it was built: still once");
		m.close();
		assertEquals(before, config.listenerCount(), "every /dk would leave one behind");
		m.close();
		assertEquals(before, config.listenerCount());
	}

	@Test
	void backFromTheHudEditorItShowsWhatChangedMeanwhile() {
		Card c = card("alpha");
		double x = midX(c.toggle()), y = midY(c.toggle());
		assertEquals("Alpha timer is on. Click to turn it off.", String.join(" ", model.tooltip(x, y)));
		model.close();
		alpha.setEnabled(false);
		model.open();
		model.layout(400, 1000);
		assertEquals("Alpha timer is off. Click to turn it on.", String.join(" ", model.tooltip(x, y)));
		alpha.setEnabled(true);
		assertEquals("Alpha timer is on. Click to turn it off.", String.join(" ", model.tooltip(x, y)), "listens again");
	}

	@Test
	void closingMidDragSavesBeforeItStopsListening() {
		clickHeader("alpha");
		Rect t = row(card("alpha"), "size").track();
		model.press(t.right(), midY(t), false);
		saves.set(0);
		model.close();
		assertEquals(1, saves.get());
		assertFalse(config.inBatch());
	}
}
