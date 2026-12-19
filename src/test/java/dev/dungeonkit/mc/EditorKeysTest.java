package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.mc.EditorKeys.Action;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.Test;

/** Keys as the game hands them on: where the key is (scancode) and what it means on the player's layout (keycode). */
class EditorKeysTest {
	private static final int SHIFT = 1;
	private static final int CTRL = InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER;

	private static Action key(int scancode, int keycode, int modifiers) {
		return EditorKeys.action(new KeyEvent(scancode, keycode, modifiers));
	}

	@Test
	void undoAndRedo() {
		assertEquals(Action.UNDO, key(InputConstants.KEY_Z, InputConstants.KEYCODE_Z, CTRL));
		assertEquals(Action.REDO, key(InputConstants.KEY_Z, InputConstants.KEYCODE_Z, CTRL | SHIFT));
		assertEquals(Action.REDO, key(InputConstants.KEY_Y, InputConstants.KEYCODE_Y, CTRL));
		assertEquals(Action.NONE, key(InputConstants.KEY_Z, InputConstants.KEYCODE_Z, 0));
	}

	/** On a German keyboard Z is where Y is on an American one. */
	@Test
	void undoGoesByTheLetterNotThePlace() {
		assertEquals(Action.UNDO, key(InputConstants.KEY_Y, InputConstants.KEYCODE_Z, CTRL));
		assertEquals(Action.REDO, key(InputConstants.KEY_Z, InputConstants.KEYCODE_Y, CTRL));
	}

	@Test
	void plusAndMinusOnSeveralLayouts() {
		assertEquals(Action.LARGER, key(InputConstants.KEY_EQUALS, '=', 0), "American, without Shift");
		assertEquals(Action.LARGER, key(InputConstants.KEY_EQUALS, '=', SHIFT), "American, with Shift");
		assertEquals(Action.SMALLER, key(InputConstants.KEY_MINUS, '-', 0));
		assertEquals(Action.LARGER, key(48, '+', 0), "German");
		assertEquals(Action.SMALLER, key(56, '-', 0), "German");
		assertEquals(Action.LARGER, key(InputConstants.KEY_MINUS, '+', 0), "Swedish: plus is where minus is on an American one");
		assertEquals(Action.LARGER, key(InputConstants.KEY_ADD, 0x40000057, 0), "keypad");
		assertEquals(Action.SMALLER, key(86, 0x40000056, 0), "keypad");
	}

	@Test
	void movingAndPressing() {
		assertEquals(Action.NEXT, key(43, InputConstants.KEYCODE_TAB, 0));
		assertEquals(Action.PREVIOUS, key(43, InputConstants.KEYCODE_TAB, SHIFT));
		assertEquals(Action.ENTER, key(InputConstants.KEY_RETURN, InputConstants.KEYCODE_RETURN, 0));
		assertEquals(Action.ENTER, key(InputConstants.KEY_NUMPADENTER, InputConstants.KEYCODE_NUMPADENTER, 0));
		assertEquals(Action.LEFT, key(80, InputConstants.KEYCODE_LEFT, 0));
		assertEquals(Action.RIGHT, key(79, InputConstants.KEYCODE_RIGHT, SHIFT));
		assertEquals(Action.UP, key(82, InputConstants.KEYCODE_UP, 0));
		assertEquals(Action.DOWN, key(81, InputConstants.KEYCODE_DOWN, 0));
		assertEquals(Action.NONE, key(InputConstants.KEY_A, InputConstants.KEYCODE_A, CTRL));
		assertEquals(Action.NONE, key(41, 27, 0), "Escape is the game's");
	}

	/** S sets the selection small, by the letter; Ctrl+S is not it. */
	@Test
	void sSetsItSmall() {
		assertEquals(Action.SMALL_FORM, key(InputConstants.KEY_S, 'S', 0));
		assertEquals(Action.SMALL_FORM, key(InputConstants.KEY_S, 'S', SHIFT));
		assertEquals(Action.NONE, key(InputConstants.KEY_S, 'S', CTRL));
	}
}
