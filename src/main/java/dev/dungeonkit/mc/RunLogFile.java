package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.run.FinishedRun;
import dev.dungeonkit.core.run.LastRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.run.RunLogStore;
import net.fabricmc.loader.api.FabricLoader;

/** The run log in {@code config/dungeonkit-runs.json}, next to the config: loaded at init, saved when a run ends. */
public final class RunLogFile implements LastRun.Listener {
	private final RunLogStore store;
	private final RunLog log;

	private RunLogFile(RunLogStore store, RunLog log) {
		this.store = store;
		this.log = log;
	}

	public static RunLogFile load() {
		RunLogStore store = new RunLogStore(FabricLoader.getInstance().getConfigDir().resolve("dungeonkit-runs.json"),
				(message, cause) -> DungeonKit.LOG.warn(message, cause));
		return new RunLogFile(store, store.load());
	}

	public RunLog log() {
		return log;
	}

	@Override
	public void ended(FinishedRun run, boolean again) {
		if (log.record(run, System.currentTimeMillis(), again)) store.save(log);
	}
}
