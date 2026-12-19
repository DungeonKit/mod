package dev.dungeonkit.core.config;

import com.google.gson.JsonObject;
import dev.dungeonkit.core.io.JsonFile;
import java.nio.file.Path;

/**
 * Reads and writes {@link Config} through a {@link JsonFile}: a broken file never throws, it is kept as
 * {@code <name>.bak} and the config falls back to defaults; saves are atomic.
 */
public final class ConfigStore {
	/** Where problems go (the mc layer logs them). */
	public interface Reporter extends JsonFile.Reporter {}

	private final JsonFile json;

	public ConfigStore(Path file, Reporter reporter) {
		this.json = new JsonFile(file, "Config", reporter);
	}

	public Path file() {
		return json.file();
	}

	public Path backupFile() {
		return json.backupFile();
	}

	/** Loads the file into {@code config}. A missing or blank file leaves defaults; a broken one is backed up first. */
	public void load(Config config) {
		config.read(json.read().orElseGet(JsonObject::new));
	}

	/** Writes the config. Failures are reported, never thrown. Returns true on success. */
	public boolean save(Config config) {
		return json.write(config.toJson());
	}
}
