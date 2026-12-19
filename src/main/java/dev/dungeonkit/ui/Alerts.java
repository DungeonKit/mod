package dev.dungeonkit.ui;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.hud.Rect;
import java.util.function.ToIntFunction;

/**
 * The centred Display-size alert (docs/DESIGN.md "Components"): only one at a time, shared by every feature that has one. A new alert
 * replaces the current one at once if it matters more ({@link Severity}), is of the same kind (its sigil), or the current
 * one has been there long enough to be read ({@link #MIN_READ_MS}); otherwise it waits for that moment. One that gives way before it was read
 * waits in turn and comes back. One alert can wait, and not for long.
 * Comes down {@link Theme#MOTION_SLIDE} px into its place while it fades in over {@link Theme#MOTION_ENTER_MS} (never past
 * it), holds, then fades out over {@link Theme#MOTION_EXIT_MS}. With Reduce motion it is fully
 * shown for the same total time and then gone. In every look it is the title and the line below it, nothing else: no
 * picture above it, no rule under it. Their colours and the title's shadow are the {@link Look}'s; where they stand is the same in all.
 */
public final class Alerts {
	public static final long DEFAULT_HOLD_MS = 2_000;
	/** A title that matters less, or as much, waits this long for the current one to be read; half the hold of a longer one. */
	public static final long MIN_READ_MS = 1_000;
	/** A waiting alert older than this is no news any more. Longer than any is read. */
	private static final long MAX_WAIT_MS = 2_500;

	/** The subtitle, down from the top of the title: 2 px below the title's shadow. */
	public static final int SUBTITLE_Y = Theme.HERO_HEIGHT + 2;
	/** From the top of the title to the bottom of the subtitle's 9 px line. */
	public static final int HEIGHT = SUBTITLE_Y + Theme.LINE_HEIGHT - 1;
	/**
	 * Space between the subtitle and the middle of the screen: 7 px of crosshair and 12 to breathe. The title stands where it would
	 * with a sigil above it and a line below, so the rest of the screen keeps its place.
	 */
	private static final int ABOVE_CENTRE = 19;

	private final UiPrefs prefs;
	/** What is on screen, {@code null} for nothing. */
	private Alert current;
	private long start;
	/** Comes once {@link #current} was read, {@code null} for none. */
	private Alert waiting;
	private long waitingSince;
	/** The last {@link #area}, so that asking every frame makes no new one. */
	private Rect area = new Rect(0, 0, 0, 0);

	private record Alert(Sigil sigil, String title, Subtitle subtitle, int colour, Severity severity, long holdMs) {
		boolean is(Sigil sigil, String title) {
			return this.sigil == sigil && this.title.equals(title);
		}

		/** How long it keeps its place from others. */
		long readMs() {
			return Math.max(MIN_READ_MS, holdMs / 2);
		}

		Alert with(Subtitle subtitle, long holdMs) {
			return new Alert(sigil, title, subtitle, colour, severity, holdMs);
		}
	}

	public Alerts(UiPrefs prefs) {
		this.prefs = prefs;
	}

	/** Shows an alert, now or once the current one was read (see the class). {@code subtitle} may be {@code null}. */
	public void show(Sigil sigil, String title, Subtitle subtitle, int colour, Severity severity, long holdMs, long nowMs) {
		Alert next = new Alert(sigil, title, subtitle, colour, severity, Math.max(0, holdMs));
		if (visible(nowMs) && nowMs - start < current.readMs() && current.sigil() != sigil
				&& severity.compareTo(current.severity()) <= 0) {
			letWait(next, nowMs);
			return;
		}
		// Nobody could read it yet, so it comes back, unless one nobody saw at all already waits.
		if (current != null && nowMs - start < current.readMs() && current.sigil() != sigil
				&& (waiting == null || waiting.severity().compareTo(current.severity()) < 0)) {
			letWait(current, nowMs);
		}
		current = next;
		start = nowMs;
	}

	/** One can wait: the one that matters more, and of two equal ones the newer. */
	private void letWait(Alert alert, long nowMs) {
		if (waiting != null && alert.severity().compareTo(waiting.severity()) < 0) return;
		waiting = alert;
		waitingSince = nowMs;
	}

	public void show(Sigil sigil, String title, Subtitle subtitle, int colour, Severity severity, long nowMs) {
		show(sigil, title, subtitle, colour, severity, DEFAULT_HOLD_MS, nowMs);
	}

	/** Adds what was learned later to the alert with this sigil and title, on screen or waiting. Its timing stays. */
	public void complete(Sigil sigil, String title, Subtitle subtitle, long nowMs) {
		if (visible(nowMs) && current.is(sigil, title)) current = current.with(subtitle, current.holdMs());
		else if (waiting != null && waiting.is(sigil, title)) waiting = waiting.with(subtitle, waiting.holdMs());
	}

	/** The same, and it holds for {@code holdMs}, counted from when it came. False if there is no such alert. */
	public boolean complete(Sigil sigil, String title, Subtitle subtitle, long holdMs, long nowMs) {
		if (visible(nowMs) && current.is(sigil, title)) current = current.with(subtitle, holdMs);
		else if (waiting != null && waiting.is(sigil, title)) waiting = waiting.with(subtitle, holdMs);
		else return false;
		return true;
	}

	/** What happened in one world is no news in the next. */
	public void subscribe(EventBus bus) {
		bus.subscribe(WorldChangeEvent.class, e -> clear());
	}

	/** Takes everything away, the waiting alert too. */
	public void clear() {
		current = null;
		waiting = null;
	}

	/** Total time on screen: fade-in + hold + fade-out. */
	public long totalMs() {
		return Theme.MOTION_ENTER_MS + (current == null ? DEFAULT_HOLD_MS : current.holdMs()) + Theme.MOTION_EXIT_MS;
	}

	/** An alert is on screen at {@code nowMs}. Forgets an expired one and lets the waiting one in when it is time. */
	public boolean visible(long nowMs) {
		if (current != null && nowMs - start >= totalMs()) current = null;
		if (waiting != null && (current == null || nowMs - start >= current.readMs())) {
			if (nowMs - waitingSince < MAX_WAIT_MS) {
				current = waiting;
				start = nowMs;
			}
			waiting = null;
		}
		return current != null;
	}

	/** Cryptlight's motion: the entry and the fade-out. Off in a plain look and with Reduce motion. */
	private boolean moves() {
		return !prefs.reduceMotion() && Look.current().motion();
	}

	/**
	 * Vigil's entry (the same as Cryptlight's, without the fade-out), its only motion: the player's Reduce motion turns it
	 * off, and so does a {@code prefs} of the HUD ({@link UiPrefs#hud}), which is why the live alert gets the player's own.
	 */
	private boolean entersShort() {
		return !prefs.reduceMotion() && Look.current().alertEntry();
	}

	/** Opacity 0..1 at {@code nowMs}. */
	public float alpha(long nowMs) {
		if (!visible(nowMs)) return 0f;
		long t = nowMs - start;
		if (!entersShort() && !moves()) return 1f;
		if (t < Theme.MOTION_ENTER_MS) return Motion.eased(t, Theme.MOTION_ENTER_MS);
		if (entersShort()) return 1f;
		long out = t - Theme.MOTION_ENTER_MS - current.holdMs();
		if (out <= 0) return 1f;
		return 1f - Motion.eased(out, Theme.MOTION_EXIT_MS);
	}

	/** How far the alert is from its place, downwards: negative while it comes in, then 0. Never below its place. */
	public int drop(long nowMs) {
		if (!visible(nowMs)) return 0;
		return entersShort() || moves() ? dropAt(nowMs - start) : 0;
	}

	/** {@link #drop} for an entrance that began {@code elapsedMs} ago: from {@link Theme#MOTION_SLIDE} above to 0. */
	public static int dropAt(long elapsedMs) {
		return -Math.round(Motion.approach(elapsedMs, Theme.MOTION_SLIDE, Theme.MOTION_ENTER_MS));
	}

	/** Top of the alert's title on a screen {@code screenH} high. */
	public static int top(int screenH) {
		return screenH / 2 - ABOVE_CENTRE - HEIGHT;
	}

	/**
	 * What the alert covers at its place on a screen of {@code screenW}x{@code screenH}, with the shadows of its texts;
	 * {@code null} if none is up or it is fading out already, so that what had to step back returns while it goes.
	 *
	 * @param width of a text in the game's font
	 */
	public Rect area(int screenW, int screenH, ToIntFunction<String> width, long nowMs) {
		if (!visible(nowMs) || nowMs - start >= Theme.MOTION_ENTER_MS + current.holdMs() && moves()) return null;
		String subtitle = subtitle();
		boolean small = subtitle != null && !subtitle.isEmpty();
		int titleW = Math.round(width.applyAsInt(current.title()) * Theme.DISPLAY_SCALE);
		int smallW = small ? width.applyAsInt(subtitle) : 0;
		int left = Math.max(titleW / 2, smallW / 2);
		int right = Math.max(titleW - titleW / 2 + (int) Theme.DISPLAY_SCALE, small ? smallW - smallW / 2 + 1 : 0);
		int x = screenW / 2 - left, y = top(screenH), w = left + right;
		int h = small ? HEIGHT : Theme.HERO_HEIGHT;
		if (area.x() != x || area.y() != y || area.w() != w || area.h() != h) area = new Rect(x, y, w, h);
		return area;
	}

	public Sigil sigil() {
		return current == null ? null : current.sigil();
	}

	public String title() {
		return current == null ? null : current.title();
	}

	/** The line below the title, {@code null} for none or if the current {@link Look} leaves this one out. */
	public String subtitle() {
		return current == null ? null : Look.current().subtitle(current.subtitle());
	}

	public int colour() {
		return current == null ? 0 : current.colour();
	}
}
