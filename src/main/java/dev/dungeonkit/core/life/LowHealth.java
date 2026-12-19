package dev.dungeonkit.core.life;

/**
 * "Low health": says once when the player's health falls under a share of their maximum, and again only after they were
 * back over {@link #REARM_PERCENT}, so a fight that hovers round the line doesn't ring on every hit.
 *
 * <p>It only arms on a reading it has seen healthy: a first reading that is already low (a run joined part-way, a revive at
 * low health, coming back from spectating) says nothing until the player was healed once. Health and maximum are the
 * game's own values (the hearts), so no Hypixel text is read.
 */
public final class LowHealth {
	public static final int DEFAULT_PERCENT = 30;
	public static final int MIN_PERCENT = 15;
	public static final int MAX_PERCENT = 50;
	/** Healed again: over this share it may fire on the next fall. Above {@link #MAX_PERCENT}, or it would fire on every reading. */
	public static final int REARM_PERCENT = 60;

	private boolean armed;

	/**
	 * One reading, each tick.
	 *
	 * @param percent  the threshold from the option; clamped to {@link #MIN_PERCENT} … {@link #MAX_PERCENT}
	 * @param watching in a run, alive and not spectating; outside of that nothing fires and the next fall needs a heal first
	 * @return whether the alert should come now
	 */
	public boolean update(float health, float max, int percent, boolean watching) {
		if (!watching) {
			armed = false;
			return false;
		}
		if (!(max > 0) || Float.isNaN(health)) return false;
		float share = health / max * 100f;
		if (share >= REARM_PERCENT) {
			armed = true;
			return false;
		}
		if (armed && share < clamp(percent)) {
			armed = false;
			return true;
		}
		return false;
	}

	public static int clamp(int percent) {
		return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent));
	}
}
