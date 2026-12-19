package dev.dungeonkit.core.kit;

/**
 * A consumable worth checking before a run. Ids are Hypixel's, from the item's custom data; ids and names as other dungeon mods
 * have them (NoammAddons {@code AutoGFS.kt}, {@code AutoBoom.kt}, {@code NoItemPlace.kt}).
 */
public enum KitItem {
	LEAPS("SPIRIT_LEAP", "Spirit Leap", "INFINITE_SPIRIT_LEAP", "Infinileap"),
	SUPERBOOM("SUPERBOOM_TNT", "Superboom TNT", "INFINITE_SUPERBOOM_TNT", "Infinityboom TNT");

	private final String id, name;
	/** The version that never runs out. */
	private final String endlessId, endlessName;

	KitItem(String id, String name, String endlessId, String endlessName) {
		this.id = id;
		this.name = name;
		this.endlessId = endlessId;
		this.endlessName = endlessName;
	}

	/** By id or by name; {@link Kit.Tally} gives a name only for an item without an id. */
	boolean matches(String itemId, String plainName) {
		return id.equals(itemId) || name.equals(plainName);
	}

	boolean endless(String itemId, String plainName) {
		return endlessId.equals(itemId) || endlessName.equals(plainName);
	}
}
