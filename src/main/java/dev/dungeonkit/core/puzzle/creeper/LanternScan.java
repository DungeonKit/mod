package dev.dungeonkit.core.puzzle.creeper;

import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides how much of the room a scan has to read. Reading the whole box around the creeper is about 18,000 blocks, so
 * once two full reads in a row turned up no new lantern only the known lantern blocks ({@link #watched()}) are read,
 * with a full read every {@link #FULL_TICKS} for anything that loaded late. A block that once was a lantern stays
 * watched, so one that changes and changes back is noticed at the next scan.
 */
public final class LanternScan {
	/** Ticks between full reads of a room whose lanterns are known. */
	public static final int FULL_TICKS = 60;
	/** The creeper may move this many blocks on an axis (it stands on a block edge, say) before the box is read anew. */
	static final int DRIFT = 1;

	private final Set<Lantern> seen = new HashSet<>();
	private final List<Lantern> watched = new ArrayList<>();
	private boolean started;
	private boolean settled;
	private long lastFull;
	private int cx, cy, cz;

	/** Whether the scan at {@code tick}, with the creeper in block x, y, z, has to read the whole box. */
	public boolean fullDue(long tick, int x, int y, int z) {
		return !settled || moved(x, y, z) || tick - lastFull >= FULL_TICKS;
	}

	/** The result of a full read around block x, y, z. */
	public void full(long tick, int x, int y, int z, Collection<Lantern> found) {
		if (started && moved(x, y, z)) forget();
		if (!started) {
			started = true;
			cx = x;
			cy = y;
			cz = z;
		}
		lastFull = tick;
		boolean anyNew = false;
		for (Lantern l : found) {
			if (seen.add(l)) {
				watched.add(l);
				anyNew = true;
			}
		}
		settled = !anyNew && !watched.isEmpty();
	}

	/** Every block that was a lantern in some full read: all that other scans read. */
	public List<Lantern> watched() {
		return watched;
	}

	/** Starts over: the next scan is full. */
	public void forget() {
		seen.clear();
		watched.clear();
		started = false;
		settled = false;
	}

	private boolean moved(int x, int y, int z) {
		return Math.abs(x - cx) > DRIFT || Math.abs(y - cy) > DRIFT || Math.abs(z - cz) > DRIFT;
	}
}
