package dev.dungeonkit.core.hud;

import java.util.Arrays;

/**
 * Finds the height at which a toast stands at the screen's right edge: the topmost spot where it covers no HUD panel, no
 * other toast, and neither the hotbar nor the chat. When there is none, panels and chat give way and the toast goes below
 * the other toasts at the top, where toasts stand on an empty screen. Sizes are GUI px, already scaled.
 *
 * <p>Reused object: {@link #begin}, {@link #panel} for every panel on screen, {@link #toast} for every toast already up,
 * then {@link #find} per new one.
 */
public final class ToastSpots {
	/**
	 * Top of the first toast on an empty screen: below vanilla's status-effect icons in that corner (two rows: beneficial at
	 * y 1, harmful at y 27, 24 px each).
	 */
	public static final int TOP = 56;
	/** Space to the screen's right and bottom edge, and above and below a toast. */
	public static final int GAP = 4;

	private static final int EDGES = 4;

	private int screenW;
	private int screenH;
	/** Left, top, right and bottom of what a toast must not cover. */
	private int[] panels = new int[16 * EDGES];
	private int panelCount;
	private int[] toasts = new int[4 * EDGES];
	private int toastCount;

	/** Starts over on a screen of {@code screenW}×{@code screenH}. */
	public ToastSpots begin(int screenW, int screenH) {
		this.screenW = screenW;
		this.screenH = screenH;
		panelCount = 0;
		toastCount = 0;
		int mid = screenW / 2;
		panel(mid - HudStack.HOTBAR_HALF_WIDTH, screenH - HudStack.HOTBAR_RESERVE, 2 * HudStack.HOTBAR_HALF_WIDTH,
				HudStack.HOTBAR_RESERVE);
		panel(0, screenH - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, HudStack.CHAT_RESERVE);
		return this;
	}

	/** A panel that is on screen. */
	public void panel(int x, int y, int w, int h) {
		panels = add(panels, panelCount++, x, y, w, h);
	}

	/** A toast that is up, or was just given its spot. */
	public void toast(int x, int y, int w, int h) {
		toasts = add(toasts, toastCount++, x, y, w, h);
	}

	private static int[] add(int[] to, int n, int x, int y, int w, int h) {
		int i = n * EDGES;
		int[] out = i == to.length ? Arrays.copyOf(to, 2 * i) : to;
		out[i] = x;
		out[i + 1] = y;
		out[i + 2] = x + w;
		out[i + 3] = y + h;
		return out;
	}

	/** Left edge of a toast {@code w} wide. */
	public int left(int w) {
		return screenW - GAP - w;
	}

	/** True if a toast {@code w}×{@code h} has a spot where it covers nothing. */
	public boolean fits(int w, int h) {
		return lowest(w, h, true) + h + GAP <= screenH;
	}

	/** Top edge for a toast {@code w}×{@code h}. */
	public int find(int w, int h) {
		return lowest(w, h, fits(w, h));
	}

	/** Goes down from {@link #TOP} past everything in the way; may end below the screen. */
	private int lowest(int w, int h, boolean clearOfPanels) {
		int y = TOP;
		while (true) {
			int next = clearOfPanels ? below(panels, panelCount, w, h, y) : y;
			if (next == y) next = below(toasts, toastCount, w, h, y);
			if (next == y) return y;
			y = next;
		}
	}

	/** {@code y} if nothing is in the way there, otherwise the next height below the first thing that is. */
	private int below(int[] things, int count, int w, int h, int y) {
		int left = left(w);
		for (int i = 0; i < count * EDGES; i += EDGES) {
			if (left < things[i + 2] && screenW - GAP > things[i] && y < things[i + 3] + GAP && y + h + GAP > things[i + 1]) {
				return things[i + 3] + GAP;
			}
		}
		return y;
	}
}
