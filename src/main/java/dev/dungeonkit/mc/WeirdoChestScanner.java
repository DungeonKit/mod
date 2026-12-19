package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.NamedEntity;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Feeds the Three Weirdos chest finder: on the ticks the feature asks for ({@link ThreeWeirdosFeature#scanDue}, at
 * most once a second while the answer's chest is still missing), lists the named entities within
 * {@link WeirdoChests#SEARCH_RADIUS} of the player and lets the finder test blocks for chests. Reads only.
 */
public final class WeirdoChestScanner {
	private final ThreeWeirdosFeature feature;
	private final List<NamedEntity> nearby = new ArrayList<>();
	private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
	private long tick;
	private boolean failureLogged;

	public WeirdoChestScanner(ThreeWeirdosFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		tick++;
		if (client.player == null || client.level == null || !feature.scanDue(tick)) return;
		try {
			ClientLevel level = client.level;
			nearby.clear();
			for (Entity e : level.getEntities((Entity) null,
					client.player.getBoundingBox().inflate(WeirdoChests.SEARCH_RADIUS), Entity::hasCustomName)) {
				Component name = e.getCustomName();
				if (name != null) nearby.add(new NamedEntity(name.getString(), e.getBlockX(), e.getBlockY(), e.getBlockZ()));
			}
			feature.scan(tick, nearby, (x, y, z) -> {
				Block b = level.getBlockState(probe.set(x, y, z)).getBlock();
				return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST;
			});
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Three Weirdos chest scan failed; further failures are not logged", ex);
			}
		}
	}
}
