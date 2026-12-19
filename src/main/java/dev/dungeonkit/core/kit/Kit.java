package dev.dungeonkit.core.kit;

import dev.dungeonkit.core.text.Text;
import java.util.Arrays;
import java.util.Optional;

/** How many of each {@link KitItem} the player carries. */
public record Kit(int leaps, int superboom) {
	private static final int ENDLESS = Integer.MAX_VALUE;
	private static final KitItem[] ITEMS = KitItem.values();

	/** Stack sizes added up; means nothing while the item is {@link #endless}. */
	public int count(KitItem item) {
		return switch (item) {
			case LEAPS -> leaps;
			case SUPERBOOM -> superboom;
		};
	}

	/** Has the version that never runs out. */
	public boolean endless(KitItem item) {
		return count(item) == ENDLESS;
	}

	/** Fewer than {@code min}; with a minimum of 0 nothing is. */
	public boolean isShort(KitItem item, int min) {
		return count(item) < min;
	}

	/** Counts one inventory, stack by stack, and can be used again after {@link #take}. */
	public static final class Tally {
		private final int[] counts = new int[ITEMS.length];
		private boolean any;

		/**
		 * One stack that isn't empty.
		 *
		 * @param id   Hypixel's id, empty or {@code null} for an item without one
		 * @param name the shown name, with or without formatting
		 */
		public void add(String id, String name, int size) {
			any = true;
			String itemId = id == null ? "" : id;
			// A player can rename an item, so the name only counts without an id.
			String plain = itemId.isEmpty() ? Text.cleanLine(name) : "";
			for (KitItem item : ITEMS) {
				int i = item.ordinal();
				if (item.endless(itemId, plain)) counts[i] = ENDLESS;
				else if (counts[i] != ENDLESS && item.matches(itemId, plain)) counts[i] += size;
			}
		}

		/**
		 * What was added since the last time; empty if that was nothing at all. Then the server hasn't sent the inventory yet: in
		 * SkyBlock it is never empty, the menu item has a slot of its own.
		 */
		public Optional<Kit> take() {
			Optional<Kit> kit = any
					? Optional.of(new Kit(counts[KitItem.LEAPS.ordinal()], counts[KitItem.SUPERBOOM.ordinal()])) : Optional.empty();
			Arrays.fill(counts, 0);
			any = false;
			return kit;
		}
	}
}
