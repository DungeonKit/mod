package dev.dungeonkit.core.hud;

import java.util.Objects;

/**
 * Where a HUD element sits, stored relative to an {@link HudAnchor} so it survives resolution and GUI-scale changes
 * (docs/DESIGN.md "Screens"). {@code x}/{@code y} are the gap in GUI pixels between the anchor edge and the element's matching
 * edge, measured inwards: for {@code TOP_RIGHT}, x is the distance from the screen's right edge to the element's right
 * edge. For a centre anchor it's the signed offset of the element from being centred. {@code small}: the element shows its
 * small form, its header line alone (docs/DESIGN.md "HUD editor").
 */
public record HudPosition(HudAnchor anchor, int x, int y, float scale, boolean small) {
	public HudPosition {
		Objects.requireNonNull(anchor);
		scale = HudScale.clamp(scale);
	}

	public HudPosition(HudAnchor anchor, int x, int y, float scale) {
		this(anchor, x, y, scale, false);
	}

	public static HudPosition of(HudAnchor anchor, int x, int y) {
		return new HudPosition(anchor, x, y, HudScale.DEFAULT);
	}

	public HudPosition withScale(float newScale) {
		return new HudPosition(anchor, x, y, newScale, small);
	}

	public HudPosition withSmall(boolean newSmall) {
		return new HudPosition(anchor, x, y, scale, newSmall);
	}

	/**
	 * The element's on-screen rectangle for a screen of {@code screenW}×{@code screenH} and an element of
	 * {@code elemW}×{@code elemH} (already scaled). Kept fully on screen when it fits; pinned to the top-left when not.
	 */
	public Rect toScreen(int screenW, int screenH, int elemW, int elemH) {
		return new Rect(left(screenW, elemW), top(screenH, elemH), elemW, elemH);
	}

	/** Left edge on screen, as in {@link #toScreen}, without allocating (for the per-frame HUD path). */
	public int left(int screenW, int elemW) {
		return clampAxis(axis(anchor.column(), x, screenW, elemW), screenW, elemW);
	}

	/** Top edge on screen, as in {@link #toScreen}, without allocating. */
	public int top(int screenH, int elemH) {
		return clampAxis(axis(anchor.row(), y, screenH, elemH), screenH, elemH);
	}

	/**
	 * The position for an element whose top-left is at ({@code left}, {@code top}), anchored to whichever third of the
	 * screen its centre is in. The inverse of {@link #toScreen} for any on-screen rectangle.
	 */
	public static HudPosition fromScreen(int left, int top, int elemW, int elemH, int screenW, int screenH, float scale) {
		return fromScreen(left, top, elemW, elemH, screenW, screenH, scale, false);
	}

	/** {@link #fromScreen(int, int, int, int, int, int, float)} in the small form or not. */
	public static HudPosition fromScreen(int left, int top, int elemW, int elemH, int screenW, int screenH, float scale,
			boolean small) {
		left = clampAxis(left, screenW, elemW);
		top = clampAxis(top, screenH, elemH);
		int column = HudAnchor.third(left + elemW / 2, screenW);
		int row = HudAnchor.third(top + elemH / 2, screenH);
		return new HudPosition(HudAnchor.of(column, row), offset(column, left, screenW, elemW),
				offset(row, top, screenH, elemH), scale, small);
	}

	private static int axis(int mode, int offset, int screen, int elem) {
		return switch (mode) {
			case 0 -> offset;
			case 1 -> (screen - elem) / 2 + offset;
			default -> screen - elem - offset;
		};
	}

	private static int offset(int mode, int start, int screen, int elem) {
		return switch (mode) {
			case 0 -> start;
			case 1 -> start - (screen - elem) / 2;
			default -> screen - elem - start;
		};
	}

	private static int clampAxis(int start, int screen, int elem) {
		return Math.max(0, Math.min(start, screen - elem));
	}
}
