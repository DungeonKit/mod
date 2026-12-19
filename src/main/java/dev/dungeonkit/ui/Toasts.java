package dev.dungeonkit.ui;

import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.ui.draw.DrawGeometry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Top-right toast cards for non-urgent info (docs/DESIGN.md "Components"): up to {@link #MAX_VISIBLE} at once, the rest wait in
 * order. A toast slides in and lands with a flash ({@link Motion#landing}), stays for its duration, then fades out over
 * {@link Theme#MOTION_EXIT_MS}; its time starts when it becomes visible, not when it was queued. Where it stands is
 * decided once ({@link #place}), so it never moves while it is read, unless the screen or the theme changes or a panel comes up
 * on it ({@link #displace}). Reduce motion makes the slide and fade instant.
 */
public final class Toasts {
	public static final int MAX_VISIBLE = 3;
	public static final long DEFAULT_SHOW_MS = 4_000;
	/**
	 * How long a toast that stands on a panel, with no free spot left, stays after it landed before it leaves: it doesn't stand
	 * on live numbers for its whole time (docs/DESIGN.md "Toast").
	 */
	public static final long GIVE_WAY_MS = 1_000;

	/**
	 * Left edge of a card's text: the padding, as on the right. No picture before it: the title's colour says
	 * the kind and its words say what.
	 */
	public static final int TEXT_X = Theme.PAD_X;

	private final UiPrefs prefs;
	private final ArrayDeque<Toast> waiting = new ArrayDeque<>();
	private final List<Toast> visible = new ArrayList<>(MAX_VISIBLE);
	private final List<Toast> visibleView = Collections.unmodifiableList(visible);
	/** Screen size the visible toasts have their spots for. */
	private int placedW;
	private int placedH;
	/** Whether their {@link Look} was a plain one then: it has another size. */
	private boolean placedPlain;

	public Toasts(UiPrefs prefs) {
		this.prefs = prefs;
	}

	/** Queues a toast; it shows at once if fewer than three are visible. {@code body} may be {@code null}. */
	public Toast push(Sigil sigil, String title, String body, int colour, long showMs, long nowMs) {
		Toast t = new Toast(sigil, title, body, colour, Math.max(0, showMs));
		waiting.addLast(t);
		update(nowMs);
		return t;
	}

	public Toast push(Sigil sigil, String title, String body, int colour, long nowMs) {
		return push(sigil, title, body, colour, DEFAULT_SHOW_MS, nowMs);
	}

	/** Drops finished toasts and promotes waiting ones. Call once per frame before drawing. */
	public void update(long nowMs) {
		for (int i = 0; i < visible.size(); i++) {
			Toast t = visible.get(i);
			if (!t.givingWay) continue;
			t.givingWay = false;
			t.showMs = Math.min(t.showMs, Math.max(GIVE_WAY_MS, nowMs - t.shownAt - Theme.MOTION_MOVE_MS));
		}
		for (int i = visible.size() - 1; i >= 0; i--) {
			if (visible.get(i).finished(nowMs)) visible.remove(i);
		}
		while (visible.size() < MAX_VISIBLE && !waiting.isEmpty()) {
			Toast t = waiting.removeFirst();
			t.shownAt = nowMs;
			visible.add(t);
		}
	}

	/** True when a visible toast has no spot yet, or the screen or the theme has changed since they got theirs. */
	public boolean needsPlace(int screenW, int screenH) {
		if (visible.isEmpty()) return false;
		if (moved(screenW, screenH)) return true;
		for (int i = 0; i < visible.size(); i++) {
			if (!visible.get(i).placed || visible.get(i).displaced) return true;
		}
		return false;
	}

	/**
	 * A panel lies on {@code t}: it gets another spot, at once, if there is one where it covers nothing; otherwise it stays where
	 * it is and leaves early, {@link #GIVE_WAY_MS} after it landed or at once if that is past. Once leaving, it isn't moved again.
	 */
	public void displace(Toast t) {
		if (t.placed && !t.leaving) t.displaced = true;
	}

	/**
	 * Something of the game's that wasn't drawn is back at {@code x}, {@code y} ({@code w}×{@code h}), as its sidebar in the Wither
	 * King's phase: every toast on it is {@link #displace}d.
	 */
	public void displaceFrom(int x, int y, int w, int h) {
		for (int i = 0; i < visible.size(); i++) {
			Toast t = visible.get(i);
			if (t.x < x + w && x < t.x + t.width && t.y < y + h && y < t.y + t.height) displace(t);
		}
	}

	private boolean moved(int screenW, int screenH) {
		return screenW != placedW || screenH != placedH || Look.current().plain() != placedPlain;
	}

	/**
	 * Gives every toast that is new its spot and width, which it keeps until it is gone, and a {@link #displace}d one another spot. A
	 * new one is as wide as the widest that is up, so that a stack's left edge is straight, unless only its own width fits
	 * between the panels. {@code spots} knows the panels on screen. Measures text, but only that of new toasts.
	 */
	public void place(ToastSpots spots, int screenW, int screenH, ToIntFunction<String> textWidth) {
		boolean all = moved(screenW, screenH);
		placedW = screenW;
		placedH = screenH;
		placedPlain = Look.current().plain();
		int widest = 0;
		for (int i = 0; i < visible.size(); i++) {
			Toast t = visible.get(i);
			if (all) t.placed = t.displaced = false;
			if (!t.placed || t.displaced) continue;
			spots.toast(t.x, t.y, t.width, t.height());
			widest = Math.max(widest, t.width);
		}
		for (int i = 0; i < visible.size(); i++) {
			Toast t = visible.get(i);
			if (t.displaced) {
				t.displaced = false;
				if (spots.fits(t.width, t.height)) t.y = spots.find(t.width, t.height);
				else t.giveWay();
				spots.toast(t.x, t.y, t.width, t.height);
				widest = Math.max(widest, t.width);
			}
			if (t.placed) continue;
			int own = cardWidth(Math.max(textWidth.applyAsInt(t.title), t.hasBody() ? textWidth.applyAsInt(t.body) : 0));
			int h = t.height = cardHeight(t.hasBody());
			t.width = own < widest && (spots.fits(widest, h) || !spots.fits(own, h)) ? widest : own;
			t.x = spots.left(t.width);
			if (!spots.fits(t.width, h)) t.giveWay(); // stands on panels: read for a second, then gone
			t.y = spots.find(t.width, h);
			t.placed = true;
			spots.toast(t.x, t.y, t.width, h);
			widest = Math.max(widest, t.width);
		}
	}

	/** Width of a card in the current {@link Look} whose widest line is {@code textWidth} px. */
	public static int cardWidth(int textWidth) {
		return Look.current().plain() ? PlainLayout.toastWidth(textWidth) : TEXT_X + textWidth + Theme.PAD_X;
	}

	/** Height of a card in the current {@link Look}. */
	public static int cardHeight(boolean hasBody) {
		return Look.current().plain() ? PlainLayout.toastHeight(hasBody) : DrawGeometry.toastHeight(hasBody);
	}

	/** Visible toasts, oldest first. Read-only view, the same object every call. */
	public List<Toast> visible() {
		return visibleView;
	}

	public int waitingCount() {
		return waiting.size();
	}

	public void clear() {
		visible.clear();
		waiting.clear();
	}

	/**
	 * How far right of its place a card is, in px, while it fades in: {@link Theme#MOTION_SLIDE} at first, eased to 0 over
	 * {@link Theme#MOTION_ENTER_MS}, never past its place.
	 */
	public int slide(Toast t, long nowMs) {
		return prefs.reduceMotion() ? 0
				: Math.round(Motion.approach(nowMs - t.shownAt, Theme.MOTION_SLIDE, Theme.MOTION_ENTER_MS));
	}

	/** Opacity 0..1: fading in over {@link Theme#MOTION_ENTER_MS}, full until its time is up, then fading out. */
	public float alpha(Toast t, long nowMs) {
		if (prefs.reduceMotion()) return 1f; // fully shown for the same total time
		long in = nowMs - t.shownAt;
		if (in < Theme.MOTION_ENTER_MS) return Motion.eased(in, Theme.MOTION_ENTER_MS);
		long out = in - Theme.MOTION_MOVE_MS - t.showMs;
		if (out <= 0) return 1f;
		return 1f - Motion.eased(out, Theme.MOTION_EXIT_MS);
	}

	/** One toast card. */
	public static final class Toast {
		private final Sigil sigil;
		private final String title;
		private final String body;
		private final int colour;
		private long showMs;
		private long shownAt;
		/** A panel lies on it and there was no other spot: {@link #update} shortens its time. */
		private boolean givingWay;
		/** Its time was shortened, or is about to be: it stays where it is until it is gone. */
		private boolean leaving;
		private boolean placed;
		private boolean displaced;
		private int x;
		private int y;
		private int width;
		private int height;

		Toast(Sigil sigil, String title, String body, int colour, long showMs) {
			this.sigil = sigil;
			this.title = title;
			this.body = body;
			this.colour = colour;
			this.showMs = showMs;
		}

		public Sigil sigil() {
			return sigil;
		}

		public String title() {
			return title;
		}

		public String body() {
			return body;
		}

		public int colour() {
			return colour;
		}

		public boolean hasBody() {
			return body != null && !body.isEmpty();
		}

		/** Left edge of its place, where it stands once it has slid in. */
		public int x() {
			return x;
		}

		public int y() {
			return y;
		}

		public int width() {
			return width;
		}

		public int height() {
			return height;
		}

		private void giveWay() {
			givingWay = true;
			leaving = true;
		}

		boolean finished(long nowMs) {
			return nowMs - shownAt >= Theme.MOTION_MOVE_MS + showMs + Theme.MOTION_EXIT_MS;
		}
	}
}
