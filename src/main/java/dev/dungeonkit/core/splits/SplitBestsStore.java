package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.config.ConfigStore;
import dev.dungeonkit.core.io.JsonFile;
import java.nio.file.Path;

/**
 * Reads and writes {@link SplitBests} through a {@link JsonFile}, like {@link ConfigStore}: a missing file is empty, a
 * broken one is kept as {@code <name>.bak} and reported (bests are never silently thrown away), saves are atomic.
 */
public final class SplitBestsStore {
	private final JsonFile json;
	private boolean reported;
	private boolean unreadable;

	public SplitBestsStore(Path file, ConfigStore.Reporter reporter) {
		this.json = new JsonFile(file, "Split bests", (message, cause) -> {
			reported = true;
			reporter.report(message, cause);
		});
	}

	public Path file() {
		return json.file();
	}

	public Path backupFile() {
		return json.backupFile();
	}

	public SplitBests load() {
		reported = false;
		SplitBests bests = json.read().map(SplitBests::fromJson).orElseGet(SplitBests::new);
		unreadable = reported;
		return bests;
	}

	/** Whether {@link #load} found a file it couldn't read, so that the bests start empty. */
	public boolean unreadable() {
		return unreadable;
	}

	/** Writes the bests. Failures are reported, never thrown. Returns true on success. */
	public boolean save(SplitBests bests) {
		return json.write(bests.toJson());
	}
}
