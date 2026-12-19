package dev.dungeonkit.core.target;

/**
 * Which target the card shows and how strongly. Fed every tick with what the player looks at or last hit
 * ({@link #see}, {@code null} for nothing); the card stays on the last target for {@link #LINGER_MS} after the player looks
 * away, then fades out over the given exit time. A new target replaces the old one at once; the same entity seen again
 * only updates its health. A target that died lingers too (the card reads 0 so the kill is seen), but never longer
 * than that. {@link #forget()} (leaving a run, the feature turned off) drops it without a fade. Pure; no allocation.
 */
public final class TargetTracker {
	/** How long the card stays after the player stops looking at its target. */
	public static final long LINGER_MS = 2000;

	private long exitMs;
	private Target target;
	private long lastSeen;

	/** @param exitMs how long the fade out takes ({@code 0}: the card goes at once, as Reduce motion has it) */
	public TargetTracker(long exitMs) {
		this.exitMs = Math.max(0, exitMs);
	}

	/** Changes the fade out's length (Reduce motion turned on or off); 0 = the card goes at the end of the linger. */
	public void exitMs(long exitMs) {
		this.exitMs = Math.max(0, exitMs);
	}

	/**
	 * What the player looks at or hit this tick, or {@code null}. Returns whether the shown target changed (another
	 * entity, or the same one with other health or details), so the card is rebuilt only then.
	 */
	public boolean see(Target t, long now) {
		if (t == null) return false;
		// A dying mob's tag can flicker back for a tick: once dead, it stays dead. Only a marked mob's: a teammate who is back
		// (revived) and a boss bar that fills again between phases are real.
		if (target != null && target.dead() && t.id() == target.id() && !t.dead() && t.kind().fromTag()) return false;
		boolean changed = !t.equals(target);
		// An equal target keeps the instance already shown, so the card (which refills on a new instance) isn't rebuilt.
		if (changed) target = t;
		// Looking on at a dead mob does not keep its card up: it lingers from the moment it died.
		if (changed || !t.dead()) lastSeen = now;
		return changed;
	}

	/** Drops the target at once (no fade). */
	public void forget() {
		target = null;
	}

	/** The target the card shows now, or {@code null} once it has faded out. */
	public Target shown(long now) {
		if (target == null) return null;
		if (now - lastSeen >= LINGER_MS + exitMs) {
			target = null;
			return null;
		}
		return target;
	}

	/** Whether the player is looking at the target right now (not lingering), as of {@code now} with ticks of {@code tickMs}. */
	public boolean live(long now, long tickMs) {
		return target != null && now - lastSeen <= tickMs;
	}

	/** How opaque the card is: 1 while seen and lingering, then down to 0 over the exit time; 0 with no target. */
	public float alpha(long now) {
		if (shown(now) == null) return 0f;
		long past = now - lastSeen - LINGER_MS;
		if (past <= 0) return 1f;
		if (exitMs == 0) return 0f;
		return Math.max(0f, 1f - past / (float) exitMs);
	}
}
