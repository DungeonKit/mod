package dev.dungeonkit.core.event;

import dev.dungeonkit.core.text.Text;

/**
 * The text above the hotbar was set. Hypixel sends it several times a second, mostly with the same words and other numbers.
 *
 * @param plain the text with formatting codes stripped by the producer; what every feature reads
 * @param raw   the text as the game gave it, for {@code core.capture} only
 */
public record ActionBarEvent(String plain, String raw) {
	/** From the text as the game gave it. */
	public static ActionBarEvent of(String raw) {
		return new ActionBarEvent(Text.cleanLine(raw), raw);
	}
}
