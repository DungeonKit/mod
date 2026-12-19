package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.puzzle.blaze.BlazeName;
import dev.dungeonkit.core.puzzle.blaze.BlazeName.Health;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Blaze;
import dev.dungeonkit.core.puzzle.blaze.TagPairing;
import dev.dungeonkit.core.puzzle.blaze.TagPairing.Point;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;

/**
 * Feeds the Higher or Lower feature: on the ticks it asks for ({@link HigherOrLowerFeature#scanDue}, a few times a
 * second while the puzzle is open), reads every named armor stand within {@link HigherOrLower#SEARCH_RADIUS} of the
 * player whose name is a blaze's health ({@link BlazeName}) and pairs it with a blaze under it ({@link TagPairing}:
 * each blaze to one tag). A dying blaze is left out at once, so the next one is marked without waiting for its death
 * to end. The blaze's entity id keys it (stable while loaded), its feet place the highlight. A tag with no blaze
 * under it is skipped. Reads only.
 */
public final class BlazeScanner {
	/** How far under the name tag (and to the side) the blaze's feet may be. */
	private static final double PAIR_DOWN = 3.5;
	private static final double PAIR_SIDE = 1.0;

	private final HigherOrLowerFeature feature;
	private final List<Blaze> blazes = new ArrayList<>();
	private final List<Point> tags = new ArrayList<>();
	private final List<Long> healths = new ArrayList<>();
	private final List<net.minecraft.world.entity.monster.Blaze> bodies = new ArrayList<>();
	private final List<Point> bodySpots = new ArrayList<>();
	private long tick;
	private boolean failureLogged;

	public BlazeScanner(HigherOrLowerFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		tick++;
		if (client.player == null || client.level == null || !feature.scanDue(tick)) return;
		try {
			blazes.clear();
			tags.clear();
			healths.clear();
			bodies.clear();
			bodySpots.clear();
			AABB area = client.player.getBoundingBox().inflate(HigherOrLower.SEARCH_RADIUS);
			for (ArmorStand stand : client.level.getEntitiesOfClass(ArmorStand.class, area, ArmorStand::hasCustomName)) {
				Component name = stand.getCustomName();
				if (name == null) continue;
				Optional<Health> health = BlazeName.parse(name.getString());
				if (health.isEmpty()) continue;
				tags.add(new Point(stand.getX(), stand.getY(), stand.getZ()));
				healths.add(health.get().max());
			}
			if (!tags.isEmpty()) {
				// Grown by the pairing reach, so that a blaze under a tag at the edge is found too.
				for (net.minecraft.world.entity.monster.Blaze b : client.level.getEntitiesOfClass(
						net.minecraft.world.entity.monster.Blaze.class, area.inflate(PAIR_SIDE, PAIR_DOWN, PAIR_SIDE),
						b -> !b.isDeadOrDying())) {
					bodies.add(b);
					bodySpots.add(new Point(b.getX(), b.getY(), b.getZ()));
				}
				int[] paired = TagPairing.pair(tags, bodySpots, PAIR_DOWN, PAIR_SIDE);
				for (int t = 0; t < paired.length; t++) {
					if (paired[t] < 0) continue;
					net.minecraft.world.entity.monster.Blaze body = bodies.get(paired[t]);
					blazes.add(new Blaze(body.getId(), healths.get(t), body.getX(), body.getY(), body.getZ()));
				}
			}
			feature.scan(tick, client.player.getX(), client.player.getY(), client.player.getZ(), blazes);
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Higher or Lower blaze scan failed; further failures are not logged", ex);
			}
		}
	}
}
