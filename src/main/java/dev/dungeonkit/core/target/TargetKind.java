package dev.dungeonkit.core.target;

import dev.dungeonkit.core.mobs.MobKind;

/** What the target card shows: a marked mob of one of the starred kinds, a boss, or a teammate. */
public enum TargetKind {
	STARRED, FEL, MINIBOSS, BOSS, TEAMMATE;

	/** Whether the health comes from a mob's name tag (the marked kinds), not from a boss bar or the tab list. */
	public boolean fromTag() {
		return this == STARRED || this == FEL || this == MINIBOSS;
	}

	/** The card kind of a marked mob's tag. */
	public static TargetKind of(MobKind kind) {
		return switch (kind) {
			case STARRED -> STARRED;
			case FEL -> FEL;
			case MINIBOSS -> MINIBOSS;
		};
	}
}
