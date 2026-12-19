package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ConfigStore;
import net.fabricmc.loader.api.FabricLoader;

/** Binds the config to {@code config/dungeonkit.json}: loads it at init and saves after every change. */
public final class ConfigFile {
	private ConfigFile() {}

	public static void bind(Config config) {
		ConfigStore store = new ConfigStore(FabricLoader.getInstance().getConfigDir().resolve("dungeonkit.json"),
				(message, cause) -> DungeonKit.LOG.warn(message, cause));
		store.load(config);
		config.addListener(() -> store.save(config));
		DungeonKit.LOG.info("Config loaded from {}", store.file());
	}
}
