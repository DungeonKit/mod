package dev.dungeonkit.core.puzzle.weirdos;

import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finds each Three Weirdos NPC's chest in the world, so the right one can be outlined. Pure Java: the caller lists the
 * named entities near the player and answers "is there a chest at x, y, z?".
 *
 * <p>Rule: an entity whose custom name (formatting stripped) is exactly the NPC's name marks where the NPC stands. On
 * Hypixel that is often a name-tag armor stand stacked above an unnamed villager, so every matching entity counts and
 * chests are looked for from {@link #BELOW} blocks under it to {@link #ABOVE} above it. A chest qualifies when it is
 * {@link #REACH} blocks or fewer away horizontally (Manhattan, never straight under the NPC). The closest qualifying
 * chests win; if more than one distinct chest is equally close, or none is found, there is no answer: it never guesses.
 *
 * <p>The room layout (chest right next to the NPC, or one block in front) is unverified in a client, which is why the
 * reach is a constant here.
 */
public final class WeirdoChests {
	/** Horizontal search reach from the NPC, in blocks (Manhattan distance on x/z). */
	public static final int REACH = 1;
	/** How far under the name tag a chest may sit (the tag floats over the NPC's head). */
	public static final int BELOW = 3;
	/** How far above the name tag a chest may sit. */
	public static final int ABOVE = 1;
	/** Named entities are looked for within this many blocks of the player (the room is about 30 blocks wide). */
	public static final int SEARCH_RADIUS = 16;
	/** Ticks between two scans while a chest is still missing (one second). */
	public static final int RESCAN_TICKS = 20;

	/** A block position. */
	public record Spot(int x, int y, int z) {}

	/** A named entity near the player: its custom name as shown (formatting codes allowed) and its block position. */
	public record NamedEntity(String name, int x, int y, int z) {}

	/** The world, as far as this needs it. */
	@FunctionalInterface
	public interface ChestTest {
		boolean isChest(int x, int y, int z);
	}

	private final Map<String, Spot> spots = new HashMap<>();
	private boolean scanned;
	private long lastScan;
	private int version;

	/** The chest belonging to the NPC called {@code name}, or empty when there is none or it is ambiguous. */
	public static Optional<Spot> find(String name, List<NamedEntity> nearby, ChestTest world) {
		if (name == null || name.isEmpty()) return Optional.empty();
		List<Spot> best = new ArrayList<>(2);
		int bestDistance = Integer.MAX_VALUE;
		for (NamedEntity e : nearby) {
			if (!name.equals(Text.cleanLine(e.name()))) continue;
			for (int dx = -REACH; dx <= REACH; dx++) {
				for (int dz = -REACH; dz <= REACH; dz++) {
					int distance = Math.abs(dx) + Math.abs(dz);
					if (distance == 0 || distance > REACH || distance > bestDistance) continue;
					for (int dy = -BELOW; dy <= ABOVE; dy++) {
						int x = e.x() + dx, y = e.y() + dy, z = e.z() + dz;
						if (!world.isChest(x, y, z)) continue;
						if (distance < bestDistance) {
							bestDistance = distance;
							best.clear();
						}
						Spot s = new Spot(x, y, z);
						if (!best.contains(s)) best.add(s);
					}
				}
			}
		}
		return best.size() == 1 ? Optional.of(best.get(0)) : Optional.empty();
	}

	/** Whether a scan is worth doing now: some wanted NPC has no chest yet, and the last scan was a while ago. */
	public boolean due(long tick, Collection<String> wanted) {
		if (scanned && tick - lastScan < RESCAN_TICKS) return false;
		for (String name : wanted) if (!spots.containsKey(name)) return true;
		return false;
	}

	/**
	 * Looks for the chest of every wanted NPC that has none yet. {@code answer} (may be null) is the NPC with the
	 * reward: a chest found for it is never also given to another NPC, so the right chest is never marked wrong.
	 */
	public void scan(long tick, String answer, Collection<String> wanted, List<NamedEntity> nearby, ChestTest world) {
		scanned = true;
		lastScan = tick;
		if (answer != null && wanted.contains(answer) && !spots.containsKey(answer)) {
			find(answer, nearby, world).ifPresent(s -> {
				spots.values().remove(s); // an NPC heard earlier can't keep the right chest as "wrong"
				put(answer, s);
			});
		}
		Spot answerSpot = answer == null ? null : spots.get(answer);
		for (String name : wanted) {
			if (spots.containsKey(name) || name.equals(answer)) continue;
			Optional<Spot> s = find(name, nearby, world);
			if (s.isPresent() && !s.get().equals(answerSpot) && !spots.containsValue(s.get())) put(name, s.get());
		}
	}

	private void put(String name, Spot s) {
		spots.put(name, s);
		version++;
	}

	public Optional<Spot> spot(String name) {
		return Optional.ofNullable(spots.get(name));
	}

	/** Forgets every chest (new puzzle, new run, left the dungeon). */
	public void clear() {
		scanned = false;
		if (spots.isEmpty()) return;
		spots.clear();
		version++;
	}

	/** Bumps whenever a chest is found or forgotten. */
	public int version() {
		return version;
	}
}
