package dev.dungeonkit.core.terminal.board;

/**
 * Where a player's click on a board tile goes: one normal click on that container slot through the vanilla path (in the
 * game, what the chest screen itself calls). {@link BoardClicks#press} is the only caller, at most once per player click.
 */
@FunctionalInterface
public interface SlotClicks {
	/** One click on container slot {@code slot} with {@code button} (0 left, 1 right). */
	void click(int slot, int button);
}
