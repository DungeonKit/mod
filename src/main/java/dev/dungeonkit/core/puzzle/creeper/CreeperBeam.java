package dev.dungeonkit.core.puzzle.creeper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Creeper Beams": a creeper stands in the middle of the room and lanterns sit on the walls, floor and ceiling around
 * it. Two lanterns belong together when the beam between them passes through the creeper. This finds those pairs from
 * the lantern block positions and the creeper's feet: a lantern pair is a candidate when the segment between the two
 * block centres crosses the creeper's hitbox (grown by {@link #MARGIN}); each lantern joins at most one pair, closest
 * line to the creeper's middle first. Pairs come back sorted ({@link Pair#compareTo}), so the order is stable however
 * the blocks were listed.
 *
 * <p>Pure geometry: the room layout (which block is a lantern, how far they sit) is unverified.
 */
public final class CreeperBeam {
	/** How far from the player (blocks) the creeper is looked for. */
	public static final double SEARCH_RADIUS = 20;
	/** Lanterns are looked for this far from the creeper sideways ... */
	public static final int SCAN_RADIUS = 15;
	/** ... and this far below / above its feet. */
	public static final int SCAN_BELOW = 6;
	public static final int SCAN_ABOVE = 12;
	/** Ticks between scans; {@link LanternScan} decides how much each one reads. */
	public static final int RESCAN_TICKS = 10;
	/** A creeper's hitbox. */
	public static final double CREEPER_WIDTH = 0.6;
	public static final double CREEPER_HEIGHT = 1.7;
	/** Slack around the hitbox, so a beam grazing its edge still counts. */
	public static final double MARGIN = 0.1;

	private CreeperBeam() {
	}

	/** A lantern block. Ordered by x, then y, then z. */
	public record Lantern(int x, int y, int z) implements Comparable<Lantern> {
		private static final Comparator<Lantern> ORDER = Comparator.comparingInt(Lantern::x)
				.thenComparingInt(Lantern::y).thenComparingInt(Lantern::z);

		@Override
		public int compareTo(Lantern o) {
			return ORDER.compare(this, o);
		}

		public double cx() {
			return x + 0.5;
		}

		public double cy() {
			return y + 0.5;
		}

		public double cz() {
			return z + 0.5;
		}
	}

	/** Two lanterns joined by a beam; {@code a} sorts before {@code b}. Ordered by {@code a}, then {@code b}. */
	public record Pair(Lantern a, Lantern b) implements Comparable<Pair> {
		public Pair {
			if (a.compareTo(b) >= 0) throw new IllegalArgumentException("unordered pair " + a + " " + b);
		}

		public static Pair of(Lantern p, Lantern q) {
			return p.compareTo(q) < 0 ? new Pair(p, q) : new Pair(q, p);
		}

		@Override
		public int compareTo(Pair o) {
			int c = a.compareTo(o.a);
			return c != 0 ? c : b.compareTo(o.b);
		}
	}

	/** The beams through a creeper whose feet are at cx, cy, cz; empty when none. */
	public static List<Pair> pairs(Collection<Lantern> lanterns, double cx, double cy, double cz) {
		double r = CREEPER_WIDTH / 2 + MARGIN;
		double minX = cx - r, maxX = cx + r, minZ = cz - r, maxZ = cz + r;
		double minY = cy - MARGIN, maxY = cy + CREEPER_HEIGHT + MARGIN;
		double my = cy + CREEPER_HEIGHT / 2;

		List<Lantern> ls = new ArrayList<>(lanterns.size());
		for (Lantern l : lanterns) {
			boolean inside = l.cx() >= minX && l.cx() <= maxX && l.cy() >= minY && l.cy() <= maxY && l.cz() >= minZ
					&& l.cz() <= maxZ;
			if (!inside) ls.add(l);
		}
		ls.sort(null);

		record Candidate(Pair pair, double miss) {
		}
		List<Candidate> candidates = new ArrayList<>();
		for (int i = 0; i < ls.size(); i++) {
			Lantern p = ls.get(i);
			for (int j = i + 1; j < ls.size(); j++) {
				Lantern q = ls.get(j);
				if (p.equals(q)) continue;
				if (!crosses(p.cx(), p.cy(), p.cz(), q.cx(), q.cy(), q.cz(), minX, minY, minZ, maxX, maxY, maxZ)) {
					continue;
				}
				candidates.add(new Candidate(new Pair(p, q), missSq(p, q, cx, my, cz)));
			}
		}
		candidates.sort(Comparator.comparingDouble(Candidate::miss).thenComparing(Candidate::pair));

		List<Pair> out = new ArrayList<>();
		Set<Lantern> used = new HashSet<>();
		for (Candidate c : candidates) {
			if (used.contains(c.pair.a()) || used.contains(c.pair.b())) continue;
			used.add(c.pair.a());
			used.add(c.pair.b());
			out.add(c.pair);
		}
		out.sort(null);
		return out;
	}

	/** Squared distance from point (x, y, z) to the line through both lantern centres. */
	static double missSq(Lantern p, Lantern q, double x, double y, double z) {
		double dx = q.cx() - p.cx(), dy = q.cy() - p.cy(), dz = q.cz() - p.cz();
		double len2 = dx * dx + dy * dy + dz * dz;
		double t = ((x - p.cx()) * dx + (y - p.cy()) * dy + (z - p.cz()) * dz) / len2;
		double ex = p.cx() + t * dx - x, ey = p.cy() + t * dy - y, ez = p.cz() + t * dz - z;
		return ex * ex + ey * ey + ez * ez;
	}

	/** Whether the segment (x0, y0, z0) → (x1, y1, z1) touches the box (slab test). */
	static boolean crosses(double x0, double y0, double z0, double x1, double y1, double z1, double minX,
			double minY, double minZ, double maxX, double maxY, double maxZ) {
		double[] t = {0, 1};
		return slab(x0, x1 - x0, minX, maxX, t) && slab(y0, y1 - y0, minY, maxY, t) && slab(z0, z1 - z0, minZ, maxZ, t);
	}

	/** Narrows {@code t} = [enter, exit] to where the segment is inside one axis' slab; false once it's empty. */
	private static boolean slab(double start, double d, double min, double max, double[] t) {
		if (Math.abs(d) < 1e-12) return start >= min && start <= max;
		double t0 = (min - start) / d, t1 = (max - start) / d;
		if (t0 > t1) {
			double s = t0;
			t0 = t1;
			t1 = s;
		}
		t[0] = Math.max(t[0], t0);
		t[1] = Math.min(t[1], t1);
		return t[0] <= t[1];
	}
}
