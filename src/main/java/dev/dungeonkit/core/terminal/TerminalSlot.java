package dev.dungeonkit.core.terminal;

/**
 * One container slot of an open terminal, as plain data: its index in the container (row-major, 9 per row), the item's
 * registry id ({@code minecraft:red_stained_glass_pane}; empty for an empty slot), its name with formatting stripped,
 * its stack count, and whether it has the enchantment glint (Hypixel's "already clicked" mark in the starts-with and
 * colour terminals).
 */
public record TerminalSlot(int index, String itemId, String name, int count, boolean glint) {
	public TerminalSlot {
		itemId = itemId == null ? "" : itemId;
		name = name == null ? "" : name;
	}

	/** Registry path without the namespace: {@code red_stained_glass_pane}. */
	public String path() {
		return itemId.substring(itemId.indexOf(':') + 1);
	}

	public boolean empty() {
		return itemId.isEmpty() || path().equals("air") || count <= 0;
	}

	/** Any stained glass pane: the black GUI filler, and the pieces of the pane terminals. */
	public boolean pane() {
		return path().endsWith("stained_glass_pane");
	}

	/**
	 * Whether an item's shine means "already clicked": it is enchanted, or it shines although its kind normally doesn't.
	 * Kinds that always shine (nether star, enchanted book) say nothing by it.
	 */
	public static boolean clicked(boolean enchanted, boolean shines, boolean kindAlwaysShines) {
		return enchanted || shines && !kindAlwaysShines;
	}
}
