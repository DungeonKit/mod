package dev.dungeonkit.ui;

import dev.dungeonkit.core.config.Config;

/**
 * The first-launch toast (docs/DESIGN.md "Screens"): "DungeonKit ready, press /dk to set up", shown once, the first time the
 * player is in SkyBlock with the mod installed. The "shown" flag lives in the config file, so it never comes back after
 * a restart; {@code /dk welcome} replays it on demand. Call {@link #update} once per frame; it costs a boolean check
 * once the toast has been shown.
 */
public final class Onboarding {
	public static final String TITLE = "DungeonKit ready";
	public static final String BODY = "Press /dk to set up";
	/** Longer than a normal toast: it is the one thing a new user needs to read. */
	public static final long SHOW_MS = 8_000;

	private final Config config;
	private final Toasts toasts;

	public Onboarding(Config config, Toasts toasts) {
		this.config = config;
		this.toasts = toasts;
	}

	/** Whether the first-launch toast is due right now. */
	public static boolean due(Config config, boolean inSkyBlock) {
		return inSkyBlock && !config.firstLaunchShown();
	}

	/** Shows the toast and records it (one save) if it is due. Returns whether it was shown. */
	public boolean update(boolean inSkyBlock, long nowMs) {
		if (!due(config, inSkyBlock)) return false;
		config.markFirstLaunchShown();
		show(nowMs);
		return true;
	}

	/** Shows the toast again ({@code /dk welcome}), whether or not it was shown before. */
	public void show(long nowMs) {
		toasts.push(Sigil.MARK, TITLE, BODY, Theme.ACCENT, SHOW_MS, nowMs);
	}
}
