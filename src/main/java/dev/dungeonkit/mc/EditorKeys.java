package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;

/**
 * What a key means in the HUD editor (docs/DESIGN.md "Keyboard"). Beware of the game's two numberings: {@code KEY_*} is a place
 * on the keyboard and belongs to {@link KeyEvent#key()}; {@code KEYCODE_*} is a letter on the player's layout and belongs to
 * {@link KeyEvent#shortcutKey()}.
 */
final class EditorKeys {
	enum Action { NONE, NEXT, PREVIOUS, ENTER, LEFT, RIGHT, UP, DOWN, LARGER, SMALLER, SMALL_FORM, UNDO, REDO }

	/** Vanilla names no constant for the keypad's minus. */
	private static final int KEY_SUBTRACT = InputConstants.KEY_ADD - 1;

	private EditorKeys() {}

	static Action action(KeyEvent e) {
		if (e.isCycleFocus()) return e.hasShiftDown() ? Action.PREVIOUS : Action.NEXT;
		if (e.isConfirmation()) return Action.ENTER;
		if (e.isLeft()) return Action.LEFT;
		if (e.isRight()) return Action.RIGHT;
		if (e.isUp()) return Action.UP;
		if (e.isDown()) return Action.DOWN;
		if (e.hasControlDownWithQuirk()) {
			if (e.shortcutKey() == InputConstants.KEYCODE_Z) return e.hasShiftDown() ? Action.REDO : Action.UNDO;
			if (e.shortcutKey() == InputConstants.KEYCODE_Y) return Action.REDO;
		}
		// '=' is the key with the plus on an American keyboard.
		if (e.shortcutKey() == '+' || e.shortcutKey() == '=' || e.key() == InputConstants.KEY_ADD) return Action.LARGER;
		if (e.shortcutKey() == '-' || e.key() == KEY_SUBTRACT) return Action.SMALLER;
		// GLFW names a letter by its capital.
		if (!e.hasControlDownWithQuirk() && e.shortcutKey() == 'S') return Action.SMALL_FORM;
		return Action.NONE;
	}

	/** Is Enter down right now? A screen that opens while it is held must not take its repeats for a new press. */
	static boolean enterDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_RETURN) || InputConstants.isKeyDown(InputConstants.KEY_NUMPADENTER);
	}
}
