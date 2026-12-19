package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.BossStep;
import dev.dungeonkit.core.model.Floor;
import java.util.Optional;

/**
 * The moments of a run that get a time, in run order. Times are measured from the run start (Mort), so the start
 * itself is always 0:00 and has no row of its own. Maxor has none either: their first line is {@link #BOSS}. Floors 1 to 6
 * have a row for each later part of their fight ({@link BossStep}, at most two a floor) where floor 7 has its phases.
 */
public enum Split {
	BLOOD_OPEN("blood_open", "Blood opened"),
	BLOOD_CLEARED("blood_cleared", "Blood cleared"),
	BOSS("boss", "Boss"),
	BONZO_AGAIN(BossStep.BONZO_AGAIN),
	SCARF(BossStep.SCARF),
	PROFESSOR(BossStep.PROFESSOR),
	GUARDIFESSOR(BossStep.GUARDIFESSOR),
	THORN(BossStep.THORN),
	LIVID(BossStep.LIVID),
	GIANTS(BossStep.GIANTS),
	SADAN(BossStep.SADAN),
	STORM("storm", BossPhase.STORM),
	GOLDOR("goldor", BossPhase.GOLDOR),
	NECRON("necron", BossPhase.NECRON),
	WITHER_KING("wither_king", BossPhase.WITHER_KING),
	END("end", "End");

	private static final Split[] ALL = values();

	private final String key;
	private final String label;
	private final Optional<BossPhase> bossPhase;
	private final Optional<BossStep> bossStep;

	Split(String key, String label) {
		this.key = key;
		this.label = label;
		this.bossPhase = Optional.empty();
		this.bossStep = Optional.empty();
	}

	Split(String key, BossPhase phase) {
		this.key = key;
		this.label = phase.speaker();
		this.bossPhase = Optional.of(phase);
		this.bossStep = Optional.empty();
	}

	Split(BossStep step) {
		this.key = step.getKey();
		this.label = step.getLabel();
		this.bossPhase = Optional.empty();
		this.bossStep = Optional.of(step);
	}

	/** Stable lower_snake_case key, used in the personal-best file. */
	public String key() {
		return key;
	}

	/** Sentence-case label for the HUD (docs/DESIGN.md "Type and spacing"). */
	public String label() {
		return label;
	}

	/** The floor 7 boss phase whose start this split times; empty for the splits every floor has. */
	public Optional<BossPhase> bossPhase() {
		return bossPhase;
	}

	/** The floor 1 to 6 part of the boss fight whose start this split times; empty for every other split. */
	public Optional<BossStep> bossStep() {
		return bossStep;
	}

	/**
	 * Whether runs on {@code floor} have this split. A floor not known yet has the splits nearly every floor has. The
	 * Entrance has no boss room ({@link Floor#bossNames()}), so no {@link #BOSS} either.
	 */
	public boolean on(Optional<Floor> floor) {
		if (this == BOSS) return floor.isEmpty() || !floor.get().bossNames().isEmpty();
		if (bossStep.isPresent()) return floor.isPresent() && bossStep.get().on(floor.get());
		return bossPhase.isEmpty()
				|| (floor.isPresent() && floor.get().bossNames().contains(bossPhase.get().speaker()));
	}

	/** Shared array of every split, in order; don't modify. */
	static Split[] all() {
		return ALL;
	}

	public static Split byKey(String key) {
		for (Split s : ALL) if (s.key.equals(key)) return s;
		return null;
	}
}
