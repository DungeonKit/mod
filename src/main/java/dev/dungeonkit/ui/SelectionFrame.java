package dev.dungeonkit.ui;

import dev.dungeonkit.core.hud.Rect;

/**
 * Where the brackets stand round what is selected (HUD editor) or has the keyboard focus (settings screen): they close in on
 * each new target within {@link Theme#MOTION_ENTER_MS}, then follow it. Allocates only when the frame moves.
 */
public final class SelectionFrame {
	/** How far the brackets reach outside their target, and how much farther out they start. */
	public static final int OUT = 3;
	public static final int FROM = 4;

	private final UiPrefs prefs;
	private Object target;
	private long since;
	private Rect frame;

	public SelectionFrame(UiPrefs prefs) {
		this.prefs = prefs;
	}

	/**
	 * Outer edge of the brackets round {@code target} at {@code r}, cut off at the screen's edges so that no side is lost.
	 * Call every frame, with {@code null} when there is no target (which returns {@code null}).
	 */
	public Rect at(Object target, Rect r, int screenW, int screenH, long nowMs) {
		if (target != null && !target.equals(this.target)) since = nowMs;
		this.target = target;
		if (target == null) return null;
		float closed = prefs.reduceMotion() ? 1f : Motion.eased(nowMs - since, Theme.MOTION_ENTER_MS);
		return frame = around(r, OUT + Math.round((1f - closed) * FROM), screenW, screenH, frame);
	}

	/** {@code r} with {@code out} px around it, inside the screen; {@code last} again if that is the same. */
	public static Rect around(Rect r, int out, int screenW, int screenH, Rect last) {
		int x = Math.max(0, r.x() - out), y = Math.max(0, r.y() - out);
		int w = Math.min(screenW, r.right() + out) - x, h = Math.min(screenH, r.bottom() + out) - y;
		boolean same = last != null && last.x() == x && last.y() == y && last.w() == w && last.h() == h;
		return same ? last : new Rect(x, y, w, h);
	}
}
