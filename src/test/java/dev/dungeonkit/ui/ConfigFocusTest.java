package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Action;
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import dev.dungeonkit.ui.config.OptionRow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The settings screen by keyboard (docs/DESIGN.md "Keyboard"). */
class ConfigFocusTest {
	private static final int W = 400, H = 800;

	enum Mode { COMPACT, FULL, MINIMAL }

	private Config config;
	private FeatureSettings alpha;
	private FeatureSettings beta;
	private AtomicInteger saves;
	private ConfigScreenModel model;

	@BeforeEach
	void setUp() {
		config = new Config();
		alpha = config.register(FeatureSpec.of("alpha", "Alpha timer", "Counts the alpha phase.", Category.RUN_INFO, true,
				OptionSpec.bool("showMs", "Show tenths", "Adds a tenth of a second.", false),
				OptionSpec.range("size", "Size", "How big it is.", 100, 50, 150, "%"),
				OptionSpec.choice("mode", "Layout", "Compact or full.", Mode.COMPACT),
				OptionSpec.colour("tint", "Colour", "Accent bar colour.", Theme.ACCENT)));
		beta = config.register(FeatureSpec.of("beta", "Beta alert", "Warns about lasers.", Category.BOSS, false));
		saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(true, false));
		model.layout(W, H);
	}

	private Hit tab(int dir) {
		model.focusNext(dir);
		model.layout(W, H);
		return model.focus();
	}

	private Hit arrow(int dir) {
		model.focusCard(dir);
		model.layout(W, H);
		return model.focus();
	}

	private Card card(String id) {
		return model.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	/** Tabs until the focus is on {@code kind} (of option {@code key}, if given) of card {@code id}. */
	private Hit tabTo(Kind kind, String id, String key) {
		for (int i = 0; i < 200; i++) {
			Hit h = tab(1);
			if (h.kind() == kind && (id == null || h.card() != null && h.card().id().equals(id))
					&& (key == null || h.row().spec().key().equals(key))) return h;
		}
		throw new AssertionError("never reached " + kind + " " + id + " " + key);
	}

	private void open(String id) {
		model.toggleExpanded(id);
		model.layout(W, H);
	}

	private void press(Rect r) {
		model.press(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0, false);
		model.layout(W, H);
	}

	@Test
	void nothingHasTheFocusUntilAKeyAsksForIt() {
		assertSame(Hit.NONE, model.focus());
		assertNull(model.focusRect());
		assertFalse(model.keysLead());
		assertEquals(Action.NONE, model.activate());
		assertFalse(model.adjust(1, false), "the arrow is free for the search box");
	}

	@Test
	void tabStartsAtTheChosenCategoryAndShiftTabAtDone() {
		model.selectCategory(Category.BOSS);
		Hit h = tab(1);
		assertEquals(Kind.SIDEBAR, h.kind());
		assertEquals(Category.BOSS, h.entry().category());
		setUp();
		assertEquals(Kind.DONE, tab(-1).kind());
	}

	@Test
	void tabVisitsEveryControlOnceInReadingOrderAndGoesRound() {
		open("alpha");
		alpha.options().set("size", 80);
		Hit first = tab(1);
		List<Hit> seen = new ArrayList<>();
		Hit h = first;
		do {
			seen.add(h);
			h = tab(1);
		} while (!h.equals(first) && seen.size() < 200);
		assertEquals(seen.size(), new HashSet<>(seen).size(), "each once");
		List<Kind> alphas = seen.stream().filter(x -> x.card() == card("alpha")).map(Hit::kind).toList();
		assertEquals(List.of(Kind.CARD_HEADER, Kind.TOGGLE, Kind.OPTION, Kind.OPTION, Kind.OPTION_RESET, Kind.OPTION,
				Kind.OPTION, Kind.FEATURE_RESET), alphas, "only the changed option has a reset");
		assertEquals(List.of(Kind.CARD_HEADER, Kind.TOGGLE),
				seen.stream().filter(x -> x.card() == card("beta")).map(Hit::kind).toList(), "shut: no options");
		assertEquals(List.of(Kind.EDIT_HUD, Kind.DONE), seen.subList(seen.size() - 2, seen.size()).stream().map(Hit::kind).toList());
		assertEquals(seen.getLast(), tab(-1), "and back");
	}

	@Test
	void everythingTheMouseCanPressCanHaveTheFocusAtTheSamePlace() {
		open("alpha");
		alpha.options().set("size", 80);
		model.layout(W, H);
		Set<Hit> keys = new HashSet<>();
		Hit first = tab(1);
		Hit h = first;
		do {
			Rect r = model.focusRect();
			assertEquals(h, model.hit(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0), "brackets stand round what Enter presses");
			keys.add(h);
			h = tab(1);
		} while (!h.equals(first));
		for (int y = 0; y < H; y++) {
			for (int x = 0; x < W; x += 2) {
				Hit m = model.hit(x, y);
				if (m.kind() == Kind.NONE || m.kind() == Kind.CARD || m.kind() == Kind.SEARCH) continue;
				assertTrue(keys.contains(m), "no key reaches " + m.kind());
			}
		}
	}

	@Test
	void upAndDownGoFromCardToCard() {
		open("alpha");
		assertEquals(ConfigScreenModel.GLOBAL_ID, arrow(1).card().id(), "starts at the cards, not the sidebar");
		assertEquals("alpha", arrow(1).card().id());
		tabTo(Kind.OPTION, "alpha", "size");
		Hit up = arrow(-1);
		assertEquals(Kind.CARD_HEADER, up.kind());
		assertEquals("alpha", up.card().id(), "from inside a card up to its own title");
		tabTo(Kind.OPTION, "alpha", "size");
		assertEquals("beta", arrow(1).card().id());
		assertEquals(Kind.EDIT_HUD, arrow(1).kind());
	}

	@Test
	void enterDoesWhatAClickDoes() {
		tabTo(Kind.CARD_HEADER, "alpha", null);
		model.activate();
		model.layout(W, H);
		assertTrue(card("alpha").expanded());
		assertEquals(Kind.CARD_HEADER, model.focus().kind(), "the focus stays");
		tabTo(Kind.TOGGLE, "alpha", null);
		model.activate();
		assertFalse(alpha.enabled());
		tabTo(Kind.OPTION, "alpha", "showMs");
		model.activate();
		assertTrue(alpha.options().bool("showMs"));
		tabTo(Kind.OPTION, "alpha", "mode");
		model.activate();
		assertEquals(Mode.FULL, alpha.options().get("mode"));
		tabTo(Kind.OPTION, "alpha", "size");
		model.activate();
		assertEquals(100, alpha.options().integer("size"), "a slider has nothing to press");
		assertFalse(config.inBatch());
		tabTo(Kind.EDIT_HUD, null, null);
		assertEquals(Action.OPEN_HUD_EDITOR, model.activate());
		tabTo(Kind.DONE, null, null);
		assertEquals(Action.CLOSE, model.activate());
	}

	@Test
	void enterOnACategoryShowsItAndKeepsTheFocusThere() {
		model.focusNext(1);
		model.focusNext(1);
		model.layout(W, H);
		Category c = model.focus().entry().category();
		model.activate();
		model.layout(W, H);
		assertEquals(c, model.category());
		assertEquals(c, model.focus().entry().category());
	}

	@Test
	void theKeysWorkInsideACardThatIsStillOpening() {
		AtomicLong clock = new AtomicLong(1_000);
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(false, false)).clock(clock::get);
		model.layout(W, H);
		tabTo(Kind.CARD_HEADER, "alpha", null);
		model.activate();
		model.layout(W, H);
		assertTrue(card("alpha").clipping());
		tab(1);
		assertEquals(Kind.OPTION, tab(1).kind(), "a quick Tab doesn't skip the options");
	}

	@Test
	void leftAndRightSetASwitchInsteadOfFlippingIt() {
		open("alpha");
		tabTo(Kind.TOGGLE, "alpha", null);
		assertTrue(model.adjust(1, false));
		assertTrue(alpha.enabled(), "already on");
		assertTrue(model.adjust(-1, false));
		assertFalse(alpha.enabled());
		tabTo(Kind.OPTION, "alpha", "showMs");
		model.adjust(-1, false);
		assertFalse(alpha.options().bool("showMs"));
		model.adjust(1, false);
		assertTrue(alpha.options().bool("showMs"));
	}

	@Test
	void leftAndRightCycleAChoiceBothWays() {
		open("alpha");
		tabTo(Kind.OPTION, "alpha", "mode");
		model.adjust(-1, false);
		assertEquals(Mode.MINIMAL, alpha.options().get("mode"));
		model.adjust(1, false);
		assertEquals(Mode.COMPACT, alpha.options().get("mode"));
	}

	@Test
	void aSliderMovesByStepsAndSavesOnceWhenTheKeyIsLetGo() {
		open("alpha");
		OptionRow size = tabTo(Kind.OPTION, "alpha", "size").row();
		saves.set(0);
		for (int i = 0; i < 5; i++) model.adjust(1, false);
		assertEquals(105, alpha.options().integer("size"), "shown at once");
		assertSame(size, model.sliding());
		assertEquals(0, saves.get(), "key repeat doesn't write the file each time");
		model.keyReleased();
		assertEquals(1, saves.get());
		assertNull(model.sliding());
		model.adjust(-1, true);
		assertEquals(95, alpha.options().integer("size"), "Ctrl: a tenth of the range");
		for (int i = 0; i < 20; i++) model.adjust(-1, true);
		assertEquals(50, alpha.options().integer("size"), "stops at the end");
		model.close();
		assertEquals(2, saves.get());
		assertFalse(config.inBatch());
	}

	@Test
	void aHeldSliderKeyIsSavedByWhateverComesNext() {
		open("alpha");
		List<Runnable> next = List.of(() -> model.focusNext(1), () -> model.focusCard(1), model::activate,
				() -> model.type('a'), () -> model.press(-5, -5, false));
		for (Runnable r : next) {
			model.clearSearch();
			model.layout(W, H);
			tabTo(Kind.OPTION, "alpha", "size");
			model.adjust(1, false);
			assertTrue(config.inBatch());
			r.run();
			assertFalse(config.inBatch());
		}
	}

	@Test
	void theMouseKeepsASliderItIsDragging() {
		open("alpha");
		tabTo(Kind.OPTION, "alpha", "size");
		OptionRow size = model.focus().row();
		Rect t = size.track();
		model.press(t.right(), t.y() + 2, false);
		assertEquals(150, alpha.options().integer("size"));
		model.keyReleased();
		assertSame(size, model.sliding(), "letting go of a key doesn't end a drag");
		model.release();
		tabTo(Kind.OPTION, "alpha", "size");
		model.adjust(-1, false);
		model.drag(t.x());
		assertEquals(149, alpha.options().integer("size"), "and a key's slider doesn't follow the mouse");
	}

	@Test
	void leftAndRightOpenAndShutACardAndCrossToTheSidebar() {
		model.selectCategory(Category.RUN_INFO);
		tab(1);
		assertTrue(model.adjust(1, false));
		model.layout(W, H);
		assertEquals(Kind.CARD_HEADER, model.focus().kind());
		assertEquals("alpha", model.focus().card().id(), "from the sidebar into the cards");
		model.adjust(1, false);
		model.layout(W, H);
		assertTrue(card("alpha").expanded());
		model.adjust(1, false);
		model.layout(W, H);
		assertTrue(card("alpha").expanded(), "open stays open");
		model.adjust(-1, false);
		model.layout(W, H);
		assertFalse(card("alpha").expanded());
		model.adjust(-1, false);
		assertEquals(Kind.SIDEBAR, model.focus().kind());
		assertEquals(Category.RUN_INFO, model.focus().entry().category(), "back to the chosen category");
	}

	@Test
	void typingGoesToTheSearchAndTakesTheFocusAway() {
		tabTo(Kind.CARD_HEADER, "alpha", null);
		model.type('b');
		model.layout(W, H);
		assertSame(Hit.NONE, model.focus());
		assertFalse(model.adjust(-1, false), "the arrow moves the text cursor again");
		assertEquals(Kind.CARD_HEADER, tab(1).kind(), "Tab goes to what was found");
		assertSame(model.cards().get(0), model.focus().card());
	}

	@Test
	void aClickTakesTheFocusAwayAndTabGoesOnFromThere() {
		tab(1);
		press(card("alpha").toggle());
		assertSame(Hit.NONE, model.focus());
		assertNull(model.focusRect());
		Hit h = tab(1);
		assertEquals(Kind.CARD_HEADER, h.kind());
		assertEquals("beta", h.card().id());
	}

	@Test
	void theFocusMovesOnWhenWhatItWasOnIsGone() {
		open("alpha");
		alpha.options().set("size", 80);
		tabTo(Kind.OPTION_RESET, "alpha", "size");
		model.activate();
		model.layout(W, H);
		assertEquals(100, alpha.options().integer("size"));
		assertEquals(Kind.OPTION, model.focus().kind());
		assertEquals("size", model.focus().row().spec().key());
		model.toggleExpanded("alpha");
		model.layout(W, H);
		assertEquals(Kind.CARD_HEADER, model.focus().kind(), "its card was shut");
		model.selectCategory(Category.BOSS);
		model.layout(W, H);
		assertSame(Hit.NONE, model.focus(), "its card is not shown");
		assertNull(model.focusRect());
	}

	@Test
	void aPressedResetButtonKeepsTheFocus() {
		open("alpha");
		alpha.options().set("size", 80);
		tabTo(Kind.FEATURE_RESET, "alpha", null);
		model.activate();
		model.layout(W, H);
		assertTrue(alpha.isDefault());
		assertEquals(Kind.FEATURE_RESET, model.focus().kind(), "the list doesn't jump away");
		assertEquals("beta", tab(1).card().id());
	}

	@Test
	void enterAgainOnAResetWithNothingLeftToResetWritesNothing() {
		open("alpha");
		alpha.options().set("size", 80);
		tabTo(Kind.FEATURE_RESET, "alpha", null);
		model.activate();
		model.layout(W, H);
		saves.set(0);
		assertEquals(Action.NONE, model.activate());
		model.layout(W, H);
		assertEquals(0, saves.get(), "the card is at its defaults: no save, no change event");
		assertTrue(alpha.isDefault());
		assertEquals(Kind.FEATURE_RESET, model.focus().kind());
	}

	@Test
	void enterOnGeneralsResetWithNothingChangedWritesNothing() {
		model.selectCategory(Category.GENERAL);
		model.layout(W, H);
		Card general = card(ConfigScreenModel.GLOBAL_ID);
		saves.set(0);
		press(general.reset());
		assertEquals(0, saves.get(), "Reset is inert at the defaults");
		assertEquals(Kind.CARD, model.hit(general.reset().x() + 1, general.reset().y() + 1).kind(), "and not a button");
	}

	@Test
	void theListScrollsToTheFocus() {
		int h = 150;
		open("alpha");
		model.layout(W, h);
		Hit first = null;
		for (int i = 0; i < 60; i++) {
			model.focusNext(1);
			model.layout(W, h);
			Hit f = model.focus();
			if (first == null) first = f;
			if (f.card() == null) continue;
			Rect r = model.focusRect(), list = model.list();
			if (r.h() > list.h()) assertEquals(list.y() + SelectionFrame.OUT, r.y(), "a sample of a theme, from its top");
			else assertTrue(r.y() >= list.y() && r.bottom() <= list.bottom(), f.kind() + " " + r + " in " + list);
		}
	}

	@Test
	void theListFollowsTheFocusWhileACardOpens() {
		AtomicLong clock = new AtomicLong(1_000);
		int h = 150;
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(false, false)).clock(clock::get);
		model.selectCategory(Category.RUN_INFO);
		model.layout(W, h);
		model.focusCard(1);
		model.activate();
		for (int i = 0; i < 5; i++) model.focusNext(1);
		for (int t = 0; t <= Theme.MOTION_MOVE_MS + 20; t += 20) {
			clock.set(1_000 + t);
			model.layout(W, h);
		}
		Rect r = model.focusRect();
		assertEquals("tint", model.focus().row().spec().key());
		assertTrue(model.scroll() > 0);
		assertTrue(r.bottom() <= model.list().bottom(), "the room was not there yet when the key was pressed");
	}

	/** Reset can bring a preview back above its own button. */
	@Test
	void aPressedResetButtonStaysInSightWhenThePreviewsGrow() {
		int h = 190;
		alpha.options().set("showMs", true);
		AlertSample sample = new AlertSample(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO);
		model = new ConfigScreenModel(config, Map.of(), Map.of("alpha", o -> alpha.options().bool("showMs") ? null : sample), Map.of(),
				Map.of(), null, s -> s.length() * 6, UiPrefs.fixed(true, false));
		model.selectCategory(Category.RUN_INFO);
		model.toggleExpanded("alpha");
		model.layout(W, h);
		for (int i = 0; i < 50 && model.focus().kind() != Kind.FEATURE_RESET; i++) {
			model.focusNext(1);
			model.layout(W, h);
		}
		int bottom = model.focusRect().bottom() + model.scroll();
		model.activate();
		model.layout(W, h);
		assertEquals(Kind.FEATURE_RESET, model.focus().kind());
		assertTrue(model.focusRect().bottom() + model.scroll() > bottom, "the preview pushed it down");
		assertTrue(model.focusRect().bottom() <= model.list().bottom(), model.focusRect() + " in " + model.list());
	}

	/** Brackets go where the keys are, also in a window that just got smaller; with the mouse the list stays. */
	@Test
	void aSmallerWindowKeepsTheFocusInSightWhileTheKeysLead() {
		open("alpha");
		tabTo(Kind.OPTION, "alpha", "tint");
		model.layout(W, 150);
		assertTrue(model.focusRect().bottom() <= model.list().bottom(), model.focusRect() + " in " + model.list());
		model.layout(W, H);
		model.mouseMoved();
		int before = model.scroll();
		model.layout(W, 150);
		assertEquals(before, model.scroll());
	}

	@Test
	void theWheelScrollsAwayFromTheFocus() {
		int h = 150;
		model.layout(W, h);
		model.focusCard(1);
		model.layout(W, h);
		assertTrue(model.scrollBy(-3));
		int scrolled = model.scroll();
		model.layout(W, h);
		assertEquals(scrolled, model.scroll());
	}

	@Test
	void theTooltipOfTheFocusSaysWhichKeysToUse() {
		open("alpha");
		tabTo(Kind.OPTION, "alpha", "size");
		assertTrue(model.keysLead());
		String tip = String.join(" ", model.focusTooltip());
		assertTrue(tip.startsWith("How big it is."), tip);
		assertTrue(tip.contains("Left") && !tip.contains("Drag"), tip);
		tabTo(Kind.TOGGLE, "alpha", null);
		assertEquals("Alpha timer is on. Press Enter to turn it off.", String.join(" ", model.focusTooltip()));
		assertSame(model.focusTooltip(), model.focusTooltip(), "not built per frame");
		model.mouseMoved();
		assertFalse(model.keysLead(), "the mouse's tooltip is back");
		assertNotEquals(Hit.NONE, model.focus(), "the brackets stay");
		tab(1);
		assertTrue(model.keysLead());
	}

	@Test
	void everyFocusHasATooltipAndItsBracketsStayInTheWindow() {
		open("alpha");
		alpha.options().set("size", 80);
		Hit first = tab(1);
		Hit h = first;
		do {
			assertFalse(model.focusTooltip().isEmpty(), h.kind().toString());
			Rect r = model.focusRect(), w = model.window();
			assertTrue(r.x() - SelectionFrame.OUT > w.x() && r.right() + SelectionFrame.OUT < w.right(), h.kind() + " " + r);
			h = tab(1);
		} while (!h.equals(first));
	}

	@Test
	void focusRectIsTheSameObjectWhileNothingChanges() {
		tab(1);
		Rect r = model.focusRect();
		model.layout(W, H);
		assertSame(r, model.focusRect());
	}

	@Test
	void theWheelWinsOverAFocusWhoseCardIsStillOpening() {
		AtomicLong clock = new AtomicLong(1_000);
		int h = 150;
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(false, false)).clock(clock::get);
		model.selectCategory(Category.RUN_INFO);
		model.layout(W, h);
		model.focusCard(1);
		model.activate();
		for (int i = 0; i < 5; i++) model.focusNext(1);
		clock.set(1_000 + Theme.MOTION_MOVE_MS / 2);
		model.layout(W, h);
		assertTrue(card("alpha").clipping() && model.scroll() > 0);
		assertTrue(model.scrollBy(100));
		clock.set(1_000 + Theme.MOTION_MOVE_MS);
		model.layout(W, h);
		assertEquals(0, model.scroll(), "the list doesn't jump back");
	}

	@Test
	void anArrowDoesntTouchASliderTheMouseIsDragging() {
		open("alpha");
		OptionRow size = tabTo(Kind.OPTION, "alpha", "size").row();
		Rect t = size.track();
		model.press(t.right(), t.y() + 2, false);
		tabTo(Kind.OPTION, "alpha", "size");
		assertSame(size, model.sliding(), "Tab doesn't end the drag");
		assertTrue(model.adjust(-1, false));
		assertEquals(150, alpha.options().integer("size"));
		model.drag(t.x());
		assertEquals(50, alpha.options().integer("size"), "the mouse still has it");
	}

	@Test
	void theSameControlHasAnotherTooltipForTheMouse() {
		tabTo(Kind.TOGGLE, "alpha", null);
		Rect r = model.focusRect();
		assertTrue(String.join(" ", model.focusTooltip()).contains("Press Enter"));
		assertTrue(String.join(" ", model.tooltip(r.x() + 2, r.y() + 2)).contains("Click"));
		assertTrue(String.join(" ", model.focusTooltip()).contains("Press Enter"));
	}

	/** A reset glyph goes away with the click on it, so there is nothing left of it to go on from but its option. */
	@Test
	void afterAClickOnAResetGlyphTabGoesOnFromItsOption() {
		open("alpha");
		alpha.options().set("size", 80);
		model.layout(W, H);
		OptionRow size = card("alpha").rows().get(1);
		press(size.reset());
		assertEquals(100, alpha.options().integer("size"));
		Hit h = tab(1);
		assertEquals(Kind.OPTION, h.kind());
		assertEquals("mode", h.row().spec().key());
	}

	@Test
	void afterAClickInACardThatIsShutSinceTabGoesOnFromTheCard() {
		open("alpha");
		press(card("alpha").rows().get(0).control());
		open("alpha"); // shut again
		Hit h = tab(1);
		assertEquals(Kind.TOGGLE, h.kind());
		assertEquals("alpha", h.card().id());
	}

	@Test
	void afterAClickOnAResetGlyphInACardThatIsShutSinceTabGoesOnFromTheCard() {
		open("alpha");
		alpha.options().set("size", 80);
		model.layout(W, H);
		Rect r = card("alpha").rows().get(1).reset();
		model.press(r.x() + 1, r.y() + 1, false);
		open("alpha"); // shut before the next frame: both are gone at once
		Hit h = tab(1);
		assertEquals(Kind.TOGGLE, h.kind());
		assertEquals("alpha", h.card().id());
	}

	@Test
	void afterAClickBesideTheControlsOfACardTabGoesOnFromTheCard() {
		open("alpha");
		Card c = card("alpha");
		model.press(c.box().x() + 1, c.box().bottom() - 1, false);
		model.layout(W, H);
		Hit h = tab(1);
		assertEquals(Kind.TOGGLE, h.kind());
		assertEquals("alpha", h.card().id());
	}

	/** The last alert of a feature is switched off by somebody else: its button goes, and the focus may not stay on nothing. */
	@Test
	void theFocusLeavesATestSoundButtonThatIsGone() {
		FeatureSpec spec = FeatureSpec.of("gamma", "Gamma", "Shouts.", Category.ALERTS, true,
				AlertSounds.soundOption("gamma"), AlertSounds.volumeOption());
		config.register(spec);
		AlertSample[] sample = {new AlertSample(Sigil.KEY, "Gamma up", null, Theme.SUCCESS, Severity.INFO)};
		long[] now = {0};
		model = new ConfigScreenModel(config, Map.of(), Map.of("gamma", o -> sample[0]), Map.of(), Map.of(), null,
				s -> s.length() * 6, UiPrefs.fixed(false, false)).clock(() -> now[0]);
		open("gamma");
		now[0] += 1000;
		model.layout(W, H);
		tabTo(Kind.TEST_SOUND, "gamma", null);
		model.focusNext(-1);
		model.focusNext(1);
		sample[0] = null;
		alpha.toggle(); // any change reads the samples again
		model.layout(W, H);
		assertEquals(Kind.CARD_HEADER, model.focus().kind());
		assertEquals("gamma", model.focus().card().id());
		assertEquals(card("gamma").box().y(), model.focusRect().y());
	}
}
