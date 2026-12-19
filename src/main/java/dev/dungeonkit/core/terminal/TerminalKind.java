package dev.dungeonkit.core.terminal;

/** The F7/M7 terminal GUIs, told apart by their container title. */
public enum TerminalKind {
	/** "Click in order!": panes numbered by stack count, lowest first. */
	IN_ORDER(true),
	/** "What starts with: 'X'?": every item whose name starts with the letter. */
	STARTS_WITH(true),
	/** "Select all the RED items!": every item of that colour. */
	SELECT_COLOUR(true),
	/** "Correct all the panes!": turn every red pane green. */
	PANES(true),
	/** "Change all to same color!": panes that step through a cycle of colours ({@link SameColour}). */
	SAME_COLOUR(true),
	/** "Click the button on time!": a pane moves along a lane; click the lane's button when it is under the magenta one. */
	ON_TIME(true);

	private final boolean solved;

	TerminalKind(boolean solved) {
		this.solved = solved;
	}

	/** Whether the helper knows this kind (its board, and slot marks where the kind has any). Every kind does now. */
	public boolean solved() {
		return solved;
	}
}
