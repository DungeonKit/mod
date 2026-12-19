package dev.dungeonkit.core.life;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cooldowns of the items that saved the player in this run ({@link SecondLife}). The clock is the caller's, in
 * milliseconds; on a lagging server it can be ahead of the game by the lag.
 *
 * <p>Everything is forgotten when the run is over, when another begins and on leaving the dungeon (a world change looks
 * the same: the tracker goes outside first). Nobody has seen yet whether a cooldown survives that, NoammAddons starts
 * over too, and a row that says "wait" for an item that is ready would be worse than none. The way into the boss room is
 * no world change, so the boss fight keeps the cooldowns of the clear.
 */
public final class SecondLifeTimers {
	private static final SecondLife[] ITEMS = SecondLife.values();

	private DungeonState fed;
	private final boolean[] cooling = new boolean[ITEMS.length];
	private final long[] savedAt = new long[ITEMS.length];

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		boolean active = s != null && s.runActive();
		if (!active || fed != null && RunBoundary.newRun(fed, s)) {
			for (SecondLife item : ITEMS) cooling[item.ordinal()] = false;
		}
		fed = active ? s : null;
	}

	/** Returns the item that was just used, if {@code event} says so. A second use starts its cooldown again. */
	public Optional<SecondLife> onChat(ChatEvent event, long now) {
		if (fed == null || !(event instanceof ChatEvent.LifeSaved saved)) return Optional.empty();
		cooling[saved.by().ordinal()] = true;
		savedAt[saved.by().ordinal()] = now;
		return Optional.of(saved.by());
	}

	/** The items that became ready since the last call, each once. Call it every tick. */
	public List<SecondLife> tick(long now) {
		List<SecondLife> ready = List.of();
		for (SecondLife item : ITEMS) {
			if (!cooling[item.ordinal()] || secondsLeft(item, now) > 0) continue;
			cooling[item.ordinal()] = false;
			if (ready.isEmpty()) ready = new ArrayList<>(ITEMS.length);
			ready.add(item);
		}
		return ready;
	}

	/** Whole seconds until {@code item} can save you again, rounded up; 0 when it can, as far as we know. */
	public int secondsLeft(SecondLife item, long now) {
		return left(item, item.cooldownSeconds(), now);
	}

	/** Whole seconds you still can't die after {@code item} saved you, rounded up; 0 when you can. */
	public int safeSecondsLeft(SecondLife item, long now) {
		return left(item, item.safeSeconds(), now);
	}

	private int left(SecondLife item, int seconds, long now) {
		if (!cooling[item.ordinal()]) return 0;
		return (int) Math.max(0, Math.ceilDiv(savedAt[item.ordinal()] + seconds * 1_000L - now, 1_000L));
	}
}
