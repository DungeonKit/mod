package dev.dungeonkit.core.run;

import dev.dungeonkit.core.config.ConfigStore;
import dev.dungeonkit.core.io.JsonFile;
import java.nio.file.Path;

/**
 * Reads and writes the {@link RunLog} through a {@link JsonFile}, like the split bests: a missing file is an empty log, a
 * broken one is kept as {@code <name>.bak} and reported, saves are atomic.
 */
public final class RunLogStore {
	private final JsonFile json;

	public RunLogStore(Path file, ConfigStore.Reporter reporter) {
		this.json = new JsonFile(file, "Run log", reporter);
	}

	public Path file() {
		return json.file();
	}

	public Path backupFile() {
		return json.backupFile();
	}

	public RunLog load() {
		return json.read().map(RunLog::fromJson).orElseGet(RunLog::new);
	}

	/** Writes the log. Failures are reported, never thrown. Returns true on success. */
	public boolean save(RunLog log) {
		return json.write(log.toJson());
	}
}
