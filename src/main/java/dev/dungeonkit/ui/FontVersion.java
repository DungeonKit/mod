package dev.dungeonkit.ui;

/**
 * Which set of glyphs is in use, so that a width measured once is measured again after the player changes the font: a
 * resource pack, "Force Unicode Font" or the Japanese variants. The game keeps the same font object through all of them
 * and only tells its own font manager, so {@code FontManagerMixin} passes it on. Render thread only.
 */
public final class FontVersion {
	private FontVersion() {}

	private static Object current = new Object();

	/** Another object after every change; compare with {@code ==}. */
	public static Object current() {
		return current;
	}

	/** Every width measured so far may be wrong now. */
	public static void changed() {
		current = new Object();
	}
}
