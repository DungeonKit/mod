package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import java.util.OptionalInt;

/**
 * The best rank a run can still get, and how many secrets that takes: S+ needs 300 points, not all 40 that secrets give.
 * Every room and open puzzle counts as done, and what isn't known as not lost. Speed and bonus count as they stand, so a
 * death or lost time raises the number and a crypt lowers it.
 *
 * <p>A rank is out of reach only when all secrets and every bonus still to come would leave the run short of it. Where
 * secrets alone are not enough but a bonus can still help, the number is the floor's full share. A function of the state
 * alone: a puzzle that is reset brings S+ back. Mayor Paul's 10 points are not known here (IDEAS "Paul's bonus"), so in his
 * term S+ is given up too early.
 *
 * @param threshold {@link ScoreTables#S_PLUS}, {@link ScoreTables#S}, or {@link #NONE}
 * @param secrets   secrets to find for it, all that count if it is {@link #NONE}; empty while the floor's total is unknown
 */
public record RunGoal(int threshold, OptionalInt secrets) {
	/** Not even S can be reached, as always on the Entrance. */
	public static final int NONE = 0;

	public static RunGoal of(DungeonState s) {
		if (s == null || !s.inDungeon()) return new RunGoal(NONE, OptionalInt.empty());
		Floor floor = s.floor().orElse(null);
		int crypts = ScoreEstimate.bonus(s.crypts(), false).orElse(0);
		boolean mimic = s.mimicKilled();
		int withoutSecrets = ScoreTables.EXPLORE_ROOMS + bestSkill(s)
				+ ScoreEstimate.speed(floor, s.elapsedSeconds()).orElse(ScoreTables.MAX_SPEED) + crypts
				+ (mimic ? ScoreTables.MIMIC_BONUS : 0);
		int threshold = threshold(floor, withoutSecrets + ScoreTables.EXPLORE_SECRETS + bonusAhead(floor, crypts, mimic));
		return new RunGoal(threshold,
				secrets(s, floor, threshold == NONE ? ScoreTables.EXPLORE_SECRETS : threshold - withoutSecrets));
	}

	private static int threshold(Floor floor, int best) {
		if (Floor.ENTRANCE.equals(floor)) return NONE;
		return best >= ScoreTables.S_PLUS ? ScoreTables.S_PLUS : best >= ScoreTables.S ? ScoreTables.S : NONE;
	}

	/** Skill with every room done and every puzzle solved that hasn't failed. Its lower bound is far below any goal. */
	private static int bestSkill(DungeonState s) {
		int failed = 0;
		for (Puzzle p : s.puzzles()) if (p.state() == Puzzle.State.FAILED) failed++;
		return ScoreTables.MAX_SKILL - ScoreTables.PUZZLE_PENALTY * failed
				- ScoreEstimate.deathPenalty(s.deaths().orElse(0));
	}

	/** Bonus points not counted yet: crypts to the cap, the Mimic until called, and Prince and bat, which aren't tracked. */
	private static int bonusAhead(Floor floor, int crypts, boolean mimicKilled) {
		boolean mimicAhead = !mimicKilled && (floor == null || floor.hasMimic());
		return ScoreTables.CRYPT_CAP - crypts + (mimicAhead ? ScoreTables.MIMIC_BONUS : 0) + ScoreTables.PRINCE_BONUS
				+ ScoreTables.BAT_BONUS;
	}

	/** The fewest secrets that give {@code points}, or the floor's full share if none do: both are rounded, so it is looked for instead of worked out. */
	private static OptionalInt secrets(DungeonState s, Floor floor, int points) {
		OptionalInt full = ScoreEstimate.secretsNeeded(s);
		if (full.isEmpty()) return full; // else the floor, the secrets found and their percentage are known
		int found = s.secretsFound().getAsInt();
		double percent = s.secretsPercent().getAsDouble();
		long total = ScoreEstimate.secretsTotal(found, percent);
		int n = 0;
		while (n < full.getAsInt() && ScoreEstimate.secretsPart(floor, n * 100.0 / total) < points) n++;
		// The percentage is rounded too: when it gives the points already, those found are enough.
		return OptionalInt.of(ScoreEstimate.secretsPart(floor, percent) >= points ? Math.min(n, found) : n);
	}
}
