package dev.dungeonkit.core.deaths;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;

/**
 * Who died in a run, to what and when, from the chat lines. The tab list knows about deaths too, but shows them at another
 * moment, so counting both would count a death twice.
 *
 * <p>The log of a run stays readable after it, through the hub and the next lobby, until the next run starts. Leaving and
 * coming back to a run that isn't over keeps it: same floor, and the run time has gone on. Deaths nobody here saw (before
 * joining late, or while away) are not made up; {@link #gaps} says that there may be some.
 *
 * <p>It may know fewer deaths than {@link DungeonState#deaths()}, which is what the score uses. Client thread only.
 */
public final class DeathLog {
	private static final String YOU = "You";

	/**
	 * @param player  the real name, also for the local player ("You" only while that name is unknown)
	 * @param cause   as Hypixel words it: a mob ("Wither Skeleton") or what happened ("fell into the void", "died")
	 * @param seconds run time, empty while the sidebar hadn't shown it yet
	 */
	public record Death(String player, String cause, OptionalInt seconds) {}

	private final Supplier<String> localPlayer;
	private final List<Death> deaths = new ArrayList<>();
	/** The last state of the run the log is about; {@code null} before the first one. */
	private DungeonState run;
	private boolean running;
	private boolean gaps;
	private int version;

	/** @param localPlayer the player's own username; may give {@code null} */
	public DeathLog(Supplier<String> localPlayer) {
		this.localPlayer = localPlayer;
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon() || s.phase() == RunPhase.LOBBY) {
			if (running) version++;
			running = false;
			return;
		}
		if (running ? RunBoundary.newRun(run, s) : !RunBoundary.backIn(run, s)) {
			deaths.clear();
			gaps = !RunBoundary.freshStart(s);
			version++;
		} else if (!running) {
			gaps = true;
			version++;
		}
		running = true;
		run = s;
	}

	/** Every parsed chat event, after the state it led to. */
	public void onChat(ChatEvent event) {
		if (!(event instanceof ChatEvent.PlayerDied died) || !running || !run.runActive()) return;
		String you = localPlayer.get();
		String player = died.player().equals(YOU) && you != null ? you : died.player();
		deaths.add(new Death(player, died.cause(), run.elapsedSeconds()));
		version++;
	}

	/** Oldest first. */
	public List<Death> deaths() {
		return List.copyOf(deaths);
	}

	/** How often {@code player} died in the run that is on; 0 between runs, when the party may be another one. */
	public int count(String player) {
		if (!running) return 0;
		int n = 0;
		for (Death d : deaths) if (d.player().equals(player)) n++;
		return n;
	}

	/** Whether there is a run to tell about. */
	public boolean seenRun() {
		return run != null;
	}

	/** Whether that run is still on, its score screen included. */
	public boolean running() {
		return running;
	}

	/** Whether part of the run wasn't seen, so deaths may be missing. */
	public boolean gaps() {
		return gaps;
	}

	public boolean isLocal(Death d) {
		return d.player().equals(YOU) || d.player().equals(localPlayer.get());
	}

	/** Moves whenever {@link #count} may answer differently. */
	public int version() {
		return version;
	}
}
