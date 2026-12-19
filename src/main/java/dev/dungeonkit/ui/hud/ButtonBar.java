package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.FontVersion;
import dev.dungeonkit.ui.Theme;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Layout of a centred row of text buttons (the HUD editor's). Each button is one text line with panel padding; buttons are
 * {@link Theme#SECTION_GAP} apart. Labels are measured once. A button can say several things ({@link #say}): it is as wide as
 * the widest, so nothing moves. When the row doesn't fit its room, every button takes its short form.
 */
public final class ButtonBar {
	/** Height of a button: one line plus vertical padding on both sides. */
	public static final int HEIGHT = Theme.LINE_HEIGHT + Theme.PAD_Y * 2;

	/** Stone around the buttons on the slab they stand on. */
	public static final int SLAB_PAD = Theme.PAD_Y;
	public static final int SLAB_HEIGHT = HEIGHT + SLAB_PAD * 2;

	/** What each button can say, in the usual form and in the short one. */
	private final List<List<String>> full;
	private final List<List<String>> brief;
	private List<List<String>> texts;
	private final int[] said;
	private final Rect[] rects;
	private final int[] textWidths;
	private int room = Integer.MAX_VALUE;
	private ToIntFunction<String> measuredWith;
	private Object font;
	private int totalWidth;
	private Rect slab;

	public ButtonBar(List<String> labels) {
		this(labels.stream().map(List::of).toList(), labels.stream().map(List::of).toList());
	}

	/** For each button all it can say: in the {@code full} form, and as many in the {@code brief} one. */
	public ButtonBar(List<List<String>> full, List<List<String>> brief) {
		this.full = List.copyOf(full);
		this.brief = List.copyOf(brief);
		this.texts = this.full;
		this.said = new int[full.size()];
		this.rects = new Rect[full.size()];
		this.textWidths = new int[full.size()];
	}

	/** Button {@code i} says its {@code text}th text from now on. */
	public void say(int i, int text) {
		said[i] = text;
	}

	/** How wide the slab may be. */
	public void room(int width) {
		if (width == room) return;
		room = width;
		measuredWith = null;
	}

	/** Measures the labels, once per measuring function, font and room. */
	public void measure(ToIntFunction<String> textWidth) {
		if (measuredWith == textWidth && font == FontVersion.current()) return;
		measuredWith = textWidth;
		font = FontVersion.current();
		measure(full, textWidth);
		if (slabWidth() > room) measure(brief, textWidth);
	}

	private void measure(List<List<String>> form, ToIntFunction<String> textWidth) {
		texts = form;
		int total = Theme.SECTION_GAP * Math.max(0, size() - 1);
		for (int i = 0; i < size(); i++) {
			textWidths[i] = 0;
			for (String s : form.get(i)) textWidths[i] = Math.max(textWidths[i], textWidth.applyAsInt(s));
			total += textWidths[i] + Theme.PAD_X * 2;
		}
		totalWidth = total;
	}

	/** Lays the row out centred on {@code centreX} with its bottom at {@code bottom}. Cheap to call every frame. */
	public void layout(ToIntFunction<String> textWidth, int centreX, int bottom) {
		measure(textWidth);
		int x = centreX - totalWidth / 2;
		int y = bottom - HEIGHT;
		int slabX = x - SLAB_PAD, slabY = y - SLAB_PAD;
		if (slab == null || slab.x() != slabX || slab.y() != slabY || slab.w() != slabWidth()) {
			slab = new Rect(slabX, slabY, slabWidth(), SLAB_HEIGHT);
		}
		for (int i = 0; i < size(); i++) {
			int w = textWidths[i] + Theme.PAD_X * 2;
			Rect r = rects[i];
			if (r == null || r.x() != x || r.y() != y || r.w() != w) rects[i] = new Rect(x, y, w, HEIGHT);
			x += w + Theme.SECTION_GAP;
		}
	}

	/** Width of the slab the row stands on, valid after {@link #measure}. */
	public int slabWidth() {
		return totalWidth + SLAB_PAD * 2;
	}

	/** The slab the row stands on, valid after {@link #layout}. */
	public Rect slab() {
		return slab;
	}

	/** Width of the whole row, valid after {@link #layout}. */
	public int width() {
		return totalWidth;
	}

	public int size() {
		return full.size();
	}

	public String label(int i) {
		return texts.get(i).get(said[i]);
	}

	/** Valid after {@link #layout}. */
	public Rect rect(int i) {
		return rects[i];
	}

	/** Text x inside button {@code i}. */
	public int textX(int i) {
		return rects[i].x() + Theme.PAD_X;
	}

	/** Index of the button under the mouse, or -1. */
	public int hit(double mx, double my) {
		for (int i = 0; i < rects.length; i++) {
			if (rects[i] != null && rects[i].contains(mx, my)) return i;
		}
		return -1;
	}
}
