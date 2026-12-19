package dev.dungeonkit.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * The closing animation of our screens (docs/DESIGN.md "Motion"). A screen the player closed is closed at once, so it never delays the
 * game getting its input back; {@link HudRenderer} draws what is left of it for a moment while it fades. Any other screen,
 * or a resized window, ends it. Client thread only.
 */
final class LeavingScreen {
	/** A screen that can still be drawn after it was closed. */
	interface Fading {
		/** A mouse position that hits nothing. */
		int NOWHERE = -10_000;

		boolean gone(long nowMs);

		/** Whether the live HUD panels are drawn over it. */
		boolean underPanels();

		void extractLeaving(GuiGraphicsExtractor g);
	}

	private static Fading current;
	private static int width;
	private static int height;

	private LeavingScreen() {}

	static <S extends Screen & Fading> void show(S screen) {
		current = screen;
		width = screen.width;
		height = screen.height;
	}

	/** Called before the live panels ({@code underPanels}) and again after them; draws in the one the screen asks for. */
	static void draw(GuiGraphicsExtractor g, long nowMs, boolean underPanels) {
		if (current == null || current.underPanels() != underPanels) return;
		if (current.gone(nowMs) || Minecraft.getInstance().gui.screen() != null || g.guiWidth() != width
				|| g.guiHeight() != height) {
			current = null;
			return;
		}
		current.extractLeaving(g);
	}
}
