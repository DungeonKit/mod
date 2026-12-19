package dev.dungeonkit.mc

import dev.dungeonkit.core.device.ArrowAlign
import dev.dungeonkit.core.event.EventBus
import dev.dungeonkit.core.event.TickEvent
import dev.dungeonkit.feature.arrows.ArrowAlignFeature
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB

/**
 * Feeds [ArrowAlignFeature]: every tick in Goldor's phase, while the player is near the third device, reads the item frames holding an
 * arrow on its wall and their rotation. Reads only.
 */
class ArrowAlignScanner(private val feature: ArrowAlignFeature) {
	private val wall = AABB(ArrowAlign.X.toDouble(), ArrowAlign.Y.toDouble(), ArrowAlign.Z.toDouble(),
		ArrowAlign.X + 1.0, ArrowAlign.Y + ArrowAlign.SIDE.toDouble(), ArrowAlign.Z + ArrowAlign.SIDE.toDouble())
	private val now = IntArray(ArrowAlign.SIZE)

	/** On the bus, which contains and logs a failure. */
	fun register(bus: EventBus) {
		bus.subscribe(TickEvent::class.java) { onTick() }
	}

	private fun onTick() {
		val client = Minecraft.getInstance()
		val player = client.player
		val level = client.level
		if (player == null || level == null || !feature.active()) return
		if (player.distanceToSqr(wall.center) > NEAR * NEAR) {
			feature.forget()
			return
		}
		now.fill(ArrowAlign.EMPTY)
		for (frame in level.getEntitiesOfClass(ItemFrame::class.java, wall) { it.item.`is`(Items.ARROW) }) {
			val pos = frame.blockPosition()
			if (pos.x != ArrowAlign.X) continue
			val i = ArrowAlign.index(pos.y, pos.z)
			if (i >= 0) now[i] = frame.rotation
		}
		feature.onWall(now)
	}

	private companion object {
		/** Blocks from the wall's middle within which it is read: the labels are culled farther away anyway. */
		const val NEAR = 20.0
	}
}
