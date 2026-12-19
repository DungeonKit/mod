package dev.dungeonkit.mc

import dev.dungeonkit.core.boss.OpenTerminals
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.core.text.Text
import dev.dungeonkit.feature.openterminals.OpenTerminalsFeature
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB

/**
 * Feeds [OpenTerminalsFeature]: every tick in Goldor's phase it reads the named armour stands around the 17 terminals and which
 * terminal each other player stands at. Reads only.
 */
class OpenTerminalScanner(private val feature: OpenTerminalsFeature) {
	/** Every spot, with room for a stand that floats a little off it. */
	private val area: AABB = OpenTerminals.SPOTS.let { spots ->
		AABB(spots.minOf { it.x } - 2, spots.minOf { it.y } - 2, spots.minOf { it.z } - 2,
			spots.maxOf { it.x } + 2, spots.maxOf { it.y } + 3, spots.maxOf { it.z } + 2)
	}

	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { onTick() }
	}

	private fun onTick() {
		val client = Minecraft.getInstance()
		val player = client.player
		val level = client.level
		if (player == null || level == null || !feature.active()) return
		for (stand in level.getEntitiesOfClass(ArmorStand::class.java, area) { it.hasCustomName() }) {
			val plain = Text.stripFormatting(stand.customName?.string ?: continue)
			if (!OpenTerminals.isTerminalName(plain)) continue
			feature.onStand(plain, stand.x, stand.y, stand.z, stand.bbHeight.toDouble())
		}
		var mask = 0
		for (other in level.players()) {
			if (other === player) continue
			val i = OpenTerminals.standingAt(other.x, other.y, other.z)
			if (i >= 0) mask = mask or (1 shl i)
		}
		feature.onPlayers(mask)
	}
}
