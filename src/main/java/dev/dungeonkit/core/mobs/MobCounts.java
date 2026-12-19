package dev.dungeonkit.core.mobs;

import java.util.Collection;

/** How many marked mobs of each kind are in sight. */
public record MobCounts(int starred, int fels, int minibosses) {
	public static final MobCounts NONE = new MobCounts(0, 0, 0);

	public static MobCounts of(Collection<StarredMob> mobs) {
		int s = 0, f = 0, m = 0;
		for (StarredMob mob : mobs) {
			switch (mob.kind()) {
				case STARRED -> s++;
				case FEL -> f++;
				case MINIBOSS -> m++;
			}
		}
		return s == 0 && f == 0 && m == 0 ? NONE : new MobCounts(s, f, m);
	}

	/** Mobs that count toward a room's clear: starred mobs and Fels (minibosses are starred too in a run). */
	public int total() {
		return starred + fels + minibosses;
	}
}
