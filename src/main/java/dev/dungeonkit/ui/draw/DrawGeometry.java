package dev.dungeonkit.ui.draw;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.DotShape;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.SelectionFrame;
import dev.dungeonkit.ui.Theme;

/**
 * The pixel maths behind {@link UiDraw}, kept free of Minecraft so it is unit-tested: which rectangles make a
 * slab, a selection's brackets, a slot's mark or a bar, and where the parts of alerts and toasts, tooltips, row dots, notes and switch
 * knobs go. Fills go to a {@link FillSink} as half-open rectangles (x0, y0) .. (x1, y1), exactly like vanilla's
 * {@code fill}. No two fills of one shape overlap, so a translucent colour never shows darker seams or corners.
 */
public final class DrawGeometry {
	private DrawGeometry() {}

	/** Where fills go: vanilla's {@code GuiGraphicsExtractor.fill} in the game, a recorder in tests. */
	@FunctionalInterface
	public interface FillSink {
		void fill(int x0, int y0, int x1, int y1, int argb);

		/**
		 * {@code count} single-pixel dots on row {@code y}, at {@code x}, {@code x + 2}, ...: a dotted rule. One fill per dot here;
		 * the game's sink draws the whole run as one strip of a texture ({@code UiDraw.dots}).
		 */
		default void dots(int x, int y, int count, int argb) {
			for (int i = 0; i < count; i++) fill(x + 2 * i, y, x + 2 * i + 1, y + 1, argb);
		}
	}

	/** Height of a line's letters with their descenders, for centring text. */
	private static final int GLYPH_HEIGHT = 8;
	/** Gap between a switch's edge and its knob: the slab's border and 1 px of its fill. */
	public static final int KNOB_INSET = 2;

	/** Whether a colour shows at all: the game keeps an object for every fill, also for an invisible one. */
	private static boolean seen(int argb) {
		return argb >>> 24 != 0;
	}

	/**
	 * A slab (docs/DESIGN.md "Identity"): the game's own tooltip shape, corners cut by 1 px, one 1 px {@code border} and {@code fill}
	 * inside. Nothing lit, nothing shaded. Smaller than 3×3 draws nothing: the corners would meet.
	 */
	public static void slab(FillSink s, int x, int y, int w, int h, int fill, int border) {
		if (w < 3 || h < 3) return;
		int r = x + w, b = y + h;
		if (seen(border)) {
			s.fill(x + 1, y, r - 1, y + 1, border);
			s.fill(x + 1, b - 1, r - 1, b, border);
			s.fill(x, y + 1, x + 1, b - 1, border);
			s.fill(r - 1, y + 1, r, b - 1, border);
		}
		if (seen(fill)) s.fill(x + 1, y + 1, r - 1, b - 1, fill);
	}

	/**
	 * A slab with {@code square} corners (Orbit's plate) or cut ones ({@link #slab}): the square one is a whole 1 px frame in
	 * {@code border} round {@code fill}, its four sides not overlapping. Smaller than 3×3 draws nothing.
	 */
	public static void slab(FillSink s, int x, int y, int w, int h, int fill, int border, boolean square) {
		if (!square) {
			slab(s, x, y, w, h, fill, border);
			return;
		}
		if (w < 3 || h < 3) return;
		int r = x + w, b = y + h;
		if (seen(border)) {
			s.fill(x, y, r, y + 1, border);
			s.fill(x, b - 1, r, b, border);
			s.fill(x, y + 1, x + 1, b - 1, border);
			s.fill(r - 1, y + 1, r, b - 1, border);
		}
		if (seen(fill)) s.fill(x + 1, y + 1, r - 1, b - 1, fill);
	}

	/**
	 * A header rule from {@code x0} to {@code x1} (half-open) on row {@code y}: one line, or {@code dotted} (Orbit's orbit) a
	 * pixel on and a pixel off, starting one pixel in so both ends leave a gap before whatever stands there. Whole pixels only.
	 */
	public static void rule(FillSink s, int x0, int x1, int y, int argb, boolean dotted) {
		if (x1 <= x0 || !seen(argb)) return;
		if (!dotted) {
			s.fill(x0, y, x1, y + 1, argb);
			return;
		}
		int count = dotCount(x0, x1);
		if (count > 0) s.dots(x0 + 1, y, count, argb);
	}

	/** How many dots a dotted rule from {@code x0} to {@code x1} has: one every second pixel from {@code x0 + 1}, short of {@code x1 - 1}. */
	public static int dotCount(int x0, int x1) {
		return Math.max(0, (x1 - x0 - 1) / 2);
	}

	/** Solid (x, y, w, h) with the four corner pixels left out; below 3×3 a plain rectangle, nothing if empty. */
	public static void roundedFill(FillSink s, int x, int y, int w, int h, int fill) {
		if (w <= 0 || h <= 0) return;
		if (w < 3 || h < 3) {
			s.fill(x, y, x + w, y + h, fill);
			return;
		}
		s.fill(x + 1, y, x + w - 1, y + h, fill);
		s.fill(x, y + 1, x + 1, y + h - 1, fill);
		s.fill(x + w - 1, y + 1, x + w, y + h - 1, fill);
	}

	/** Thickness of a bracket, and how long its arms get on an element that has the room. */
	private static final int BRACKET = 2, BRACKET_ARM = 8;

	/**
	 * Four corner brackets just inside (x, y, w, h), like a viewfinder: the upper two in {@code top}, the lower two in
	 * {@code foot}. The arms take up at most a third of the shorter side, so the sides stay open. Smaller than 6×6 draws nothing.
	 */
	public static void brackets(FillSink s, int x, int y, int w, int h, int top, int foot) {
		int arm = Math.min(BRACKET_ARM, Math.min(w, h) / 3);
		if (arm < BRACKET) return;
		int r = x + w, b = y + h;
		s.fill(x, y, x + arm, y + BRACKET, top);
		s.fill(r - arm, y, r, y + BRACKET, top);
		s.fill(x, y + BRACKET, x + BRACKET, y + arm, top);
		s.fill(r - BRACKET, y + BRACKET, r, y + arm, top);
		s.fill(x, b - BRACKET, x + arm, b, foot);
		s.fill(r - arm, b - BRACKET, r, b, foot);
		s.fill(x, b - arm, x + BRACKET, b - BRACKET, foot);
		s.fill(r - BRACKET, b - arm, r, b - BRACKET, foot);
	}

	/** Rows of the notch at each end of a guide; its widest row reaches this far to either side. */
	private static final int NOTCH = 2;

	/**
	 * A guide across the whole screen: a 1px line at {@code line}, {@code length} long, with a 1px {@code glow} on both sides
	 * and a small notch at each end that points inwards.
	 */
	public static void guide(FillSink s, int line, int length, boolean vertical, int colour, int glow) {
		for (int i = 0; i < NOTCH; i++) {
			along(s, line, NOTCH - i, i, i + 1, vertical, colour);
			along(s, line, NOTCH - i, length - 1 - i, length - i, vertical, colour);
		}
		along(s, line, 0, NOTCH, length - NOTCH, vertical, colour);
		along(s, line - 1, 0, NOTCH, length - NOTCH, vertical, glow);
		along(s, line + 1, 0, NOTCH, length - NOTCH, vertical, glow);
	}

	/** Fills {@code half} px to either side of {@code line}, from {@code from} to {@code to} along it. */
	private static void along(FillSink s, int line, int half, int from, int to, boolean vertical, int colour) {
		if (!seen(colour)) return;
		if (vertical) s.fill(line - half, from, line + half + 1, to, colour);
		else s.fill(from, line - half, to, line + half + 1, colour);
	}

	/**
	 * Mark round the item at (x, y) of a slot ({@link SlotHighlight}): the cell as a slab's outline with {@code fill} inside,
	 * and a 1px {@code line} along the inside of it, open at the bottom right where the stack count is
	 * ({@link SlotHighlight#COUNT_LEFT}, {@link SlotHighlight#COUNT_TOP}).
	 */
	public static void slotMark(FillSink s, int x, int y, int fill, int outline, int line) {
		slab(s, x - SlotHighlight.FRAME, y - SlotHighlight.FRAME, SlotHighlight.CELL, SlotHighlight.CELL, fill, outline);
		int right = x + SlotHighlight.ITEM - 1, bottom = y + SlotHighlight.ITEM - 1;
		s.fill(x + 1, y, right, y + 1, line);
		s.fill(x, y + 1, x + 1, bottom, line);
		s.fill(right, y + 1, right + 1, y + SlotHighlight.COUNT_TOP, line);
		s.fill(x + 1, bottom, x + SlotHighlight.COUNT_LEFT, bottom + 1, line);
		// The outline cuts the corners; so does the line.
		s.fill(x + 1, y + 1, x + 2, y + 2, line);
		s.fill(right - 1, y + 1, right, y + 2, line);
		s.fill(x + 1, bottom - 1, x + 2, bottom, line);
	}

	/** Stone on each side of a world label's text, outside the background vanilla draws behind the text itself. */
	private static final int LABEL_SIDE = 2;

	/**
	 * What turns the background of a world label into a small slab, for text {@code textWidth} wide (its last pixel is a gap)
	 * with its top left at (0, 0): stone on both sides, along the top and along the bottom, both 1px shorter at each end, which cuts
	 * the corners. No foot in the label's colour: the text has that colour already. Vanilla's own background covers (-1, -1) .. (textWidth, 9); nothing here
	 * overlaps it or another part, because everything lies in one plane and may be drawn in any order.
	 */
	public static void labelPlate(FillSink s, int textWidth, int stone) {
		int x0 = -1, x1 = textWidth, y0 = -1, y1 = 9;
		s.fill(x0 - LABEL_SIDE, y0, x0, y1, stone);
		s.fill(x1, y0, x1 + LABEL_SIDE, y1, stone);
		s.fill(x0 - LABEL_SIDE + 1, y0 - 1, x1 + LABEL_SIDE - 1, y0, stone);
		s.fill(x0 - LABEL_SIDE + 1, y1, x1 + LABEL_SIDE - 1, y1 + 1, stone);
	}

	/**
	 * The same for a plain or flat (Vigil) look: a flat rectangle in {@code fill}, square corners, as high as the slab. Around vanilla's own
	 * background and never over it.
	 */
	public static void flatLabelPlate(FillSink s, int textWidth, int fill) {
		int x0 = -1 - LABEL_SIDE, x1 = textWidth + LABEL_SIDE;
		s.fill(x0, -2, x0 + 1, 10, fill);
		s.fill(x0 + 1, -1, -1, 9, fill);
		s.fill(textWidth, -1, x1, 9, fill);
		s.fill(x0 + 1, -2, x1, -1, fill);
		s.fill(x0 + 1, 9, x1, 10, fill);
	}

	/**
	 * A progress bar: {@code fraction} (0..1) of it flat {@code colour}, the rest {@code track}, one pixel left out at each
	 * corner of the whole. The first pixel shows at once, and it is only full when {@code fraction} is 1.
	 */
	public static void bar(FillSink s, int x, int y, int w, int h, double fraction, int colour, int track) {
		int filled = fraction <= 0 ? 0 : fraction >= 1 ? w : Math.clamp(Math.round(w * fraction), 1, Math.max(1, w - 1));
		barPart(s, x, y, w, h, 0, filled, colour);
		barPart(s, x, y, w, h, filled, w, track);
	}

	/** {@code from} to {@code to} of a bar, without the bar's corner pixels. */
	private static void barPart(FillSink s, int x, int y, int w, int h, int from, int to, int colour) {
		if (to <= from || !seen(colour)) return;
		if (from == 0) s.fill(x, y + 1, x + 1, y + h - 1, colour);
		if (to == w && w > 1) s.fill(x + w - 1, y + 1, x + w, y + h - 1, colour);
		int x0 = Math.max(from, 1), x1 = Math.min(to, w - 1);
		if (x1 > x0) s.fill(x + x0, y, x + x1, y + h, colour);
	}

	/** Top of the unit beside a big number at {@code heroY}, so that both stand on one baseline (7 px below a line's top). */
	public static int heroUnitY(int heroY) {
		return heroY + Math.round(7 * (Theme.DISPLAY_SCALE - 1));
	}

	/**
	 * A row's dot at ({@code x}, {@code y}), {@link Theme#DOT} square, in its {@link DotShape}: a ring keeps only the edge,
	 * a band the two sides and the two middle rows. No fill overlaps another.
	 */
	public static void dot(FillSink s, int x, int y, DotShape shape, int argb) {
		if (!seen(argb)) return;
		int d = Theme.DOT, r = x + d, b = y + d;
		switch (shape) {
			case SOLID -> s.fill(x, y, r, b, argb);
			case RING -> {
				s.fill(x, y, r, y + 1, argb);
				s.fill(x, b - 1, r, b, argb);
				s.fill(x, y + 1, x + 1, b - 1, argb);
				s.fill(r - 1, y + 1, r, b - 1, argb);
			}
			case BAND -> {
				s.fill(x, y, x + 1, b, argb);
				s.fill(r - 1, y, r, b, argb);
				s.fill(x + 1, y + 1, r - 1, b - 1, argb);
			}
		}
	}

	/** Top of a row's class-colour dot, centred on the text's cap height in a row starting at {@code rowY}. */
	public static int dotY(int rowY) {
		return rowY + (Theme.LINE_HEIGHT - 1 - Theme.DOT) / 2;
	}

	/** Left edge of a row's note: {@link Theme#NOTE_GAP} left of the right-aligned value ending at {@code right}. */
	public static int noteX(int right, int valueWidth, int noteWidth) {
		return right - valueWidth - Theme.NOTE_GAP - noteWidth;
	}

	/** Top of an alert's title at {@code scale}: in the middle of the room a Display-size one at {@code y} has. */
	public static int alertTitleY(int y, float scale) {
		return y + Math.round((Theme.DISPLAY_SCALE - scale) * GLYPH_HEIGHT / 2);
	}

	/** Space above a toast's title and below its last line; 1 px less than at the sides, as the 9 px line has its shadow below. */
	private static final int TOAST_PAD_Y = Theme.PAD_X - 1;

	/** Height of a toast card: its title, and its body one line below, with {@link #TOAST_PAD_Y} above and below. */
	public static int toastHeight(boolean hasBody) {
		return GLYPH_HEIGHT + (hasBody ? Theme.LINE_HEIGHT : 0) + 2 * TOAST_PAD_Y;
	}

	/** Top of a toast's title, down from the card's edge; the body is one {@link Theme#LINE_HEIGHT} below. */
	public static int toastTitleY(boolean hasBody) {
		int text = GLYPH_HEIGHT + (hasBody ? Theme.LINE_HEIGHT : 0);
		return (toastHeight(hasBody) - text) / 2;
	}

	/**
	 * Left edge of a tooltip plate {@code w} wide: {@link Theme#TOOLTIP_OFFSET} right of the mouse, or flipped to its
	 * left when it would run off a screen {@code screenW} wide, never past the left edge.
	 */
	public static int tooltipX(int mouseX, int w, int screenW) {
		int x = mouseX + Theme.TOOLTIP_OFFSET;
		return x + w > screenW ? Math.max(0, mouseX - Theme.TOOLTIP_OFFSET - w) : x;
	}

	/** Top of a tooltip plate {@code h} tall: like {@link #tooltipX}, below the mouse or flipped above it. */
	public static int tooltipY(int mouseY, int h, int screenH) {
		int y = mouseY + Theme.TOOLTIP_OFFSET;
		return y + h > screenH ? Math.max(0, mouseY - Theme.TOOLTIP_OFFSET - h) : y;
	}

	/**
	 * Left edge of a tooltip plate {@code w} wide that belongs to the control at {@code r}: in line with its left edge, or with
	 * its right edge when the plate would run past {@code right} (the window's edge: a switch at the right of the classic
	 * screen); never left of the screen.
	 */
	public static int tooltipX(Rect r, int w, int right) {
		if (r.x() + w <= right) return Math.max(0, r.x());
		return Math.max(0, Math.min(r.right(), right) - w);
	}

	/** Top of that plate: clear of the control's brackets, below it, or above it if there is no room. */
	public static int tooltipY(Rect r, int h, int screenH) {
		int gap = SelectionFrame.OUT + 1;
		int y = r.bottom() + gap;
		return y + h > screenH ? Math.max(0, r.y() - gap - h) : y;
	}

	/** Size of a switch's square knob in track {@code r}. */
	public static int knobSize(Rect r) {
		return Math.max(0, r.h() - KNOB_INSET * 2);
	}

	/** Left edge of a switch's knob at {@code pos} (0 off .. 1 on), clamped so it never leaves the track. */
	public static int knobX(Rect r, float pos) {
		int travel = Math.max(0, r.w() - KNOB_INSET * 2 - knobSize(r));
		return r.x() + KNOB_INSET + Math.round(Math.clamp(pos, 0f, 1f) * travel);
	}

	/** A slider's knob is a narrow slab; its groove leaves 3px open for the fill. */
	public static final int SLIDER_KNOB = 5;
	private static final int SLIDER_GROOVE = 5;

	/** Left edge of a slider's knob at {@code f} (0..1), clamped so it never leaves the track. */
	public static int sliderKnobX(Rect track, float f) {
		return track.x() + Math.round(Math.clamp(f, 0f, 1f) * (track.w() - SLIDER_KNOB));
	}

	/** The groove a slider's knob runs in, in the middle of its track. */
	public static Rect sliderGroove(Rect track) {
		return new Rect(track.x(), track.y() + (track.h() - SLIDER_GROOVE) / 2, track.w(), SLIDER_GROOVE);
	}
}
