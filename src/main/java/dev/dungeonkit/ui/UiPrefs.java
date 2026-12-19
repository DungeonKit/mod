package dev.dungeonkit.ui;

import dev.dungeonkit.core.config.Config;

/** The two global display preferences every component honours (docs/DESIGN.md "Colour", "Motion"). Read live, every call. */
public interface UiPrefs {
	/** Every animation becomes an instant change. */
	boolean reduceMotion();

	/** Success/danger swap to blue/orange and gain ▲/▼ glyphs. */
	boolean colourblind();

	/** Backed by the config's global options, so a change applies on the next frame. */
	static UiPrefs of(Config config) {
		return new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return config.global().bool(Config.REDUCE_MOTION);
			}

			@Override
			public boolean colourblind() {
				return config.global().bool(Config.COLOURBLIND);
			}
		};
	}

	/** {@code prefs} for what is on the HUD: there the theme can switch motion off, too ({@link Look#motion}). Menus keep theirs. */
	static UiPrefs hud(UiPrefs prefs) {
		return new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return prefs.reduceMotion() || !Look.current().motion();
			}

			@Override
			public boolean colourblind() {
				return prefs.colourblind();
			}
		};
	}

	/** Fixed values, for previews and tests. */
	static UiPrefs fixed(boolean reduceMotion, boolean colourblind) {
		return new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return reduceMotion;
			}

			@Override
			public boolean colourblind() {
				return colourblind;
			}
		};
	}
}
