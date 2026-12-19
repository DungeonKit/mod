package dev.dungeonkit.core.event;

import dev.dungeonkit.core.text.Text;

/**
 * A game chat line (not the action bar).
 *
 * @param plain the text with formatting codes stripped by the producer; what every feature reads
 * @param raw   the text as the game gave it, for {@code core.capture} only
 */
public record ChatLineEvent(String plain, String raw) {
	/** From the text as the game gave it. */
	public static ChatLineEvent of(String raw) {
		return new ChatLineEvent(Text.cleanLine(raw), raw);
	}

	/** A line without formatting. */
	public ChatLineEvent(String plain) {
		this(plain, plain);
	}
}
