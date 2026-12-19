package dev.dungeonkit.core.terminal.board;

/**
 * The terminal board's "Animation" option (docs/DESIGN.md "Terminal board"): whether a done tile eases out. {@link #THEME}
 * moves where the theme moves (Cryptlight and Vigil, not Competitive); Reduce motion stops it in every case.
 */
public enum BoardAnimation { THEME, ON, OFF }
