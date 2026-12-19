package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Action;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What stands round the cards of the settings screen: search text and its cursor, scrollbar, empty list; and the Enter key. */
class ConfigChromeTest {
	private FeatureSettings alpha;
	private ConfigScreenModel model;

	@BeforeEach
	void setUp() {
		Config config = new Config();
		alpha = config.register(FeatureSpec.of("alpha", "Alpha timer", "Counts.", Category.RUN_INFO, true));
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(true, false));
		model.layout(480, 270);
	}

	private void type(String s) {
		for (char c : s.toCharArray()) assertTrue(model.type(c));
		model.layout(480, 270);
	}

	/** The cursor with its pixel, from the left edge of the room for the text. */
	private void cursorInSight(String when) {
		int left = model.searchCaretLine(); // what the screen draws
		assertTrue(left >= 0 || model.searchCursor() == 0, when + ": " + left);
		assertTrue(left + 1 <= model.searchText().w(), when + ": " + left + " in " + model.searchText());
	}

	@Test
	void theCursorOfALongSearchStaysInSight() {
		for (int i = 0; i < ConfigScreenModel.MAX_QUERY; i++) {
			type("w");
			cursorInSight("typed " + (i + 1));
		}
		int atEnd = model.searchShift();
		assertTrue(atEnd > 0);
		assertTrue(model.moveCursor(-1, false));
		assertEquals(atEnd, model.searchShift(), "the text only moves when the cursor would leave the box");
		while (model.moveCursor(-1, false)) cursorInSight("left to " + model.searchCursor());
		assertEquals(0, model.searchShift());
		while (model.moveCursor(1, false)) cursorInSight("right to " + model.searchCursor());
		assertEquals(atEnd, model.searchShift());
		while (model.backspace(false)) {
			cursorInSight("deleted to " + model.query().length());
			int end = model.query().length() * 6 + 2 - model.searchShift();
			assertTrue(model.searchShift() == 0 || end >= model.searchText().w(), "no empty room while text is hidden");
		}
		assertEquals(0, model.searchShift());
	}

	@Test
	void theCursorStaysInSightWhenTheWindowGetsNarrower() {
		type("w".repeat(ConfigScreenModel.MAX_QUERY));
		cursorInSight("wide");
		model.layout(260, 240);
		cursorInSight("narrow");
	}

	/** In the new font only the letters are wider, so the box stays as it is. */
	@Test
	void theCursorFollowsTheFontAlsoInABoxOfTheSameSize() {
		int[] letter = {6};
		model = new ConfigScreenModel(new Config(), Map.of(), s -> s.startsWith("w") ? s.length() * letter[0] : s.length() * 6,
				UiPrefs.fixed(true, false));
		type("ww");
		assertEquals(12, model.searchCaretX());
		letter[0] = 7;
		FontVersion.changed();
		model.layout(480, 270);
		assertEquals(14, model.searchCaretX());
	}

	@Test
	void aShortSearchDoesNotMove() {
		type("alpha");
		assertEquals(0, model.searchShift());
		assertEquals(30, model.searchCaretX());
	}

	@Test
	void theSearchTextEndsAtTheClearButton() {
		assertEquals(model.search().right() - Theme.PAD_X, model.searchText().right());
		type("a");
		assertEquals(model.searchClear().x(), model.searchText().right());
		assertEquals(model.search().x() + ConfigLayout.SEARCH_TEXT_X, model.searchText().x());
	}

	@Test
	void aWindowWithoutRoomForTheSearchBoxHasNone() {
		type("abc");
		for (int w = 0; w < 320; w++) {
			model.layout(w, 240);
			Rect s = model.search(), text = model.searchText(), clear = model.searchClear();
			model.searchShift();
			assertTrue(text.w() >= 0 && clear.x() >= s.x() && clear.right() <= s.right(), w + ": " + clear + " in " + s);
			if (s.w() > 0) assertTrue(text.right() <= clear.x() && text.x() + text.w() <= s.right(), "" + w);
			else assertTrue(model.hit(s.x() - 1, s.y() + 2).kind() != Kind.SEARCH_CLEAR, w + ": nothing to press there");
		}
	}

	@Test
	void theScrollbarShowsWhereTheListIs() {
		model.layout(480, 800);
		assertNull(model.scrollThumb(), "everything fits");
		model.layout(480, 130);
		Rect list = model.list(), top = model.scrollThumb();
		assertNotNull(top);
		assertEquals(list.y(), top.y());
		assertEquals(list.right(), top.right());
		assertTrue(top.h() >= Math.min(Theme.LINE_HEIGHT, list.h()) && top.h() < list.h());
		model.scrollBy(-100);
		model.layout(480, 130);
		assertEquals(list.bottom(), model.scrollThumb().bottom());
		for (int h = 0; h < 130; h++) {
			model.layout(480, h);
			Rect t = model.scrollThumb();
			if (t != null) assertTrue(t.y() >= model.list().y() && t.bottom() <= model.list().bottom(), h + ": " + t);
		}
	}

	@Test
	void theMessageOfAnEmptyListStaysInTheList() {
		for (int w : new int[] {320, 427, 480}) {
			model.clearSearch();
			type("w".repeat(ConfigScreenModel.MAX_QUERY));
			model.layout(w, 240);
			String m = model.emptyMessage();
			assertTrue(m.length() * 6 <= model.list().w(), w + ": " + m);
			assertTrue(m.startsWith("No settings match \"w") && m.endsWith("\""), m);
		}
	}

	@Test
	void aHeldEnterPressesOnce() {
		assertNull(model.enterPressed(), "nothing has the focus, so the key is somebody else's");
		do model.focusNext(1); while (model.focus().kind() != Kind.TOGGLE);
		assertEquals(Action.NONE, model.enterPressed());
		assertEquals(Action.NONE, model.enterPressed());
		assertTrue(!alpha.enabled(), "the repeats of the key don't count");
		model.enterHeld(false);
		model.enterPressed();
		assertTrue(alpha.enabled());
	}

	/** Back from the HUD editor, whose Done was pressed with Enter, with the focus still on "HUD editor". */
	@Test
	void anEnterHeldSinceTheScreenBeforeDoesNotPress() {
		do model.focusNext(1); while (model.focus().kind() != Kind.EDIT_HUD);
		model.enterHeld(true);
		assertEquals(Action.NONE, model.enterPressed());
		model.enterHeld(false);
		assertEquals(Action.OPEN_HUD_EDITOR, model.enterPressed());
	}

	@Test
	void theGeneralCardIsNotNamedTwiceInItsTooltip() {
		var c = model.cards().get(0);
		assertEquals("Hide these settings", String.join(" ", model.tooltip(c.titleX(), c.headerY())));
	}
}
