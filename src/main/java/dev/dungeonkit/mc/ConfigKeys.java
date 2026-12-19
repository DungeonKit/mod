package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Action;
import java.util.function.Supplier;
import net.minecraft.client.input.KeyEvent;

/**
 * Who gets a key on the config screen (docs/DESIGN.md "Keyboard"): first the keyboard focus, then the search box, and what neither
 * has a use for is the game's, which closes the screen on Escape. In the HUD editor a key always means the same
 * ({@link EditorKeys}); here Left, Right, Enter and Escape depend on what the model says.
 */
final class ConfigKeys {
	private ConfigKeys() {}

	/**
	 * Does what the key does.
	 *
	 * @param clipboard asked only for a paste
	 * @return what is left for the screen to do, or {@code null} if the key is the game's
	 */
	static Action press(ConfigScreenModel model, KeyEvent e, Supplier<String> clipboard) {
		boolean word = e.hasControlDown();
		if (e.isCycleFocus()) {
			model.focusNext(e.hasShiftDown() ? -1 : 1);
			return Action.NONE;
		}
		if (e.isUp() || e.isDown()) {
			model.focusCard(e.isUp() ? -1 : 1);
			return Action.NONE;
		}
		if (e.isConfirmation()) return model.enterPressed();
		if (e.isLeft() || e.isRight()) {
			int dir = e.isLeft() ? -1 : 1;
			return used(model.adjust(dir, word) || model.moveCursor(dir, word));
		}
		if (e.isPaste()) return used(model.paste(clipboard.get()));
		return used(switch (e.key()) {
			case InputConstants.KEY_BACKSPACE -> model.backspace(word);
			case InputConstants.KEY_DELETE -> model.deleteForward(word);
			case InputConstants.KEY_HOME -> model.moveCursor(Integer.MIN_VALUE, false);
			case InputConstants.KEY_END -> model.moveCursor(Integer.MAX_VALUE, false);
			case InputConstants.KEY_ESCAPE -> model.clearSearch();
			default -> false;
		});
	}

	private static Action used(boolean used) {
		return used ? Action.NONE : null;
	}
}
