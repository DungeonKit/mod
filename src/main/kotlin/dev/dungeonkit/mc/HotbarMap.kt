package dev.dungeonkit.mc

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.core.map.RoomsLeft
import net.minecraft.client.Minecraft
import net.minecraft.world.item.MapItem
import java.util.function.Supplier

/**
 * Feeds [RoomsLeft] with the colours of the map in the ninth hotbar slot, where Hypixel keeps the dungeon map. Reads only: never
 * selects, moves or uses the item.
 */
class HotbarMap(private val rooms: RoomsLeft, private val state: Supplier<DungeonState>) {
	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { e ->
			if (!rooms.due(e.tick())) return@subscribe
			val client = Minecraft.getInstance()
			val player = client.player
			val level = client.level
			val colours = if (player == null || level == null) null
			else MapItem.getSavedData(player.inventory.getItem(SLOT), level)?.colors
			rooms.read(colours, state.get())
		}
	}

	private companion object {
		/** The ninth hotbar slot. */
		const val SLOT = 8
	}
}
