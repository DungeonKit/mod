package dev.dungeonkit.core.puzzle.blaze;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * "Higher or Lower": the room's blazes must die in health order, lowest first or highest first. This tracks the
 * blazes the {@code mc} layer sees (one {@link #scan} every {@link #RESCAN_TICKS} ticks), works out which ones died,
 * and names the next blaze and the one after it.
 *
 * <p><b>Which order.</b> How the room tells you is unverified, so it is learned from the first kill: if the blazes
 * that died first are the lowest of the room it is {@link Order#LOWEST_FIRST}, if they are the highest
 * {@link Order#HIGHEST_FIRST}. Until then the order is unknown and both ends ({@link #lowest()}, {@link #highest()})
 * are offered; nothing is guessed. A kill that fits neither end marks the run {@link #outOfOrder()}.
 *
 * <p><b>Kills vs. flicker.</b> A blaze missing from a scan counts as killed only if its last known spot is within
 * {@link #SURE_RANGE} of the player now; farther away it may just be out of range, so it stays alive at its last
 * spot. A "killed" blaze that shows up again (same entity id) is alive after all: an order learned from its kill is
 * forgotten, and "out of order" it caused is taken back.
 */
public final class HigherOrLower {
	/** Ticks between scans. */
	public static final int RESCAN_TICKS = 5;
	/**
	 * Blocks around the player the {@code mc} layer searches for blaze name tags: the room is 31 blocks across, so
	 * every blaze in it is known from the door on (NoammAddons reads all loaded blazes).
	 */
	public static final double SEARCH_RADIUS = 32;
	/** A blaze that vanishes this close to the player died; farther away it may only have left range. */
	public static final double SURE_RANGE = 16;

	public enum Order {
		LOWEST_FIRST, HIGHEST_FIRST
	}

	/** One blaze in a scan: its entity id, max health (the sort key) and where its body is (feet, world blocks). */
	public record Blaze(int id, long health, double x, double y, double z) {}

	/** Ascending health; ties by entity id so the order never flips between scans. */
	static final Comparator<Blaze> BY_HEALTH = Comparator.comparingLong(Blaze::health).thenComparingInt(Blaze::id);

	private final Map<Integer, Blaze> alive = new LinkedHashMap<>();
	private final Map<Integer, Blaze> killed = new LinkedHashMap<>();
	private final List<Blaze> sorted = new ArrayList<>();
	private final Set<Integer> seen = new HashSet<>();
	private Order order;
	/** The kills that decided {@link #order}; if one of them comes back the order is forgotten. */
	private final Set<Integer> decidingKills = new HashSet<>();
	/** Each wrong kill: the blazes that died in that scan. One of them coming back takes the fault back. */
	private final List<Set<Integer>> faults = new ArrayList<>();
	private int present;
	private int version;

	/** Forgets the room (left it, puzzle done, new run). */
	public void reset() {
		if (alive.isEmpty() && killed.isEmpty() && present == 0 && order == null && faults.isEmpty()) return;
		alive.clear();
		killed.clear();
		sorted.clear();
		order = null;
		decidingKills.clear();
		faults.clear();
		present = 0;
		version++;
	}

	/**
	 * One scan: the player's position and every blaze seen now. Returns whether anything shown changed (kills,
	 * order, positions, health), which also bumps {@link #version()}.
	 */
	public boolean scan(double px, double py, double pz, List<Blaze> now) {
		boolean changed = false;
		seen.clear();
		for (Blaze b : now) {
			if (!seen.add(b.id())) continue; // duplicate entry: first one wins
			Blaze back = killed.remove(b.id());
			if (back != null) {
				changed = true;
				if (decidingKills.contains(b.id())) {
					order = null;
					decidingKills.clear();
				}
				faults.removeIf(f -> f.contains(b.id()));
			}
			Blaze old = alive.put(b.id(), b);
			if (!b.equals(old)) changed = true;
		}
		if (seen.size() != present) {
			present = seen.size();
			changed = true;
		}
		List<Blaze> died = null;
		for (Blaze b : alive.values()) {
			if (seen.contains(b.id())) continue;
			double dx = b.x() - px, dy = b.y() - py, dz = b.z() - pz;
			if (dx * dx + dy * dy + dz * dz <= SURE_RANGE * SURE_RANGE) {
				if (died == null) died = new ArrayList<>();
				died.add(b);
			}
		}
		if (died != null) {
			judge(died);
			for (Blaze b : died) {
				alive.remove(b.id());
				killed.put(b.id(), b);
			}
			changed = true;
		}
		if (changed) {
			sorted.clear();
			sorted.addAll(alive.values());
			sorted.sort(BY_HEALTH);
			version++;
		}
		return changed;
	}

	/** Decides or checks the order from the blazes that died this scan (all still in {@link #alive}). */
	private void judge(List<Blaze> died) {
		long diedMin = Long.MAX_VALUE, diedMax = Long.MIN_VALUE;
		for (Blaze b : died) {
			diedMin = Math.min(diedMin, b.health());
			diedMax = Math.max(diedMax, b.health());
		}
		long restMin = Long.MAX_VALUE, restMax = Long.MIN_VALUE;
		for (Blaze b : alive.values()) {
			if (died.contains(b)) continue;
			restMin = Math.min(restMin, b.health());
			restMax = Math.max(restMax, b.health());
		}
		if (restMin == Long.MAX_VALUE) return; // the last blazes died: nothing left to be in order against
		boolean low = diedMax <= restMin;
		boolean high = diedMin >= restMax;
		if (order == null) {
			if (!faults.isEmpty()) return; // a wrong first kill: the order can't be learned any more
			if (low && !high) order = Order.LOWEST_FIRST;
			else if (high && !low) order = Order.HIGHEST_FIRST;
			else if (!low && !high) fault(died);
			// low && high: every blaze had the same health, still unknown
			if (order != null) for (Blaze b : died) decidingKills.add(b.id());
		} else if (order == Order.LOWEST_FIRST ? !low : !high) {
			fault(died);
		}
	}

	private void fault(List<Blaze> died) {
		Set<Integer> ids = new HashSet<>();
		for (Blaze b : died) ids.add(b.id());
		faults.add(ids);
	}

	/** Bumped on every change, so callers rebuild only then. */
	public int version() {
		return version;
	}

	public Optional<Order> order() {
		return Optional.ofNullable(order);
	}

	/**
	 * A blaze died out of the order (or before it was known, in neither end). Stays until {@link #reset()}, unless
	 * that blaze shows up again (it was only out of sight).
	 */
	public boolean outOfOrder() {
		return !faults.isEmpty();
	}

	public int killed() {
		return killed.size();
	}

	/** Blazes known in this room: alive (seen or out of range) plus killed. */
	public int total() {
		return alive.size() + killed.size();
	}

	/** Blazes in the last scan. */
	public int present() {
		return present;
	}

	/** The blaze to kill now, once the order is known; null otherwise or when none is left. */
	public Blaze next() {
		return order == null ? null : inOrder(0);
	}

	/** The blaze after {@link #next()}; null when unknown or there is none. */
	public Blaze then() {
		return order == null ? null : inOrder(1);
	}

	/** The living blaze with the least health (the next one if the order is lowest first). */
	public Blaze lowest() {
		return sorted.isEmpty() ? null : sorted.get(0);
	}

	/** The living blaze with the most health. */
	public Blaze highest() {
		return sorted.isEmpty() ? null : sorted.get(sorted.size() - 1);
	}

	/**
	 * Every living blaze in kill order (the {@link #next()} one first), once the order is known; empty otherwise. A
	 * new list per call: callers cache it by {@link #version()}.
	 */
	public List<Blaze> inOrder() {
		if (order == null) return List.of();
		List<Blaze> out = new ArrayList<>(sorted);
		if (order == Order.HIGHEST_FIRST) Collections.reverse(out);
		return out;
	}

	private Blaze inOrder(int i) {
		if (i >= sorted.size()) return null;
		return order == Order.LOWEST_FIRST ? sorted.get(i) : sorted.get(sorted.size() - 1 - i);
	}
}
