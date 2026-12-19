package dev.dungeonkit.core.event;

import dev.dungeonkit.core.text.Text;

/**
 * The small line under the screen title was set.
 *
 * @param plain the text with formatting codes stripped by the producer
 */
public record SubtitleEvent(String plain) {
	/** From the text as the game gave it. */
	public static SubtitleEvent of(String raw) {
		return new SubtitleEvent(Text.cleanLine(raw));
	}
}
