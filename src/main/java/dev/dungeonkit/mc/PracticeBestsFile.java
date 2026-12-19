package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.io.JsonFile;
import dev.dungeonkit.core.terminal.practice.PracticeBests;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Terminal practice bests in {@code config/dungeonkit-practice.json}, next to the config: read when first asked for, saved
 * after each new best. A broken file is kept as a backup and reported, as the split bests are.
 */
public final class PracticeBestsFile {
	private static PracticeBestsFile instance;

	private final JsonFile json;
	private final PracticeBests bests;

	private PracticeBestsFile(JsonFile json) {
		this.json = json;
		this.bests = json.read().map(PracticeBests::fromJson).orElseGet(PracticeBests::new);
	}

	/** The one file, read on first use. */
	public static PracticeBestsFile get() {
		if (instance == null) {
			instance = new PracticeBestsFile(new JsonFile(
					FabricLoader.getInstance().getConfigDir().resolve("dungeonkit-practice.json"), "Practice bests",
					(message, cause) -> DungeonKit.LOG.warn(message, cause)));
		}
		return instance;
	}

	public PracticeBests bests() {
		return bests;
	}

	/** False if the bests couldn't be written; the log has the reason. */
	public boolean save() {
		return json.write(bests.toJson());
	}
}
