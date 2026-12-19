package dev.dungeonkit.mc;

import dev.dungeonkit.core.menu.ContainerSlots;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

/** The container's own slots, which come before the player's inventory in the menu. */
interface ChestSlots extends ContainerSlots {
	ChestMenu menu();

	@Override
	default int size() {
		return Math.min(menu().getRowCount() * 9, menu().slots.size());
	}

	@Override
	default ItemStack stack(int i) {
		return menu().slots.get(i).getItem();
	}

	@Override
	default int count(int i) {
		return stack(i).getCount();
	}

	@Override
	default boolean carrying() {
		return !menu().getCarried().isEmpty();
	}
}
