package dev.dungeonkit.ui;

import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import java.util.LinkedHashMap;
import java.util.Map;

/** Where the game draws its own HUD on a screen of {@code w}×{@code h} GUI px, for the layout tests. */
public final class VanillaHud {
	private VanillaHud() {
	}

	/** 182 px hotbar; XP, hearts, hunger and armour above it (armour starts 49 px up). */
	public static Rect hotbar(int w, int h) {
		return new Rect(w / 2 - 91, h - 49, 182, 49);
	}

	public static Rect crosshair(int w, int h) {
		return new Rect((w - 15) / 2, (h - 15) / 2, 15, 15);
	}

	/** One bar's name and bar, centred. */
	public static Rect bossBar(int w) {
		return new Rect(w / 2 - 91, 0, 182, 17);
	}

	/** The unfocused chat at default chat settings. */
	public static Rect chat(int h) {
		return new Rect(0, h - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90);
	}

	/** All four by name. */
	public static Map<String, Rect> all(int w, int h) {
		Map<String, Rect> game = new LinkedHashMap<>();
		game.put("hotbar", hotbar(w, h));
		game.put("crosshair", crosshair(w, h));
		game.put("boss bar", bossBar(w));
		game.put("chat", chat(h));
		return game;
	}

	public static boolean overlap(Rect a, Rect b) {
		return a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom();
	}
}
