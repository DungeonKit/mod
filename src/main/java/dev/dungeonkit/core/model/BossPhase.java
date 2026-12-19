package dev.dungeonkit.core.model;

import java.util.Optional;

/**
 * The phases of the floor 7 boss fight, in the order they are fought. Each starts with the first {@code [BOSS]} line of
 * the boss it is named after; the Wither King only exists on M7 ({@link Floor#bossNames()} says which floor has whom).
 */
public enum BossPhase {
	MAXOR("Maxor"),
	STORM("Storm"),
	GOLDOR("Goldor"),
	NECRON("Necron"),
	WITHER_KING("Wither King");

	private static final BossPhase[] ALL = values();

	private final String speaker;

	BossPhase(String speaker) {
		this.speaker = speaker;
	}

	/** The name in front of this boss's {@code [BOSS]} lines, also the player-facing name of the phase. */
	public String speaker() {
		return speaker;
	}

	/** The phase {@code speaker} belongs to; empty for every other boss. */
	public static Optional<BossPhase> bySpeaker(String speaker) {
		for (BossPhase p : ALL) if (p.speaker.equals(speaker)) return Optional.of(p);
		return Optional.empty();
	}
}
