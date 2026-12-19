package dev.dungeonkit.ui.terminal;

import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.BoardAnimation;
import dev.dungeonkit.core.terminal.board.BoardClicks.Outcome;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.ui.Look;
import java.util.Arrays;
import java.util.Optional;

/**
 * The board's short answers to the player (docs/DESIGN.md "Terminal board", feedback): a tile that turns done eases into its
 * done look over {@link #EASE_MS}, and a wrong click flashes the tile's edge for {@link #FLASH_MS}. Kept per slot; the
 * time always comes from the caller, so nothing here reads a clock. One per board: a new container or a new practice deal
 * starts a new one or calls {@link #reset}.
 */
public final class BoardFeedback {
	/** How long a done tile takes to fade to its done look. */
	public static final long EASE_MS = 120;
	/** How long a wrong click's edge stays up. */
	public static final long FLASH_MS = 250;
	/** More slots than any chest has (6 rows of 9). */
	static final int SLOTS = 54;

	private final Status[] last = new Status[SLOTS];
	private final Status[] from = new Status[SLOTS];
	private final long[] doneAt = new long[SLOTS];
	private final long[] flashAt = new long[SLOTS];

	public BoardFeedback() {
		reset();
	}

	/**
	 * Whether a done tile eases out: {@link BoardAnimation#THEME} where the theme has any motion (Competitive has none),
	 * {@link BoardAnimation#ON} always, never with Reduce motion on.
	 */
	public static boolean animates(BoardAnimation choice, Look look, boolean reduceMotion) {
		if (reduceMotion) return false;
		return switch (choice) {
			case THEME -> look.spec().motion() != Motion.NONE;
			case ON -> true;
			case OFF -> false;
		};
	}

	/** Forgets everything: a new container or a new deal. */
	public void reset() {
		Arrays.fill(last, null);
		Arrays.fill(from, null);
		Arrays.fill(doneAt, Long.MIN_VALUE);
		Arrays.fill(flashAt, Long.MIN_VALUE);
	}

	/**
	 * The board changed: a tile that was something else and is {@link Status#DONE} now starts easing at {@code now}, if
	 * {@code animate}. The first board after a reset only sets what was seen.
	 */
	public void seen(Board board, long now, boolean animate) {
		for (Tile t : board.tiles()) {
			int slot = t.slot();
			if (slot < 0 || slot >= SLOTS) continue;
			Status before = last[slot];
			if (animate && t.status() == Status.DONE && before != null && before != Status.DONE) {
				from[slot] = before;
				doneAt[slot] = now;
			} else if (t.status() != Status.DONE) {
				doneAt[slot] = Long.MIN_VALUE;
			}
			last[slot] = t.status();
		}
	}

	/**
	 * The player's click on {@code tile} with container button {@code button} came to {@code outcome}: a wrong one (sent,
	 * or kept back by "Block wrong clicks") flashes the tile.
	 *
	 * @return whether a click was sent, so the click sound is due
	 */
	public boolean clicked(Optional<Tile> tile, int button, Outcome outcome, long now) {
		if ((outcome == Outcome.SENT || outcome == Outcome.BLOCKED) && tile.isPresent() && tile.get().wrong(button)) {
			int slot = tile.get().slot();
			if (slot >= 0 && slot < SLOTS) flashAt[slot] = now;
		}
		return outcome == Outcome.SENT;
	}

	/** Whether {@code slot}'s wrong-click edge is up at {@code now}. */
	public boolean flashing(int slot, long now) {
		if (slot < 0 || slot >= SLOTS || flashAt[slot] == Long.MIN_VALUE) return false;
		long d = now - flashAt[slot];
		return d >= 0 && d < FLASH_MS;
	}

	/**
	 * How far {@code slot} is on its way to the done look, eased out: 0 just turned done, 1 there (and for every tile that
	 * isn't easing).
	 */
	public float done(int slot, long now) {
		if (slot < 0 || slot >= SLOTS || doneAt[slot] == Long.MIN_VALUE) return 1f;
		long d = now - doneAt[slot];
		if (d < 0) return 0f;
		if (d >= EASE_MS) return 1f;
		float t = 1f - (float) d / EASE_MS;
		return 1f - t * t * t;
	}

	/** The status {@code slot} eases from while {@link #done} is under 1. */
	public Optional<Status> from(int slot) {
		return slot < 0 || slot >= SLOTS ? Optional.empty() : Optional.ofNullable(from[slot]);
	}
}
