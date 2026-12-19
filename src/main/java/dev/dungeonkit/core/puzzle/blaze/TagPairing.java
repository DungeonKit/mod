package dev.dungeonkit.core.puzzle.blaze;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pairs name tags with the bodies under them. A body may stand up to {@code down} blocks below its tag (and 0.5
 * above), at most {@code side} blocks aside on each axis. Each body goes to one tag only, and as many tags as can have
 * a body get one (a maximum matching), the closest first. So when two blazes fly one over the other and the lower
 * tag is nearest to the upper blaze, the upper tag still gets the upper blaze and the lower tag the lower one, instead
 * of one blaze going without a tag, which would count as killed.
 */
public final class TagPairing {
	private TagPairing() {}

	/** A spot in the world: a tag's or a body's feet. */
	public record Point(double x, double y, double z) {}

	/** For each tag, the index of its body, or -1 for none. Ties go to the earlier tag, then the earlier body. */
	public static int[] pair(List<Point> tags, List<Point> bodies, double down, double side) {
		int n = tags.size();
		List<List<Integer>> near = new ArrayList<>(n);
		double[] best = new double[n];
		for (int t = 0; t < n; t++) {
			Point tag = tags.get(t);
			List<Integer> list = new ArrayList<>();
			double[] dist = new double[bodies.size()];
			for (int b = 0; b < bodies.size(); b++) {
				Point body = bodies.get(b);
				double dx = body.x() - tag.x(), dy = body.y() - tag.y(), dz = body.z() - tag.z();
				if (Math.abs(dx) > side || Math.abs(dz) > side || dy < -down || dy > 0.5) continue;
				dist[b] = dx * dx + dy * dy + dz * dz;
				list.add(b);
			}
			list.sort((a, c) -> Double.compare(dist[a], dist[c])); // stable: equal distances keep body order
			near.add(list);
			best[t] = list.isEmpty() ? Double.MAX_VALUE : dist[list.getFirst()];
		}
		Integer[] order = new Integer[n];
		for (int t = 0; t < n; t++) order[t] = t;
		Arrays.sort(order, (a, c) -> Double.compare(best[a], best[c]));
		int[] tagOf = new int[bodies.size()];
		Arrays.fill(tagOf, -1);
		for (int t : order) {
			if (!near.get(t).isEmpty()) take(t, near, tagOf, new boolean[bodies.size()]);
		}
		int[] out = new int[n];
		Arrays.fill(out, -1);
		for (int b = 0; b < tagOf.length; b++) {
			if (tagOf[b] >= 0) out[tagOf[b]] = b;
		}
		return out;
	}

	/** Gives tag {@code t} a body, moving tags that hold one to another of theirs if need be (an augmenting path). */
	private static boolean take(int t, List<List<Integer>> near, int[] tagOf, boolean[] tried) {
		for (int b : near.get(t)) {
			if (tried[b]) continue;
			tried[b] = true;
			if (tagOf[b] < 0 || take(tagOf[b], near, tagOf, tried)) {
				tagOf[b] = t;
				return true;
			}
		}
		return false;
	}
}
