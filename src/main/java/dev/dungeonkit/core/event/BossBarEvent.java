package dev.dungeonkit.core.event;

import dev.dungeonkit.core.text.Text;

/**
 * A boss bar is on screen. Posted for every bar at each poll, changed or not.
 *
 * @param plain the name over the bar with formatting codes stripped by the producer
 */
public record BossBarEvent(String plain) {
	/** From the name as the game gave it. */
	public static BossBarEvent of(String raw) {
		return new BossBarEvent(Text.cleanLine(raw));
	}
}
