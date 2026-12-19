package dev.dungeonkit.mc

import dev.dungeonkit.DungeonKit
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.mobs.MobPairing
import dev.dungeonkit.core.mobs.StarredName
import dev.dungeonkit.core.target.BossBarReader
import dev.dungeonkit.core.target.BossHealth
import dev.dungeonkit.core.target.TagOver
import dev.dungeonkit.core.target.Target
import dev.dungeonkit.feature.target.TargetCardFeature
import dev.dungeonkit.mc.mixin.BossHealthOverlayAccessor
import dev.dungeonkit.ui.draw.UiDraw
import java.util.function.Supplier
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult

/**
 * Feeds the target card. Every tick in a dungeon it picks the living entity under the crosshair up to
 * [TargetCardFeature.REACH] blocks away, stopped by blocks (so never through a wall), and turns it into a [Target]: a teammate
 * when it is a player of the tab list's party, a marked mob when a starred or miniboss name tag floats over it ([TagOver]: the
 * tag spawned right after the body, else one in reach above it). A mob the player hits counts too, wherever the crosshair is
 * then (a bow shot, a swing that turned the camera). Anything else is no target. Reads only.
 */
class TargetScanner(private val feature: TargetCardFeature, private val state: Supplier<DungeonState?>) {
	private val tags = TagOver()

	/** Cleans a bar's name only when the game swaps it, and gives the same target back while the bar is unchanged. */
	private val bars = BossBarReader<Component> { it.string }
	private var failureLogged = false

	fun register() {
		// Faces on the card: the skin of the player with that id while the world has them.
		UiDraw.skins { id -> (Minecraft.getInstance().level?.getEntity(id) as? AbstractClientPlayer)?.skin }
		ClientTickEvents.END_CLIENT_TICK.register(::onTick)
		AttackEntityCallback.EVENT.register { _, level, _, entity, _ ->
			if (level.isClientSide && feature.active()) guarded { feature.see(target(Minecraft.getInstance(), entity)) }
			InteractionResult.PASS
		}
	}

	private fun onTick(client: Minecraft) {
		val player = client.player
		if (player == null || client.level == null || !feature.active()) {
			feature.see(null)
			return
		}
		guarded { feature.see(target(client, picked(player)), if (feature.bosses()) boss(client) else null) }
	}

	/**
	 * The first boss bar on screen whose boss's health is known ([BossHealth], read through [BossBarReader]), as a target;
	 * else null.
	 */
	private fun boss(client: Minecraft): Target? {
		val overlay = client.gui.hud.bossOverlay as? BossHealthOverlayAccessor ?: return null
		val s = state.get() ?: return null
		// A plain loop: this runs every tick, and the map has at most a few bars.
		for (bar in overlay.`dungeonkit$bars`().values) {
			bars.read(bar.name, bar.progress, s.floor())?.let { return it }
		}
		return null
	}

	private inline fun guarded(block: () -> Unit) {
		try {
			block()
		} catch (ex: RuntimeException) {
			if (!failureLogged) {
				failureLogged = true
				DungeonKit.LOG.error("Target card scan failed; further failures are not logged", ex)
			}
		}
	}

	/** What the card says about [e], or null when it is neither a teammate nor a marked mob. */
	private fun target(client: Minecraft, e: Entity?): Target? {
		val body = e as? LivingEntity ?: return null
		val level = client.level
		if (level == null || body.isRemoved) return null
		if (body is Player) {
			val s = state.get() ?: return null
			TagOver.teammate(s.party(), body.gameProfile.name())?.let { return Target.teammate(body.id, it, -1, -1) }
			// A player-shaped miniboss (Shadow Assassin, Lost Adventurer) carries a tag like any mob.
		}
		return tagOver(client, body)?.let { Target.mob(body.id, it) }
	}

	/** The marked mob tag floating over [body]: the one spawned right after it, else the nearest in reach ([TagOver]). */
	private fun tagOver(client: Minecraft, body: LivingEntity): StarredName.Tag? {
		val level = client.level ?: return null
		val x = body.x
		val y = body.y
		val z = body.z
		val area = AABB(x - MobPairing.SIDE, y - MobPairing.UP, z - MobPairing.SIDE, x + MobPairing.SIDE, y + MobPairing.DOWN,
			z + MobPairing.SIDE)
		tags.start(body.id, x, y, z)
		for (stand in level.getEntitiesOfClass(ArmorStand::class.java, area, ArmorStand::hasCustomName)) {
			val tag = stand.customName?.let { StarredName.parse(it.string).orElse(null) } ?: continue
			if (tags.offer(stand.id, tag, stand.x, stand.y, stand.z)) break
		}
		return tags.best
	}

	private companion object {
		/** The living entity under the crosshair within reach and in line of sight, or null. */
		fun picked(player: LocalPlayer): Entity? {
			val hit = ProjectileUtil.getHitResultOnViewVector(player,
				{ it is LivingEntity && it !is ArmorStand && !it.isSpectator && it.isPickable && !it.isInvisible },
				TargetCardFeature.REACH)
			return if (hit is EntityHitResult && hit.type == HitResult.Type.ENTITY) hit.entity else null
		}
	}
}
