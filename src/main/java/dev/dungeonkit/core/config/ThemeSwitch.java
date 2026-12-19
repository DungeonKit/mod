package dev.dungeonkit.core.config;

/**
 * Notices that the theme changed, by any way (the picker, {@code /dk set theme}, {@code /dk reset}), so that the glue can offer
 * the new theme's defaults ({@link ThemeDefaults}) once. Asked each tick, so the offer comes after a command's own answer, and a
 * switch there and back within one tick is none. Client thread only.
 */
public final class ThemeSwitch {
	private final Config config;
	private String told;

	/** Takes the theme set now (the file is loaded by then) as the one nothing needs to be said about. */
	public ThemeSwitch(Config config) {
		this.config = config;
		this.told = current();
	}

	/** True once when the theme is another than at the last call. */
	public boolean takeSwitch() {
		String now = current();
		if (now.equals(told)) return false;
		told = now;
		return true;
	}

	private String current() {
		return config.global().themeId(Config.THEME);
	}
}
