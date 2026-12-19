package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.mobs.MobKind;
import dev.dungeonkit.core.mobs.MobPairing;
import dev.dungeonkit.core.mobs.MobPairing.Body;
import dev.dungeonkit.core.mobs.StarredMob;
import dev.dungeonkit.core.mobs.StarredName;
import dev.dungeonkit.core.mobs.StarredName.Tag;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Feeds the Starred mobs feature. Every {@link StarredMobsFeature#RESCAN_TICKS} ticks while clearing it reads every
 * named armor stand within {@link StarredMobsFeature#SEARCH_RADIUS} whose name is a marked mob ({@link StarredName}),
 * pairs it with the mob right under it and keeps the mob only if the player can see it
 * ({@link LivingEntity#hasLineOfSight}): visible mobs only, never through walls. Between those scans it only follows
 * the kept mobs' positions, every tick, dropping any that died or unloaded, and tells the feature only on ticks where
 * something changed (a room of mobs standing still allocates nothing). Which body a tag belongs to is
 * {@link MobPairing}'s rule (the mob spawned just before the tag, else the nearest under it; players only for
 * minibosses; each body once). Reads only.
 */
public final class StarredMobScanner {
	private record Tracked(LivingEntity entity, MobKind kind) {}

	private final StarredMobsFeature feature;
	private final List<Tracked> tracked = new ArrayList<>();
	private final List<StarredMob> mobs = new ArrayList<>();
	private final Set<Integer> paired = new HashSet<>();
	private final List<Body> bodies = new ArrayList<>();
	private long tick;
	private boolean failureLogged;

	public StarredMobScanner(StarredMobsFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		tick++;
		if (client.player == null || client.level == null || !feature.active()) {
			tracked.clear();
			mobs.clear();
			return;
		}
		try {
			if (feature.scanDue(tick)) {
				rescan(client, client.player);
				update();
				feature.scan(tick, mobs);
			} else if (!tracked.isEmpty() && update()) {
				feature.move(mobs);
			}
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Starred mob scan failed; further failures are not logged", ex);
			}
		}
	}

	private void rescan(Minecraft client, LocalPlayer player) {
		tracked.clear();
		paired.clear();
		mobs.clear();
		for (ArmorStand stand : client.level.getEntitiesOfClass(ArmorStand.class,
				player.getBoundingBox().inflate(StarredMobsFeature.SEARCH_RADIUS), ArmorStand::hasCustomName)) {
			Component name = stand.getCustomName();
			if (name == null) continue;
			Optional<Tag> tag = StarredName.parse(name.getString());
			if (tag.isEmpty() || !tag.get().alive() || !feature.wants(tag.get().kind())) continue;
			LivingEntity body = under(client, player, stand, tag.get());
			if (body == null) continue;
			paired.add(body.getId());
			if (!player.hasLineOfSight(body)) continue;
			tracked.add(new Tracked(body, tag.get().kind()));
		}
	}

	/**
	 * Brings {@link #mobs} up to date with where the kept mobs are now (dropping the ones that died or unloaded);
	 * false, without allocating, when nothing changed since the last call.
	 */
	private boolean update() {
		boolean changed = false;
		for (int i = tracked.size() - 1; i >= 0; i--) {
			LivingEntity e = tracked.get(i).entity();
			if (e.isRemoved() || e.isDeadOrDying()) {
				tracked.remove(i);
				changed = true;
			}
		}
		if (!changed && mobs.size() == tracked.size()) {
			for (int i = 0; i < tracked.size() && !changed; i++) {
				LivingEntity e = tracked.get(i).entity();
				changed = !mobs.get(i).same(e.getId(), e.getX(), e.getY(), e.getZ(), e.getBbWidth(), e.getBbHeight(),
						e.xo, e.yo, e.zo);
			}
			if (!changed) return false;
		}
		mobs.clear();
		for (Tracked t : tracked) {
			LivingEntity e = t.entity();
			mobs.add(new StarredMob(e.getId(), t.kind(), e.getX(), e.getY(), e.getZ(), e.getBbWidth(),
					e.getBbHeight(), e.xo, e.yo, e.zo));
		}
		return true;
	}

	/**
	 * The mob this tag belongs to ({@link MobPairing}: the one spawned just before the tag if it is in reach, else the
	 * nearest; not an armor stand, not us, not one another tag already took), or null. Of players only Hypixel's NPCs
	 * count (version 2 UUIDs, as NoammAddons' {@code StarMobESP.kt} checks): a teammate is never a miniboss.
	 */
	private LivingEntity under(Minecraft client, LocalPlayer self, ArmorStand stand, Tag tag) {
		double x = stand.getX(), y = stand.getY(), z = stand.getZ();
		AABB area = new AABB(x - MobPairing.SIDE, y - MobPairing.DOWN, z - MobPairing.SIDE, x + MobPairing.SIDE,
				y + MobPairing.UP, z + MobPairing.SIDE);
		List<LivingEntity> near = client.level.getEntitiesOfClass(LivingEntity.class, area,
				e -> !(e instanceof ArmorStand) && e != self && !(e instanceof Player p && p.getUUID().version() != 2));
		if (near.isEmpty()) return null;
		bodies.clear();
		for (LivingEntity e : near) bodies.add(new Body(e.getId(), e.getX(), e.getY(), e.getZ(), e instanceof Player));
		int i = MobPairing.pick(x, y, z, tag.kind(), bodies, paired::contains,
				MobPairing.bodyId(stand.getId(), tag.name()));
		return i < 0 ? null : near.get(i);
	}
}
