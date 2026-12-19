package dev.dungeonkit.core.hud;

/**
 * How large the game draws its sidebar: the sum in vanilla's {@code Hud.displayScoreboardSidebar} (26.3). It stands at the
 * right edge, a third of its lines below the middle of the screen, with the title above them.
 *
 * @param textWidth the widest of the title and the lines ({@link #lineWidth})
 * @param lines     lines below the title, at most 15
 */
public record SidebarSize(int textWidth, int lines) {
	private static final int LINE = 9;
	/** From the text's right end to the screen's edge. The background goes on for 2 of them, and 2 px left of the text. */
	private static final int RIGHT = 3;
	private static final int MARGIN = 2;

	/** Width of a line: its text and, unless the server leaves it out, ": " ({@code colon} px) and the score. */
	public static int lineWidth(int text, int score, int colon) {
		return text + (score > 0 ? colon + score : 0);
	}

	/** Where its background is on a screen of {@code screenW}×{@code screenH} GUI px. */
	public Rect on(int screenW, int screenH) {
		int bottom = screenH / 2 + lines * LINE / 3;
		int height = lines * LINE + LINE + 1;
		return new Rect(screenW - RIGHT - textWidth - MARGIN, bottom - height, textWidth + 2 * MARGIN, height);
	}

	/** One as large as both. */
	public SidebarSize or(SidebarSize other) {
		if (other == null || (other.textWidth <= textWidth && other.lines <= lines)) return this;
		return new SidebarSize(Math.max(textWidth, other.textWidth), Math.max(lines, other.lines));
	}
}
