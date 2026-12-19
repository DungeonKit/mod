package dev.dungeonkit.core.mobs;

import java.util.List;
import java.util.Locale;
import java.util.function.IntPredicate;

/**
 * Which mob a floating name tag belongs to. Hypixel spawns the mob right before its tag, so the mob's entity id is the
 * tag's minus one ({@link #bodyId}); that mob wins when it qualifies, so a plain mob standing nearer the tag never takes
 * its box. Otherwise (or with {@link #ANY}) the tag is an armor stand a little above the mob, and the body is the
 * living entity closest to the tag whose feet are at most {@link #DOWN} under it (and at most {@link #UP} above it),
 * within {@link #SIDE} to each side. Players only count for miniboss tags (Shadow Assassins and Lost Adventurers are
 * player-shaped), so a teammate standing next to a starred mob is never picked. A body already claimed by another tag
 * is skipped for the next closest one, so two tags over a pack never share a mob and the second tag still finds its
 * own. Pure: the {@code mc} scanner hands in the nearby entities.
 */
public final class MobPairing {
	private MobPairing() {}

	/** How far under the name tag the mob's feet may be. */
	public static final double DOWN = 3.5;
	/** How far above the tag the feet may be (the tag can sit at the mob's feet level while it jumps). */
	public static final double UP = 0.5;
	/** How far to each side of the tag (x and z). */
	public static final double SIDE = 1.0;

	/** No id to look for: the nearest body that qualifies. */
	public static final int ANY = Integer.MIN_VALUE;

	/**
	 * The entity id of the mob a tag with this id and name belongs to: the one spawned just before it, three before for a
	 * Withermancer (its two wither skulls come in between).
	 */
	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/dungeon/StarMobESP.kt (getMobId)
	public static int bodyId(int tagId, String name) {
		return tagId - (name.toLowerCase(Locale.ROOT).contains("withermancer") ? 3 : 1);
	}

	/** A living entity near a tag: id, feet position, and whether it is a player. */
	public record Body(int id, double x, double y, double z, boolean player) {}

	/**
	 * The index in {@code bodies} of the body for a {@code kind} tag at x, y, z, or -1 when none qualifies:
	 * in reach, not a player unless the tag is a miniboss, not {@code taken}; nearest to the tag wins.
	 */
	public static int pick(double x, double y, double z, MobKind kind, List<Body> bodies, IntPredicate taken) {
		return pick(x, y, z, kind, bodies, taken, ANY);
	}

	/**
	 * As {@link #pick(double, double, double, MobKind, List, IntPredicate)}, but the body with id {@code own} (the tag's
	 * {@link #bodyId}) wins over nearer ones when it qualifies.
	 */
	public static int pick(double x, double y, double z, MobKind kind, List<Body> bodies, IntPredicate taken, int own) {
		if (own != ANY) {
			for (int i = 0; i < bodies.size(); i++) {
				Body b = bodies.get(i);
				if (b.id() == own) {
					if (qualifies(x, y, z, kind, b, taken)) return i;
					break;
				}
			}
		}
		int best = -1;
		double bestDist = Double.MAX_VALUE;
		for (int i = 0; i < bodies.size(); i++) {
			Body b = bodies.get(i);
			if (!qualifies(x, y, z, kind, b, taken)) continue;
			double dx = b.x() - x, dy = b.y() - y, dz = b.z() - z;
			double d = dx * dx + dy * dy + dz * dz;
			if (d < bestDist) {
				bestDist = d;
				best = i;
			}
		}
		return best;
	}

	private static boolean qualifies(double x, double y, double z, MobKind kind, Body b, IntPredicate taken) {
		return (!b.player() || kind == MobKind.MINIBOSS) && inReach(x, y, z, b.x(), b.y(), b.z()) && !taken.test(b.id());
	}

	/** Whether feet at bx, by, bz are inside the box under a tag at x, y, z (edges included). */
	public static boolean inReach(double x, double y, double z, double bx, double by, double bz) {
		return Math.abs(bx - x) <= SIDE && Math.abs(bz - z) <= SIDE && by >= y - DOWN && by <= y + UP;
	}
}
