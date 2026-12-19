package dev.dungeonkit.core.terminal.board;

import dev.dungeonkit.core.terminal.board.Board.Tile;
import java.util.Optional;

/**
 * The one place the mod turns a player's click into a container click (docs/DESIGN.md "Terminal board", the click rules).
 * One mouse click of the player on a tile is at most one {@link SlotClicks#click} on that tile's slot, sent at once;
 * nothing is queued, repeated, sent for another slot or sent on a timer.
 */
public final class BoardClicks {
	/** What became of a player's click. */
	public enum Outcome {
		/** One click on the tile's slot was sent. */
		SENT,
		/** Not on a tile. */
		GAP,
		/** Neither left nor right button. */
		BUTTON,
		/** The tile is waiting for the server ({@link PendingClicks}). */
		PENDING,
		/** "Block wrong clicks" is on and the click was wrong. */
		BLOCKED
	}

	private final SlotClicks out;
	private final PendingClicks pending;

	public BoardClicks(SlotClicks out, PendingClicks pending) {
		this.out = out;
		this.pending = pending;
	}

	/**
	 * The container click's button for the game's mouse button: the game numbers them 1 (left), 2 (middle), 3 (right), a
	 * container click wants 0 (left) or 1 (right), as the chest screen turns them. Any other button is -1, which {@link
	 * #press} doesn't send.
	 */
	public static int button(int mouseButton) {
		return switch (mouseButton) {
			case 1 -> 0;
			case 3 -> 1;
			default -> -1;
		};
	}

	/**
	 * The player pressed {@code button} over {@code tile} (empty over a gap or outside the board).
	 *
	 * @param blockWrong the "Block wrong clicks" option: a wrong click ({@link Tile#wrong}) is just not sent
	 */
	public Outcome press(Optional<Tile> tile, int button, boolean blockWrong, long now) {
		if (tile.isEmpty()) return Outcome.GAP;
		if (button != 0 && button != 1) return Outcome.BUTTON;
		Tile t = tile.get();
		if (pending.pending(t.slot(), now)) return Outcome.PENDING;
		if (blockWrong && t.wrong(button)) return Outcome.BLOCKED;
		out.click(t.slot(), button);
		pending.clicked(t.item(), now);
		return Outcome.SENT;
	}
}
