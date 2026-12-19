package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.terminal.BoardLayout;

/**
 * One piece of a container GUI on a card: its caption, and the plate with the slots under it.
 *
 * @param caption the sample's caption, shortened to fit the card
 * @param board where a {@link SlotSample#board()} is laid out (its frame is the plate); {@code null} for a piece of a chest
 */
public record SlotPreview(SlotSample sample, String caption, int captionY, Rect plate, BoardLayout board) {
	/** Left edge of the item in slot {@code i}. */
	public int itemX(int i) {
		return plate.x() + Theme.PAD_X + SlotHighlight.FRAME + i % sample.columns() * SlotHighlight.CELL;
	}

	/** Top edge of the item in slot {@code i}. */
	public int itemY(int i) {
		return plate.y() + Theme.PAD_Y + SlotHighlight.FRAME + i / sample.columns() * SlotHighlight.CELL;
	}
}
