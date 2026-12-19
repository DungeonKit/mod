package dev.dungeonkit.mc;

import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.kit.Kit;
import dev.dungeonkit.feature.kit.KitCheckFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Feeds the kit check: on the ticks it asks for ({@link KitCheckFeature#scanDue}), counts the player's own inventory, with the
 * stack on the mouse, which is in no slot. Reads only: never moves or uses an item.
 */
public final class KitScanner {
	/** Where Hypixel keeps an item's id, at the top of its custom data (other dungeon mods read it there). */
	private static final String ID = "id";

	private final KitCheckFeature feature;
	private final Kit.Tally tally = new Kit.Tally();

	public KitScanner(KitCheckFeature feature) {
		this.feature = feature;
	}

	/** On the bus, which contains and logs a failure. */
	public void register(EventBus bus) {
		bus.subscribe(TickEvent.class, e -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || !feature.scanDue(e.tick())) return;
			Inventory inventory = client.player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) add(tally, inventory.getItem(i));
			add(tally, client.player.containerMenu.getCarried());
			feature.onKit(tally.take());
		});
	}

	private static void add(Kit.Tally tally, ItemStack stack) {
		if (stack.isEmpty()) return;
		tally.add(id(stack.get(DataComponents.CUSTOM_DATA)), stack.getHoverName().getString(), stack.getCount());
	}

	/** Empty for an item without one; {@code data} may be {@code null}. */
	static String id(CustomData data) {
		return data == null ? "" : data.copyTag().getStringOr(ID, "");
	}
}
