package dev.dungeonkit.core.terminal.board;

import dev.dungeonkit.core.terminal.TerminalSlot;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tiles clicked and not answered yet. A tile is pending from the click until the server changes that slot, a new
 * container opens ({@link #reset}), or {@link #TIMEOUT_MS} pass with no change (a click the server ignored). While
 * pending, another click on it sends nothing: the board never runs ahead of the server.
 */
public final class PendingClicks {
	/** How long a tile waits for the server before it can be clicked again. */
	public static final long TIMEOUT_MS = 500;

	private record Waiting(TerminalSlot before, long since) {}

	private final Map<Integer, Waiting> waiting = new HashMap<>();

	/** The player's click on {@code before} (the slot as the board showed it) was sent at {@code now}. */
	public void clicked(TerminalSlot before, long now) {
		waiting.put(before.index(), new Waiting(before, now));
	}

	/** The container's slots now: a slot that changed is answered. */
	public void update(List<TerminalSlot> slots, long now) {
		Map<Integer, TerminalSlot> byIndex = new HashMap<>();
		for (TerminalSlot s : slots) byIndex.put(s.index(), s);
		for (Iterator<Map.Entry<Integer, Waiting>> it = waiting.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Waiting> e = it.next();
			if (!e.getValue().before().equals(byIndex.get(e.getKey())) || expired(e.getValue(), now)) it.remove();
		}
	}

	/** A new container opened (a server may reopen the terminal after each click). */
	public void reset() {
		waiting.clear();
	}

	/** Whether a click on {@code slot} is still waiting at {@code now}. */
	public boolean pending(int slot, long now) {
		Waiting w = waiting.get(slot);
		return w != null && !expired(w, now);
	}

	/** The slots waiting at {@code now}, for {@link Board#of}. */
	public Set<Integer> slots(long now) {
		waiting.values().removeIf(w -> expired(w, now));
		return Set.copyOf(waiting.keySet());
	}

	private static boolean expired(Waiting w, long now) {
		return now - w.since() >= TIMEOUT_MS;
	}
}
