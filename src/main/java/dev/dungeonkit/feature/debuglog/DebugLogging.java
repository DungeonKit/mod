package dev.dungeonkit.feature.debuglog;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;

/**
 * "Debug logging": writes every raw chat, sidebar and tab-list line to the game log, so real Hypixel samples can be
 * captured for the parser fixtures. Off by default.
 */
public final class DebugLogging {
	public static final FeatureSpec SPEC = FeatureSpec.of("debug_logging", "Debug logging",
			"Writes raw chat, sidebar and tab lines to the game log.", Category.GENERAL, false);

	private final FeatureSettings settings;

	public DebugLogging(Config config) {
		this.settings = config.register(SPEC);
	}

	public boolean enabled() {
		return settings.enabled();
	}
}
