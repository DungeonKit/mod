package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.DungeonKit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * The key that opens the settings like {@code /dk} (docs/DESIGN.md "ClickGUI"): the ClickGUI, or the classic screen
 * while "ClickGUI" is off. Right Shift by default (vanilla binds nothing to it; sneak is the left one); the player can
 * change or clear it in the game's Controls under "DungeonKit". Only opens from the game itself, never over a screen.
 */
public final class SettingsKey {
	private SettingsKey() {
	}

	public static void register(Runnable openSettings) {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, "main"));
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dungeonkit.settings", InputConstants.KEY_RSHIFT, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			boolean pressed = false;
			while (key.consumeClick()) pressed = true;
			if (pressed && screenFree(client)) openSettings.run();
		});
	}

	private static boolean screenFree(Minecraft client) {
		return client.gui.screen() == null;
	}
}
