package dev.dungeonkit.mc;

import dev.dungeonkit.core.capture.CaptureMenu;
import dev.dungeonkit.core.capture.MenuSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Reads the chest-like container on screen for a capture. Never clicks, never changes a slot. */
record CaptureMenuReader(ChestMenu menu, Component shownTitle) implements CaptureMenu, ChestSlots {
	/** Null when no such container is on screen. */
	static CaptureMenu onScreen() {
		return Minecraft.getInstance().gui.screen() instanceof ContainerScreen chest
				? new CaptureMenuReader(chest.getMenu(), chest.getTitle()) : null;
	}

	@Override
	public String title() {
		return shownTitle.getString();
	}

	@Override
	public MenuSlot read(int i) {
		ItemStack stack = stack(i);
		if (stack.isEmpty()) return null;
		return new MenuSlot(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), stack.hasFoil(),
				stack.isEnchanted(), stack.getHoverName().getString(),
				stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(Component::getString).toList());
	}
}
