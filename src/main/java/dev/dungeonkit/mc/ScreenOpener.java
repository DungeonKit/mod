package dev.dungeonkit.mc;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Opens a screen on the next client tick. A client command runs while the chat screen is still open, and the chat
 * screen closes itself right after sending ({@code ChatScreen} sets the screen to {@code null}), which would replace a
 * screen opened directly from the command.
 */
public final class ScreenOpener {
	private static Supplier<? extends Screen> pending;

	private ScreenOpener() {}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(ScreenOpener::onTick);
	}

	public static void openNextTick(Supplier<? extends Screen> screen) {
		pending = screen;
	}

	private static void onTick(Minecraft client) {
		if (pending == null) return;
		Supplier<? extends Screen> s = pending;
		pending = null;
		client.gui.setScreen(s.get());
	}
}
