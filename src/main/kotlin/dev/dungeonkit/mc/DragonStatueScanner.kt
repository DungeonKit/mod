package dev.dungeonkit.mc

import dev.dungeonkit.core.boss.Dragon
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.feature.dragons.DragonBoardFeature
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos

/**
 * Feeds [DragonBoardFeature]: every tick in M7's last phase, reads the block of each statue's chin. A chunk that isn't loaded
 * says nothing, so a statue is never taken for gone because the client hasn't got it yet. Reads only.
 */
class DragonStatueScanner(private val feature: DragonBoardFeature) {
	private val chins = Dragon.entries.map { BlockPos(it.chinX, it.chinY, it.chinZ) }

	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { onTick() }
	}

	private fun onTick() {
		if (!feature.active()) return
		val level = Minecraft.getInstance().level ?: return
		for (d in Dragon.entries) {
			val at = chins[d.ordinal]
			if (level.isLoaded(at)) feature.onChin(d, level.getBlockState(at).isAir)
		}
	}
}
