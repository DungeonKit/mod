package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.terminal.board.Board;

/**
 * A terminal board on a settings card (docs/DESIGN.md "Terminal board", "Settings card"): a small board in the current look
 * with what the options do to it, so "Solution marks" off and "Board size" show before a terminal is ever opened.
 *
 * @param marks the "Solution marks" option
 * @param size the "Board size" option as a factor ({@code 1.5} for 150 %); the card may shrink the board to fit
 */
public record BoardSample(Board board, boolean marks, double size) {}
