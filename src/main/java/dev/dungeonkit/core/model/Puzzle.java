package dev.dungeonkit.core.model;

/**
 * A puzzle row from the tab list, e.g. "Three Weirdos: [✔]". Unrevealed puzzles show as "???".
 */
public record Puzzle(String name, State state) {
	public enum State {
		/** Not done yet ({@code [✦]}). */
		PENDING,
		/** Solved ({@code [✔]}). */
		SOLVED,
		/** Failed ({@code [✖]}). */
		FAILED
	}

	public boolean revealed() {
		return !name.equals("???");
	}
}
