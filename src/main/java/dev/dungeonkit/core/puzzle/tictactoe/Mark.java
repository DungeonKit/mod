package dev.dungeonkit.core.puzzle.tictactoe;

/** What a Tic Tac Toe square holds. */
public enum Mark {
	EMPTY, X, O;

	/** The other player's mark; {@link #EMPTY} stays empty. */
	public Mark other() {
		return switch (this) {
			case X -> O;
			case O -> X;
			case EMPTY -> EMPTY;
		};
	}
}
