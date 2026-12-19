package dev.dungeonkit.mc;

import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.feature.lowhealth.LowHealthFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Feeds the low health warning the local player's health and maximum each tick, as the game has them. Reads only. */
public final class HealthReader {
	private final LowHealthFeature feature;

	public HealthReader(LowHealthFeature feature) {
		this.feature = feature;
	}

	/** On the bus, which contains and logs a failure. */
	public void register(EventBus bus) {
		bus.subscribe(TickEvent.class, e -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null) feature.onHealth(0, 0, true);
			else feature.onHealth(player.getHealth(), player.getMaxHealth(), player.isDeadOrDying() || player.isSpectator());
		});
	}
}
