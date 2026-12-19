package dev.dungeonkit.ui.terminal;

/**
 * How a board is drawn this frame, from the Terminal helper's options (docs/DESIGN.md "Terminal board").
 *
 * @param marks "Solution marks": off draws every tile as {@link BoardPaint#shown} says
 * @param hover "Hover highlight": off lights no edge under the mouse
 * @param feedback the board's eases and flashes
 * @param now the time the feedback is read at
 * @param flash a wrong click's edge colour (danger, or its colourblind swap)
 */
public record BoardView(boolean marks, boolean hover, BoardFeedback feedback, long now, int flash) {}
