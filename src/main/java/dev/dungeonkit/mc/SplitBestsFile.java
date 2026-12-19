package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitBestsStore;
import net.fabricmc.loader.api.FabricLoader;

/** Split personal bests in {@code config/dungeonkit-splits.json}, next to the config: loaded at init, saved on change. */
public final class SplitBestsFile {
	private final SplitBestsStore store;
	private final SplitBests bests;

	private SplitBestsFile(SplitBestsStore store, SplitBests bests) {
		this.store = store;
		this.bests = bests;
	}

	public static SplitBestsFile load() {
		SplitBestsStore store = new SplitBestsStore(
				FabricLoader.getInstance().getConfigDir().resolve("dungeonkit-splits.json"),
				(message, cause) -> DungeonKit.LOG.warn(message, cause));
		return new SplitBestsFile(store, store.load());
	}

	public SplitBests bests() {
		return bests;
	}

	/** Whether there was a file that couldn't be read. */
	public boolean unreadable() {
		return store.unreadable();
	}

	/** False if the bests couldn't be written; the log has the reason. */
	public boolean save() {
		return store.save(bests);
	}
}
