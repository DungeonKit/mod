package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import java.util.Arrays;

/**
 * Panels under the centred alert step back while it is up (docs/DESIGN.md "Alert"): each one it lies on fades to
 * {@link #UNDER_ALERT} and returns as the alert leaves. The others stay as they are, and nothing moves. Every panel has its
 * own fade, so one alert that follows another doesn't make them flicker. Allocates only for an element it hasn't seen yet.
 */
public final class PanelFade {
	/** Opacity of a panel with an alert on it. */
	public static final float UNDER_ALERT = 0.15f;

	private final UiPrefs prefs;
	/** By {@link HudLayout#element}: 1 is fully faded. */
	private Tween[] fades = new Tween[0];
	/** The frame in which the element was drawn last. */
	private long[] drawn = new long[0];
	private long frame = 1;

	public PanelFade(UiPrefs prefs) {
		this.prefs = prefs;
	}

	/** Once per frame, before the first {@link #alpha}. */
	public void begin() {
		frame++;
	}

	/**
	 * Opacity of the {@code i}th panel of {@code layout} this frame. A panel that wasn't there in the frame before doesn't
	 * fade but comes as it has to be.
	 *
	 * @param alert where the alert is ({@link dev.dungeonkit.ui.Alerts#area}), {@code null} for none
	 */
	public float alpha(HudLayout layout, int i, Rect alert, long nowMs) {
		return alpha(layout, i, alert, -1, nowMs);
	}

	/**
	 * {@link #alpha(HudLayout, int, Rect, long)}, where the panel also steps back while the floating element {@code floating}
	 * of the layout ({@link HudElement#floats()}, -1 for none this frame) lies on it, as under the alert.
	 */
	public float alpha(HudLayout layout, int i, Rect alert, int floating, long nowMs) {
		int element = layout.element(i);
		if (element >= fades.length) {
			fades = Arrays.copyOf(fades, element + 1);
			drawn = Arrays.copyOf(drawn, element + 1);
		}
		Tween fade = fades[element];
		if (fade == null) fade = fades[element] = new Tween(prefs, Theme.MOTION_ENTER_MS, 0);
		boolean under = alert != null && layout.covers(i, alert) || floating >= 0 && layout.overlap(i, floating);
		if (drawn[element] != frame - 1) fade.snap(under ? 1 : 0);
		drawn[element] = frame;
		return 1f - (1f - UNDER_ALERT) * fade.towards(under, nowMs);
	}
}
