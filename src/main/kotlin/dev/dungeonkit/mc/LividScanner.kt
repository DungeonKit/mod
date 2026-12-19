package dev.dungeonkit.mc

import dev.dungeonkit.core.boss.Livid
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.feature.livid.RealLividFeature
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.player.Player

/**
 * Feeds [RealLividFeature]: every tick in the floor 5 boss reads the block at the ceiling's wool ([Livid.WOOL_X] …) and finds the
 * player entity named after the real Livid ("Hockey Livid"), boxed only while the player can see it (never through walls, as the
 * starred mobs). Reads only.
 */
class LividScanner(private val feature: RealLividFeature) {
	private val wool = BlockPos(Livid.WOOL_X, Livid.WOOL_Y, Livid.WOOL_Z)
	private var body: Player? = null

	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { onTick() }
	}

	private fun onTick() {
		val client = Minecraft.getInstance()
		val player = client.player
		val level = client.level
		if (player == null || level == null || !feature.active()) {
			body = null
			return
		}
		feature.onWool(BuiltInRegistries.BLOCK.getKey(level.getBlockState(wool).block).path)
		val real = feature.real()
		if (real == null) {
			body = null
			feature.lost()
			return
		}
		var b = body
		if (b == null || b.isRemoved || b.level() !== level || b.gameProfile.name() != real.bodyName) {
			b = level.players().firstOrNull { it.gameProfile.name() == real.bodyName }
			body = b
		}
		if (b == null || b.isDeadOrDying || !player.hasLineOfSight(b)) {
			feature.lost()
			return
		}
		feature.see(b.x, b.y, b.z, b.xo, b.yo, b.zo, b.bbWidth.toDouble(), b.bbHeight.toDouble())
	}
}
