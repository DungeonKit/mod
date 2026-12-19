package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.party.SeenTeammates;
import dev.dungeonkit.feature.classtags.ClassTagsFeature;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.scores.DisplaySlot;

/**
 * Feeds the class tags: once a tick, where the teammates are that the game has loaded. Players are matched by the name of
 * their profile, because Hypixel's NPCs are players, too. Reads only.
 */
public final class TeammateScanner {
	private final ClassTagsFeature feature;
	private final SeenTeammates seen = new SeenTeammates();
	private boolean failureLogged;

	public TeammateScanner(ClassTagsFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		try {
			seen.begin();
			boolean scoreLine = false;
			if (client.player != null && client.level != null && feature.active()) {
				scoreLine = client.level.getScoreboard().getDisplayObjective(DisplaySlot.BELOW_NAME) != null;
				List<AbstractClientPlayer> players = client.level.players();
				for (int i = 0; i < players.size(); i++) {
					AbstractClientPlayer p = players.get(i);
					DungeonClass c = feature.classOf(p.getGameProfile().name());
					// The game shows no name over the one the camera is in either.
					if (c == null || p == client.player || p == client.getCameraEntity()) continue;
					if (p.isInvisible() || p.isSpectator() || p.isDeadOrDying()) continue;
					seen.add(p.getId(), c, p.getX(), p.getY(), p.getZ(), p.getBbHeight(), p.xOld, p.yOld, p.zOld);
				}
			}
			feature.onTeammates(seen.end(), scoreLine);
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Looking for teammates failed; further failures are not logged", ex);
			}
		}
	}
}
