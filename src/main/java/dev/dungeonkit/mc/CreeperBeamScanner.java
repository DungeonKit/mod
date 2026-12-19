package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.core.puzzle.creeper.CreeperRoom.Spot;
import dev.dungeonkit.core.puzzle.creeper.LanternScan;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Blocks;

/**
 * Feeds the Creeper Beams feature: on the ticks it asks for ({@link CreeperBeamFeature#scanDue}, twice a second while
 * the puzzle is open), lists the creepers within {@link CreeperBeam#SEARCH_RADIUS} of the player, and around the one the
 * feature picks the sea lanterns: in the whole box ({@link CreeperBeam#SCAN_RADIUS} sideways,
 * {@link CreeperBeam#SCAN_BELOW} below, {@link CreeperBeam#SCAN_ABOVE} above) when {@link LanternScan} asks for it,
 * otherwise only among the lantern blocks it already knows. No scan at all outside the puzzle. Reads only.
 *
 * <p>Which block the lanterns are (sea lantern, turning into something else once a pair is done) is unverified.
 */
public final class CreeperBeamScanner {
	private final CreeperBeamFeature feature;
	private final List<Spot> creepers = new ArrayList<>();
	private final List<Lantern> lanterns = new ArrayList<>();
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private long tick;
	private boolean failureLogged;

	public CreeperBeamScanner(CreeperBeamFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		tick++;
		if (client.player == null || client.level == null || !feature.scanDue(tick)) return;
		try {
			double px = client.player.getX(), py = client.player.getY(), pz = client.player.getZ();
			creepers.clear();
			for (Creeper c : client.level.getEntitiesOfClass(Creeper.class,
					client.player.getBoundingBox().inflate(CreeperBeam.SEARCH_RADIUS))) {
				creepers.add(new Spot(c.getX(), c.getY(), c.getZ()));
			}
			lanterns.clear();
			Spot creeper = feature.choose(creepers, px, py, pz);
			if (creeper == null) {
				feature.scan(tick, px, py, pz, false, 0, 0, 0, lanterns);
				return;
			}
			int bx = Mth.floor(creeper.x()), by = Mth.floor(creeper.y()), bz = Mth.floor(creeper.z());
			LanternScan scan = feature.lanternScan();
			if (scan.fullDue(tick, bx, by, bz)) {
				readBox(client.level, bx, by, bz);
				scan.full(tick, bx, by, bz, lanterns);
			} else {
				List<Lantern> watched = scan.watched();
				for (int i = 0; i < watched.size(); i++) {
					Lantern l = watched.get(i);
					if (isLantern(client.level, l.x(), l.y(), l.z())) lanterns.add(l);
				}
			}
			feature.scan(tick, px, py, pz, true, creeper.x(), creeper.y(), creeper.z(), lanterns);
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Creeper Beams scan failed; further failures are not logged", ex);
			}
		}
	}

	private void readBox(ClientLevel level, int bx, int by, int bz) {
		int r = CreeperBeam.SCAN_RADIUS;
		for (int x = bx - r; x <= bx + r; x++) {
			for (int y = by - CreeperBeam.SCAN_BELOW; y <= by + CreeperBeam.SCAN_ABOVE; y++) {
				for (int z = bz - r; z <= bz + r; z++) {
					if (isLantern(level, x, y, z)) lanterns.add(new Lantern(x, y, z));
				}
			}
		}
	}

	private boolean isLantern(ClientLevel level, int x, int y, int z) {
		return level.getBlockState(pos.set(x, y, z)).getBlock() == Blocks.SEA_LANTERN;
	}
}
