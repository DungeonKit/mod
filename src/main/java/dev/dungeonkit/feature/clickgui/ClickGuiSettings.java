package dev.dungeonkit.feature.clickgui;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;

/**
 * "ClickGUI" (docs/DESIGN.md "ClickGUI"): whether {@code /dk} and the key open the ClickGUI (on) or the classic settings
 * screen (off), and each of its fancy parts on its own. A setting like any other, so both front ends show it: the classic
 * screen as a card in General, the ClickGUI as a module of its General panel. Draws nothing by itself.
 */
public final class ClickGuiSettings {
	public static final String BLUR = "blur";
	public static final String ANIMATIONS = "animations";
	public static final String GLOW = "glow";
	public static final String SOUNDS = "sounds";
	public static final String REMEMBER = "remember";

	public static final FeatureSpec SPEC = FeatureSpec.of("click_gui", "ClickGUI",
			"Opens the settings as draggable panels; off opens the classic screen.", Category.GENERAL, true,
			OptionSpec.bool(BLUR, "Background blur", "Softens the world behind the panels, so their text stands clear of a busy room.", true),
			OptionSpec.bool(ANIMATIONS, "Animations", "Eases panels in and modules open; Reduce motion stops it too.", true),
			OptionSpec.bool(GLOW, "Accent glow", "Lights up the edge of the panel under the mouse.", true),
			OptionSpec.bool(SOUNDS, "Click sound", "Plays a soft click when a module is switched.", true),
			OptionSpec.bool(REMEMBER, "Remember places", "Keeps moved and folded panels where you left them.", true));

	private final FeatureSettings settings;

	public ClickGuiSettings(Config config) {
		this.settings = config.register(SPEC);
	}

	/** {@code /dk} opens the ClickGUI; off, the classic screen. */
	public boolean enabled() {
		return settings.enabled();
	}

	public boolean blur() {
		return settings.options().bool(BLUR);
	}

	public boolean animations() {
		return settings.options().bool(ANIMATIONS);
	}

	public boolean glow() {
		return settings.options().bool(GLOW);
	}

	public boolean sounds() {
		return settings.options().bool(SOUNDS);
	}

	public boolean remember() {
		return settings.options().bool(REMEMBER);
	}
}
