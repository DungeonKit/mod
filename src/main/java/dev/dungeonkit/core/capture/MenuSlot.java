package dev.dungeonkit.core.capture;

import java.util.List;

/**
 * An item in an open container, as the game has it.
 *
 * @param itemId    registry id ({@code minecraft:player_head})
 * @param glint     whether it shines, for whatever reason
 * @param enchanted whether it has an enchantment; some kinds shine without one
 * @param name      with real player names, like the lore
 */
public record MenuSlot(String itemId, int count, boolean glint, boolean enchanted, String name, List<String> lore) {}
