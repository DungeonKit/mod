package dev.dungeonkit.core.puzzle.creeper;

import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Pair;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/**
 * One Creeper Beams room over time. Every scan's pairs ({@link CreeperBeam#pairs}) are numbered 1, 2, ... in the order
 * they were first seen (sorted within one scan), and a pair keeps its number for the rest of the room, so the labels on
 * the lanterns never renumber while the player works.
 *
 * <p>A pair counts as done once <em>both</em> its lanterns changed block (unverified); while one is left it
 * stays open, as that is the one still to be hit. A pair that turns out wrong (a lantern that loaded late is the better
 * match) is replaced, and the new pair takes over its number.
 *
 * <p>The room is tied to where its creeper stands ({@link #ANCHOR_RADIUS}). Without that creeper in sight the room is
 * unknown ({@link #known()} false, nothing open) but keeps its numbers; pairs around a creeper elsewhere start a new
 * room.
 */
public final class CreeperRoom {
	/** A creeper this close (blocks) to where the room's creeper last stood is the same one. */
	static final double ANCHOR_RADIUS = 2;

	/** An open pair and its number (1-based). */
	public record Numbered(int number, Pair pair) {
	}

	/** A creeper's feet. */
	public record Spot(double x, double y, double z) {
		private double distSq(double ox, double oy, double oz) {
			double dx = x - ox, dy = y - oy, dz = z - oz;
			return dx * dx + dy * dy + dz * dz;
		}
	}

	private final Map<Pair, Integer> numbers = new HashMap<>();
	private Set<Lantern> lit = Set.of();
	private Spot centre; // the creeper lit was last paired around
	private Spot anchor; // the creeper that has pairs, null until one does
	private int misses; // creepers looked at without finding a pair
	private List<Numbered> open = List.of();
	private boolean known;

	/**
	 * The creeper to scan around, for a player at px, py, pz; null when there is none. The room's own creeper if it is
	 * there, else the nearest; while no pairs are found, the next nearest each time.
	 */
	public Spot choose(List<Spot> creepers, double px, double py, double pz) {
		if (creepers.isEmpty()) return null;
		if (anchor != null) {
			for (Spot s : creepers) {
				if (isAnchor(s)) return s;
			}
		}
		if (creepers.size() == 1) return creepers.get(0);
		List<Spot> byDistance = new ArrayList<>(creepers);
		byDistance.sort(Comparator.comparingDouble(s -> s.distSq(px, py, pz)));
		return byDistance.get(misses % byDistance.size());
	}

	private boolean isAnchor(Spot s) {
		return anchor.distSq(s.x, s.y, s.z) <= ANCHOR_RADIUS * ANCHOR_RADIUS;
	}

	/**
	 * One scan: the lanterns near the creeper and whether a creeper was found (feet at cx, cy, cz). Returns whether
	 * anything changed; when nothing did, {@link #open()} returns the same list instance.
	 */
	public boolean update(Collection<Lantern> lanterns, boolean creeper, double cx, double cy, double cz) {
		if (!creeper) return hide();
		Spot spot = new Spot(cx, cy, cz);
		Set<Lantern> now = new HashSet<>(lanterns);
		if (known && spot.equals(centre) && now.equals(lit)) {
			if (anchor == null) misses++;
			return false;
		}
		if (anchor != null && !isAnchor(spot)) {
			if (CreeperBeam.pairs(now, cx, cy, cz).isEmpty()) {
				misses++;
				return hide(); // some other creeper
			}
			reset();
		}
		// A lantern that went out still has its partner to be hit: pair them as if it were lit.
		Set<Lantern> pairable = new HashSet<>(now);
		for (Pair p : numbers.keySet()) {
			if (now.contains(p.a()) || now.contains(p.b())) {
				pairable.add(p.a());
				pairable.add(p.b());
			}
		}
		int solvedBefore = solved();
		List<Numbered> next = number(CreeperBeam.pairs(pairable, cx, cy, cz), now);
		if (numbers.isEmpty()) {
			misses++;
		} else {
			anchor = spot;
			misses = 0;
		}
		boolean changed = !known || !next.equals(open) || numbers.size() - next.size() != solvedBefore;
		known = true;
		centre = spot;
		lit = now;
		if (changed) open = next;
		return changed;
	}

	/** Numbers {@code pairs}, after dropping those known ones that are neither among them nor done. */
	private List<Numbered> number(List<Pair> pairs, Set<Lantern> now) {
		Set<Pair> current = new HashSet<>(pairs);
		Map<Lantern, Integer> freed = new HashMap<>();
		numbers.entrySet().removeIf(e -> {
			Pair p = e.getKey();
			if (current.contains(p) || !now.contains(p.a()) && !now.contains(p.b())) return false;
			freed.put(p.a(), e.getValue());
			freed.put(p.b(), e.getValue());
			return true;
		});
		List<Numbered> out = new ArrayList<>(pairs.size());
		for (Pair p : pairs) {
			Integer n = numbers.get(p);
			if (n == null) {
				n = freed.getOrDefault(p.a(), freed.get(p.b()));
				if (n == null || numbers.containsValue(n)) n = lowestFree();
				numbers.put(p, n);
			}
			out.add(new Numbered(n, p));
		}
		out.sort(Comparator.comparingInt(Numbered::number));
		return List.copyOf(out);
	}

	private int lowestFree() {
		int n = 1;
		while (numbers.containsValue(n)) n++;
		return n;
	}

	/** The room's creeper isn't in sight: nothing to show, numbers kept. Returns whether that is news. */
	private boolean hide() {
		if (!known) return false;
		known = false;
		open = List.of();
		return true;
	}

	/** Forgets the room (left it, or the puzzle closed). */
	public void reset() {
		numbers.clear();
		lit = Set.of();
		centre = null;
		anchor = null;
		misses = 0;
		open = List.of();
		known = false;
	}

	/** Whether the last scan found the creeper. */
	public boolean known() {
		return known;
	}

	/** Open pairs, lowest number first. */
	public List<Numbered> open() {
		return open;
	}

	/** Every pair seen in this room. */
	public int total() {
		return numbers.size();
	}

	/** Pairs whose lanterns both went out; 0 while the room is unknown. */
	public int solved() {
		return known ? numbers.size() - open.size() : 0;
	}

	/** Index into {@link #open()} of the pair with a lantern closest to (x, y, z); empty when none is open. */
	public OptionalInt nearest(double x, double y, double z) {
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int i = 0; i < open.size(); i++) {
			Pair p = open.get(i).pair();
			double d = Math.min(distSq(p.a(), x, y, z), distSq(p.b(), x, y, z));
			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}
		return best < 0 ? OptionalInt.empty() : OptionalInt.of(best);
	}

	private static double distSq(Lantern l, double x, double y, double z) {
		double dx = l.cx() - x, dy = l.cy() - y, dz = l.cz() - z;
		return dx * dx + dy * dy + dz * dz;
	}
}
