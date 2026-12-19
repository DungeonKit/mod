package dev.dungeonkit.mc

import dev.dungeonkit.core.boss.GoldorGates
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.feature.sections.TerminalProgressFeature
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries

/**
 * Feeds [TerminalProgressFeature] "Gate from its blocks": every tick while the current section's gate may still stand, reads
 * its one block ([GoldorGates.spot]); nothing at all otherwise. Reads only.
 */
class GateScanner(private val feature: TerminalProgressFeature) {
	/** The spot of the section last read, kept so a tick allocates nothing while the section stays. */
	private var section = 0
	private var pos: BlockPos? = null

	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { onTick() }
	}

	private fun onTick() {
		val gate = feature.gateToRead()
		if (gate == 0) return
		val level = Minecraft.getInstance().level ?: return
		if (gate != section) {
			val spot = GoldorGates.spot(gate) ?: return
			section = gate
			pos = BlockPos(spot.x, spot.y, spot.z)
		}
		// Set just above for this section.
		val at = pos ?: return
		val id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).block).path
		feature.onGateBlock(gate, GoldorGates.read(id, level.isLoaded(at)))
	}
}
