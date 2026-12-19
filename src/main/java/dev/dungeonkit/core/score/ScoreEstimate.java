package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The run's score as Hypixel would give it if it went to the boss right now, split into its four parts. A part is empty
 * while an input it needs isn't known yet (no tab list, no floor, no timer), and so is the total: the UI shows "—", never
 * a made-up 0.
 *
 * <p>Unfinished puzzles already cost their penalty and rooms left open give nothing, so the estimate rises as the run
 * goes on. Only the blood and the boss room count before they are done, because every run still does them. Formula and
 * tables: {@link ScoreTables}.
 *
 * @param secretsNeeded secrets to find for the full secret part of Explore (S+ can take fewer: {@link RunGoal}); empty until the floor's secret total can
 *                      be worked out (it needs at least one secret found)
 */
public record ScoreEstimate(OptionalInt skill, OptionalInt explore, OptionalInt speed, OptionalInt bonus,
		OptionalInt secretsNeeded) {
	public static final ScoreEstimate UNKNOWN = new ScoreEstimate(OptionalInt.empty(), OptionalInt.empty(),
			OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty());

	/** Sum of the four parts, or empty while any of them is unknown. */
	public OptionalInt total() {
		if (skill.isEmpty() || explore.isEmpty() || speed.isEmpty() || bonus.isEmpty()) return OptionalInt.empty();
		return OptionalInt.of(skill.getAsInt() + explore.getAsInt() + speed.getAsInt() + bonus.getAsInt());
	}

	/** Points still missing for {@code threshold} (0 when reached), or empty while the total is unknown. */
	public OptionalInt missingFor(int threshold) {
		OptionalInt t = total();
		return t.isEmpty() ? t : OptionalInt.of(Math.max(0, threshold - t.getAsInt()));
	}

	/** {@link #secretsNeeded()} of a run's state, without the rest of the estimate. */
	public static OptionalInt secretsNeeded(DungeonState s) {
		return secretsNeeded(s.floor().orElse(null), s.secretsFound(), s.secretsPercent().orElse(Double.NaN));
	}

	/** Estimate for a tracker snapshot. Outside a dungeon everything is unknown. */
	public static ScoreEstimate of(DungeonState s) {
		if (s == null || !s.inDungeon()) return UNKNOWN;
		Floor floor = s.floor().orElse(null);
		double rooms = roomShare(s);
		double secrets = s.secretsPercent().orElse(Double.NaN);
		return new ScoreEstimate(scaled(floor, skill(rooms, s.puzzleCount(), s.puzzles(), s.deaths())),
				explore(floor, rooms, secrets), scaled(floor, speed(floor, s.elapsedSeconds())),
				scaled(floor, bonus(s.crypts(), s.mimicKilled())), secretsNeeded(s));
	}

	private static OptionalInt scaled(Floor floor, OptionalInt points) {
		return points.isEmpty() ? points : OptionalInt.of(ScoreTables.scaled(floor, points.getAsInt()));
	}

	/**
	 * The share of rooms done, 0 to 1, with the blood and the boss room counted until the sidebar can have them; NaN if
	 * unknown. The number of all rooms follows from those done and their percentage. While it can't be worked out, the
	 * percentage stands as it is. The Entrance has no boss room.
	 */
	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/utils/dungeons/map/handlers/ScoreTracker.kt
	static double roomShare(DungeonState s) {
		if (s.clearedPercent().isEmpty()) return Double.NaN;
		double cleared = Math.clamp(s.clearedPercent().getAsInt(), 0, 100) / 100.0;
		int done = s.completedRooms().orElse(0);
		if (done <= 0 || cleared <= 0) return cleared;
		double all = Math.floor(done / cleared + 0.4);
		if (!s.bloodRoomCounted()) done++;
		boolean bossAhead = s.phase() != RunPhase.BOSS && s.phase() != RunPhase.END;
		if (bossAhead && !s.floor().equals(Optional.of(Floor.ENTRANCE))) done++;
		return Math.min(1, done / all);
	}

	/**
	 * 20 + 80 × rooms − 10 per failed or unfinished puzzle − 2 per death (1 for the first), within 20–100. Puzzles the tab counts but
	 * doesn't list yet count as unfinished. Unknown if the rooms, the puzzle count or deaths are unknown.
	 */
	static OptionalInt skill(double rooms, OptionalInt puzzleCount, List<Puzzle> puzzles, OptionalInt deaths) {
		if (Double.isNaN(rooms) || deaths.isEmpty()) return OptionalInt.empty();
		int total = puzzleCount.isPresent() ? puzzleCount.getAsInt() : puzzles.isEmpty() ? -1 : puzzles.size();
		if (total < 0) return OptionalInt.empty();
		int solved = 0;
		for (Puzzle p : puzzles) if (p.state() == Puzzle.State.SOLVED) solved++;
		int notDone = Math.max(0, Math.max(total, puzzles.size()) - solved);
		int v = ScoreTables.SKILL_BASE + roomsPart(ScoreTables.SKILL_ROOMS, rooms)
				- ScoreTables.PUZZLE_PENALTY * notDone - deathPenalty(deaths.getAsInt());
		return OptionalInt.of(Math.clamp(v, ScoreTables.SKILL_BASE, ScoreTables.MAX_SKILL));
	}

	static int deathPenalty(int deaths) {
		return Math.max(0, ScoreTables.DEATH_PENALTY * deaths - ScoreTables.FIRST_DEATH_DISCOUNT);
	}

	/**
	 * 60 × rooms + 40 × (secrets found ÷ required share, within 0–1), both rounded down. Unknown without the
	 * floor, the rooms or the secrets percentage. A junk negative percentage can't eat into the rooms part.
	 */
	static OptionalInt explore(Floor floor, double rooms, double secretsPercent) {
		if (floor == null || Double.isNaN(rooms) || Double.isNaN(secretsPercent)) return OptionalInt.empty();
		return OptionalInt.of(ScoreTables.scaled(floor, roomsPart(ScoreTables.EXPLORE_ROOMS, rooms))
				+ ScoreTables.scaled(floor, secretsPart(floor, secretsPercent)));
	}

	/** The part of Explore that secrets give, 0 to {@link ScoreTables#EXPLORE_SECRETS}, before the floor's scale. */
	static int secretsPart(Floor floor, double secretsPercent) {
		double share = Math.clamp(secretsPercent / 100.0 / ScoreTables.secretRequirement(floor), 0.0, 1.0);
		return (int) Math.floor(ScoreTables.EXPLORE_SECRETS * share + 1e-6);
	}

	static OptionalInt speed(Floor floor, OptionalInt elapsedSeconds) {
		if (floor == null || elapsedSeconds.isEmpty()) return OptionalInt.empty();
		return OptionalInt.of(ScoreTables.speed(elapsedSeconds.getAsInt(), ScoreTables.timeLimitSeconds(floor)));
	}

	/**
	 * Crypts up to the cap, and the Mimic once called, before the floor's scale. Unknown while the crypts are: the tab list
	 * isn't read yet. Prince and bat join here once they are tracked.
	 */
	static OptionalInt bonus(OptionalInt crypts, boolean mimicKilled) {
		if (crypts.isEmpty()) return OptionalInt.empty();
		return OptionalInt.of(Math.min(ScoreTables.CRYPT_CAP, Math.max(0, crypts.getAsInt()))
				+ (mimicKilled ? ScoreTables.MIMIC_BONUS : 0));
	}

	/**
	 * ceil(total secrets × required share), where total ≈ found ÷ percent. Unknown until at least one secret is found
	 * (0 of an unknown total says nothing about the total).
	 */
	static OptionalInt secretsNeeded(Floor floor, OptionalInt found, double percent) {
		if (floor == null || found.isEmpty() || Double.isNaN(percent) || percent <= 0 || found.getAsInt() <= 0) {
			return OptionalInt.empty();
		}
		return OptionalInt.of((int) Math.ceil(secretsTotal(found.getAsInt(), percent) * ScoreTables.secretRequirement(floor) - 1e-6));
	}

	/** The floor's secrets, as far as {@code found} of them being {@code percent} tells; both have to be above 0. */
	static long secretsTotal(int found, double percent) {
		return Math.round(found * 100.0 / percent);
	}

	private static int roomsPart(int max, double rooms) {
		return (int) Math.floor(max * rooms + 1e-6);
	}
}
