package dev.dungeonkit.core.theme;

/**
 * Something wrong in a theme pack, said so the player can fix it (shown in the picker and the log). A problem never stops the
 * game: the value in question comes from the parent instead.
 *
 * @param theme the pack's id
 * @param key   where: "colours.accent", "panel.padX", "extends", or "theme.json" for the whole file
 * @param message what is wrong and what is used instead, one sentence
 */
public record ThemeProblem(String theme, String key, String message) {
	@Override
	public String toString() {
		return theme + ": " + key + ": " + message;
	}
}
