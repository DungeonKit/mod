package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Action;
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import java.util.Map;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Who gets a key on the config screen: the focus, then the search, then the game (docs/DESIGN.md "Keyboard"). */
class ConfigKeysTest {
	private static final int W = 400, H = 800;
	private static final int SHIFT = 1, CTRL = 64, PASTE = InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER;
	private static final int TAB = 43, LEFT = 80, RIGHT = 79, UP = 82, DOWN = 81;

	private FeatureSettings alpha;
	private ConfigScreenModel model;
	private String clipboard;

	@BeforeEach
	void setUp() {
		Config config = new Config();
		alpha = config.register(FeatureSpec.of("alpha", "Alpha timer", "Counts the alpha phase.", Category.RUN_INFO, true,
				OptionSpec.range("size", "Size", "How big it is.", 100, 50, 150, "%")));
		model = new ConfigScreenModel(config, Map.of(), s -> s.length() * 6, UiPrefs.fixed(true, false));
		model.selectCategory(Category.RUN_INFO);
		model.layout(W, H);
		clipboard = null;
	}

	private Action key(int scancode, int modifiers) {
		return key(scancode, 0, modifiers);
	}

	private Action key(int scancode, int keycode, int modifiers) {
		Action a = ConfigKeys.press(model, new KeyEvent(scancode, keycode, modifiers), () -> {
			assertNotNull(clipboard, "only a paste may read the clipboard");
			return clipboard;
		});
		model.layout(W, H);
		return a;
	}

	private void search(String text) {
		text.codePoints().forEach(model::type);
		model.layout(W, H);
	}

	/** Tabs to {@code kind}. */
	private void tabTo(Kind kind) {
		for (int i = 0; i < 50; i++) {
			assertSame(Action.NONE, key(TAB, 0));
			if (model.focus().kind() == kind) return;
		}
		throw new AssertionError("never reached " + kind);
	}

	@Test
	void tabGoesForwardAndWithShiftBack() {
		assertSame(Action.NONE, key(TAB, 0));
		Hit first = model.focus();
		assertEquals(Kind.SIDEBAR, first.kind());
		assertSame(Action.NONE, key(TAB, 0));
		assertFalse(first.equals(model.focus()));
		assertSame(Action.NONE, key(TAB, SHIFT));
		assertEquals(first, model.focus());
	}

	@Test
	void upAndDownGoFromCardToCardAlsoInASearch() {
		search("alpha");
		assertSame(Action.NONE, key(DOWN, 0));
		assertEquals(Kind.CARD_HEADER, model.focus().kind());
		assertSame(Action.NONE, key(DOWN, 0));
		assertEquals(Kind.EDIT_HUD, model.focus().kind());
		assertSame(Action.NONE, key(UP, 0));
		assertEquals("alpha", model.focus().card().id());
		assertEquals("alpha", model.query());
	}

	@Test
	void enterIsTheGamesWithoutFocusAndPressesWhatHasIt() {
		assertNull(key(InputConstants.KEY_RETURN, 0));
		tabTo(Kind.TOGGLE);
		assertSame(Action.NONE, key(InputConstants.KEY_RETURN, 0));
		assertFalse(alpha.enabled());
		assertSame(Action.NONE, key(InputConstants.KEY_RETURN, 0));
		assertFalse(alpha.enabled(), "still held");
		model.enterHeld(false);
		key(InputConstants.KEY_NUMPADENTER, 0);
		assertTrue(alpha.enabled());
	}

	@Test
	void whatTheScreenHasToDoComesBack() {
		tabTo(Kind.EDIT_HUD);
		assertSame(Action.OPEN_HUD_EDITOR, key(InputConstants.KEY_RETURN, 0));
		model.enterHeld(false);
		tabTo(Kind.DONE);
		assertSame(Action.CLOSE, key(InputConstants.KEY_RETURN, 0));
	}

	@Test
	void leftAndRightAreTheFocusesBeforeTheyAreTheSearchs() {
		search("alpha");
		assertSame(Action.NONE, key(LEFT, 0));
		assertEquals(4, model.searchCursor());
		tabTo(Kind.TOGGLE);
		assertSame(Action.NONE, key(LEFT, 0));
		assertFalse(alpha.enabled());
		assertEquals(4, model.searchCursor());
		assertSame(Action.NONE, key(RIGHT, 0));
		assertTrue(alpha.enabled());
		tabTo(Kind.DONE);
		assertSame(Action.NONE, key(LEFT, 0));
		assertEquals(3, model.searchCursor(), "Done has no use for it");
	}

	@Test
	void ctrlMakesBiggerSteps() {
		search("alpha timer");
		assertSame(Action.NONE, key(LEFT, CTRL));
		assertEquals(6, model.searchCursor());
		assertSame(Action.NONE, key(RIGHT, CTRL));
		assertEquals(11, model.searchCursor());
		model.toggleExpanded("alpha");
		model.layout(W, H);
		tabTo(Kind.OPTION);
		key(RIGHT, 0);
		assertEquals(101, alpha.options().integer("size"));
		key(RIGHT, CTRL);
		assertEquals(111, alpha.options().integer("size"));
		key(LEFT, CTRL);
		assertEquals(101, alpha.options().integer("size"));
	}

	@Test
	void theSearchIsEditedAtItsCursor() {
		search("alpha timer");
		assertSame(Action.NONE, key(InputConstants.KEY_HOME, 0));
		assertEquals(0, model.searchCursor());
		assertSame(Action.NONE, key(InputConstants.KEY_DELETE, 0));
		assertEquals("lpha timer", model.query());
		assertSame(Action.NONE, key(InputConstants.KEY_DELETE, CTRL));
		assertEquals("timer", model.query());
		assertSame(Action.NONE, key(InputConstants.KEY_END, 0));
		assertEquals(5, model.searchCursor());
		assertSame(Action.NONE, key(InputConstants.KEY_BACKSPACE, 0));
		assertEquals("time", model.query());
		assertSame(Action.NONE, key(InputConstants.KEY_BACKSPACE, CTRL));
		assertEquals("", model.query());
	}

	@Test
	void pasteGoesByTheLetterOnThePlayersLayout() {
		clipboard = "alpha";
		assertSame(Action.NONE, key(InputConstants.KEY_A, 'v', PASTE));
		assertEquals("alpha", model.query());
		clipboard = null;
		assertNull(key(InputConstants.KEY_V, 'm', PASTE), "V is elsewhere on this layout");
		assertNull(key(InputConstants.KEY_V, 'v', 0), "the letter comes as a typed character");
	}

	@Test
	void escapeClearsTheSearchFirstAndThenBelongsToTheGame() {
		search("alpha");
		assertSame(Action.NONE, key(InputConstants.KEY_ESCAPE, 0));
		assertEquals("", model.query());
		assertNull(key(InputConstants.KEY_ESCAPE, 0));
	}

	@Test
	void withNothingToDoAKeyIsTheGames() {
		for (int k : new int[] {LEFT, RIGHT, InputConstants.KEY_HOME, InputConstants.KEY_END, InputConstants.KEY_BACKSPACE,
				InputConstants.KEY_DELETE, InputConstants.KEY_A, InputConstants.KEY_SPACE}) {
			assertNull(key(k, 0), "key " + k);
		}
		assertSame(Hit.NONE, model.focus());
	}
}
