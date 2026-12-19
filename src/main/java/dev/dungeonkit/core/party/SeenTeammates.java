package dev.dungeonkit.core.party;

import dev.dungeonkit.core.model.DungeonClass;
import java.util.ArrayList;
import java.util.List;

/**
 * The teammates that are loaded, with where they stand. Told about each of them once a tick; {@link #list()} stays the
 * same instance, and nothing is allocated, while nobody moves, comes, goes or changes class.
 */
public final class SeenTeammates {
	/**
	 * @param height hitbox height, smaller while sneaking
	 * @param prevX  where the feet were one tick earlier, with {@code prevY} and {@code prevZ}
	 */
	public record Teammate(int id, DungeonClass dungeonClass, double x, double y, double z, double height, double prevX,
			double prevY, double prevZ) {
		private boolean same(int id, DungeonClass dungeonClass, double x, double y, double z, double height, double prevX,
				double prevY, double prevZ) {
			return this.id == id && this.dungeonClass == dungeonClass && this.x == x && this.y == y && this.z == z
					&& this.height == height && this.prevX == prevX && this.prevY == prevY && this.prevZ == prevZ;
		}
	}

	private final List<Teammate> current = new ArrayList<>();
	private List<Teammate> published = List.of();
	private int count;
	private boolean changed;

	/** Starts a tick. */
	public void begin() {
		count = 0;
		changed = false;
	}

	public void add(int id, DungeonClass dungeonClass, double x, double y, double z, double height, double prevX,
			double prevY, double prevZ) {
		boolean known = count < current.size();
		if (!known || !current.get(count).same(id, dungeonClass, x, y, z, height, prevX, prevY, prevZ)) {
			Teammate t = new Teammate(id, dungeonClass, x, y, z, height, prevX, prevY, prevZ);
			if (known) current.set(count, t);
			else current.add(t);
			changed = true;
		}
		count++;
	}

	/** Ends a tick: whoever wasn't added in it is gone. */
	public List<Teammate> end() {
		if (count < current.size()) {
			current.subList(count, current.size()).clear();
			changed = true;
		}
		if (changed) published = List.copyOf(current);
		return published;
	}
}
