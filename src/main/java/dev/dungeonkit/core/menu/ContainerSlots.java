package dev.dungeonkit.core.menu;

/**
 * An open container's own slots (not the player's inventory) as the game has them right now. The {@code mc} layer
 * implements it over the menu. Asked every frame or tick, so nothing here may allocate.
 */
public interface ContainerSlots {
	int size();

	/** The item stack object in slot {@code i}: only its identity is used, to notice that the server sent another. */
	Object stack(int i);

	int count(int i);

	/**
	 * Whether an item hangs on the cursor. The game picks a clicked item up by itself until the server puts it back, so
	 * until then the slots are a guess.
	 */
	boolean carrying();
}
