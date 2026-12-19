package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Brand;
import dev.dungeonkit.ui.FontVersion;
import dev.dungeonkit.ui.Motion;
import dev.dungeonkit.ui.SelectionFrame;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Where the HUD editor's own things go and how they move (docs/DESIGN.md "Screens"): the header with the brand and the hint, the marks
 * round the hovered and the selected element, and the name tag. The panels are {@link HudEditor}'s.
 *
 * <p>Every rectangle is kept until what it depends on changes, so an idle frame allocates nothing.
 */
public final class EditorChrome {
	/** Gap between the header or the button row and the screen's edge. */
	public static final int MARGIN = 8;
	/** How far the hover frame reaches outside its element: a 1 px edge and a 1 px glow. */
	public static final int HOVER_OUT = 2;
	/** How far the selection's brackets reach outside it, and how much farther out they start. */
	public static final int SELECT_OUT = SelectionFrame.OUT;
	public static final int SELECT_FROM = SelectionFrame.FROM;
	/** Gap between an element and its name tag: past the brackets. */
	public static final int TAG_GAP = 4;
	/** A tag is as high as its sigil with the slab's edge. */
	public static final int TAG_HEIGHT = Theme.SIGIL + 2;
	/** From the tag's left edge to the name, past the sigil. */
	public static final int TAG_TEXT_X = 1 + Theme.SIGIL + Theme.SIGIL_GAP;
	/** Opacity of the header while it lies on the element being worked on. */
	public static final float ASIDE = 0.25f;
	/**
	 * How long the header stays at full strength on panels after the editor opens, for the hint to be read. After that it steps
	 * aside wherever a panel is under it (at GUI scale 4 the brand plate otherwise sits on the top row for good).
	 */
	public static final long HINT_READ_MS = 4_000;
	/** The hint beside the brand has this many lines. */
	public static final int HINT_LINES = 2;
	private static final List<String> MOUSE_HINTS = List.of("Drag: move · Scroll: scale · Right: small",
			"Shift: no snap · Ctrl+Z undo · Tab: keys");
	private static final List<String> KEY_HINTS = List.of("Arrows nudge · + and - scale · S: small",
			"Tab selects · Enter: buttons · Ctrl+Z undo");

	/** Room right of the mark or the wordmark, up to the seam. */
	private static final int BRAND_GAP = Theme.PAD_X;

	private final UiPrefs prefs;
	private final ToIntFunction<String> textWidth;
	private final Tween headerAlpha;

	private int screenW = -1;
	private int screenH = -1;
	private Rect header = new Rect(0, 0, 0, 0);
	private boolean wordmark;
	private boolean hintShown;
	private int kitX;
	private int seamX;

	private String hoverId;
	private long hoverSince;
	private Rect hoverFrame;
	private final SelectionFrame selection;
	private Rect tag;
	private Object font;
	private long openedAt = Long.MIN_VALUE;

	public EditorChrome(UiPrefs prefs, ToIntFunction<String> textWidth) {
		this.prefs = prefs;
		this.textWidth = textWidth;
		this.headerAlpha = new Tween(prefs, 1);
		this.selection = new SelectionFrame(prefs);
	}

	/** Start of a frame. The wordmark gives way first when the screen is narrow, then the hint. */
	public void layout(int screenW, int screenH) {
		if (screenW == this.screenW && screenH == this.screenH && font == FontVersion.current()) return;
		font = FontVersion.current();
		this.screenW = screenW;
		this.screenH = screenH;
		int scale = Math.round(Theme.DISPLAY_SCALE);
		int kit = Brand.TEXT_X + textWidth.applyAsInt(Brand.DUNGEON) * scale;
		int named = kit + textWidth.applyAsInt(Brand.KIT) * scale + BRAND_GAP;
		int markOnly = Brand.MARK_X + Theme.SIGIL + BRAND_GAP;
		int hint = 0;
		for (String line : MOUSE_HINTS) hint = Math.max(hint, textWidth.applyAsInt(line));
		for (String line : KEY_HINTS) hint = Math.max(hint, textWidth.applyAsInt(line));
		hint += 1 + Theme.PAD_X * 2;

		int room = screenW - MARGIN * 2;
		hintShown = markOnly + hint <= room;
		wordmark = named + (hintShown ? hint : 0) <= room;
		int brand = wordmark ? named : markOnly;
		int w = brand + (hintShown ? hint : 0);
		header = new Rect((screenW - w) / 2, MARGIN, w, Brand.HEIGHT);
		kitX = header.x() + kit;
		seamX = header.x() + brand;
	}

	public Rect header() {
		return header;
	}

	/** Is there room for the name beside the mark? */
	public boolean wordmark() {
		return wordmark;
	}

	public boolean hintShown() {
		return hintShown;
	}

	/** Left edge of the wordmark's "Kit". */
	public int kitX() {
		return kitX;
	}

	/** The seam between the lit brand and the hint; the header's right edge when there is no hint. */
	public int seamX() {
		return seamX;
	}

	/** What to say: what the mouse does, or the {@code keys}. The header has room for both, so it doesn't change size. */
	public static List<String> hints(boolean keys) {
		return keys ? KEY_HINTS : MOUSE_HINTS;
	}

	public int hintX() {
		return seamX + 1 + Theme.PAD_X;
	}

	/** Top of hint line {@code i}: both lines together are in the middle of the header. */
	public int hintY(int i) {
		return header.y() + (Brand.HEIGHT - HINT_LINES * Theme.LINE_HEIGHT) / 2 + 1 + i * Theme.LINE_HEIGHT;
	}

	/** Does the header lie on this element ({@code null} for none)? */
	public boolean covers(Rect element) {
		return element != null && element.x() < header.right() && header.x() < element.right()
				&& element.y() < header.bottom() && header.y() < element.bottom();
	}

	/**
	 * Does the header have to step aside? Yes while it lies on the element being worked on, and while it lies on any once one
	 * is selected or {@link #HINT_READ_MS} have gone by since the first frame: the hint has been read by then, and at GUI
	 * scale 4 it covers the top row.
	 */
	public boolean aside(HudEditor editor, long nowMs) {
		if (openedAt == Long.MIN_VALUE) openedAt = nowMs;
		String tagged = editor.tagged();
		if (tagged != null && covers(editor.rect(tagged))) return true;
		boolean read = editor.selected() != null || nowMs - openedAt >= HINT_READ_MS;
		return read && editor.anyElementIn(header.x(), header.y(), header.w(), header.h());
	}

	/** Opacity of the header, which eases when {@code aside} changes. */
	public float headerAlpha(boolean aside, long nowMs) {
		headerAlpha.target(aside ? ASIDE : 1, nowMs);
		return (float) headerAlpha.value(nowMs);
	}

	/** How bright the frame round the hovered element is (0..1); {@code null} when none is. Call every frame. */
	public float hoverGlow(String id, long nowMs) {
		if (id != null && !id.equals(hoverId)) hoverSince = nowMs;
		hoverId = id;
		if (id == null) return 0f;
		return prefs.reduceMotion() ? 1f : Motion.eased(nowMs - hoverSince, Theme.MOTION_ENTER_MS);
	}

	/** Outer edge of the hover frame round {@code r}. */
	public Rect hoverFrame(Rect r) {
		return hoverFrame = SelectionFrame.around(r, HOVER_OUT, screenW, screenH, hoverFrame);
	}

	/**
	 * Outer edge of the brackets round the selected element or focused button at {@code r}; they close in on each new
	 * {@code target}. Call every frame, with {@code null} when there is none (which returns {@code null}).
	 */
	public Rect selectionFrame(Object target, Rect r, long nowMs) {
		return selection.at(target, r, screenW, screenH, nowMs);
	}

	/** Place of a name tag {@code w} wide: above the element, below it if there is no room, and always on the screen. */
	public Rect tag(Rect element, int w) {
		int y = element.y() - TAG_GAP - TAG_HEIGHT;
		if (y < 0) y = Math.min(element.bottom() + TAG_GAP, screenH - TAG_HEIGHT);
		int x = Math.max(0, Math.min(element.x(), screenW - w));
		return tag = rect(x, y, w, TAG_HEIGHT, tag);
	}

	private static Rect rect(int x, int y, int w, int h, Rect last) {
		boolean same = last != null && last.x() == x && last.y() == y && last.w() == w && last.h() == h;
		return same ? last : new Rect(x, y, w, h);
	}
}
