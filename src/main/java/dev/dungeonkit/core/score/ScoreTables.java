package dev.dungeonkit.core.score;

import dev.dungeonkit.core.model.Floor;

/**
 * Every Hypixel number the score estimate depends on, in one place so a real capture can fix them in one edit.
 *
 * <p>Secret requirements, time limits, the speed curve and the penalties are the ones NoammAddons uses (utils/dungeons/map/
 * handlers/ScoreTracker.kt). The Entrance gives less.
 * The cut-offs under S are from memory. Not yet compared with a score screen.
 */
public final class ScoreTables {
	private ScoreTables() {}

	public static final int MAX_SKILL = 100;
	public static final int MAX_EXPLORE = 100;
	public static final int MAX_SPEED = 100;
	/** Skill before rooms: the part a run gets just for existing. */
	public static final int SKILL_BASE = 20;
	/** Skill from clearing every room. */
	public static final int SKILL_ROOMS = 80;
	/** Explore from clearing every room. */
	public static final int EXPLORE_ROOMS = 60;
	/** Explore from finding the floor's required share of secrets. */
	public static final int EXPLORE_SECRETS = 40;
	/** Skill lost per failed or unfinished puzzle. */
	public static final int PUZZLE_PENALTY = 10;
	/** Skill lost per death, except the first. */
	public static final int DEATH_PENALTY = 2;
	/** How much less the first death costs. That needs a Spirit pet, which we can't see; parties nearly always have one. */
	public static final int FIRST_DEATH_DISCOUNT = 1;
	/** Crypts that count towards the bonus, one point each. */
	public static final int CRYPT_CAP = 5;
	/** Bonus for killing the Mimic (F6/F7 and Master), counted once a teammate calls it ({@code DungeonState.mimicKilled}). */
	public static final int MIMIC_BONUS = 2;
	/** Bonus for killing a Prince, not tracked yet: IDEAS "Mimic and Prince tracker". */
	public static final int PRINCE_BONUS = 1;
	/** Bonus for "A Bat has been slain", not tracked yet. Other dungeon mods count it too. */
	public static final int BAT_BONUS = 1;

	/** The Entrance gives this share of every part of the score. */
	private static final double ENTRANCE_SHARE = 0.7;

	public static final int S_PLUS = 300;
	public static final int S = 270;
	public static final int A = 230;
	public static final int B = 160;
	public static final int C = 100;

	/** What {@code points} in one part of the score are worth on {@code floor} ({@code null}, not known: all of them). */
	public static int scaled(Floor floor, int points) {
		return Floor.ENTRANCE.equals(floor) ? (int) Math.round(points * ENTRANCE_SHARE) : points;
	}

	/** Share of the floor's secrets (0–1) that gives the full secret part of Explore. */
	public static double secretRequirement(Floor floor) {
		if (floor.master()) return 1.0;
		return switch (floor.number()) {
			case 0, 1 -> 0.30;
			case 2 -> 0.40;
			case 3 -> 0.50;
			case 4 -> 0.60;
			case 5 -> 0.70;
			case 6 -> 0.85;
			default -> 1.0;
		};
	}

	/** Run time in seconds up to which Speed is full. */
	public static int timeLimitSeconds(Floor floor) {
		if (floor.master()) {
			return switch (floor.number()) {
				case 6 -> 600;
				case 7 -> 840;
				default -> 480;
			};
		}
		return switch (floor.number()) {
			case 4, 6 -> 720;
			case 7 -> 840;
			default -> 600;
		};
	}

	/**
	 * Speed for a run time: full up to the limit, then falling piecewise linearly with the share of the limit gone
	 * over (−1 per 2% to +20%, −1 per 3.5% to +40%, −1 per 4% to +50%, −1 per 5% to +60%, then −1 per 6%), never
	 * below 0.
	 */
	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/utils/dungeons/map/handlers/ScoreTracker.kt
	public static int speed(int elapsedSeconds, int limitSeconds) {
		if (elapsedSeconds <= limitSeconds) return MAX_SPEED;
		double over = (elapsedSeconds - limitSeconds) * 100.0 / limitSeconds;
		double lost = Math.min(over, 20) / 2;
		if (over > 20) lost += Math.min(over - 20, 20) / 3.5;
		if (over > 40) lost += Math.min(over - 40, 10) / 4;
		if (over > 50) lost += Math.min(over - 50, 10) / 5;
		if (over > 60) lost += (over - 60) / 6;
		return Math.max(0, MAX_SPEED - (int) Math.ceil(lost - 1e-9));
	}

	/** Hypixel's rank letter for a score. */
	public static String tier(int score) {
		if (score >= S_PLUS) return "S+";
		if (score >= S) return "S";
		if (score >= A) return "A";
		if (score >= B) return "B";
		if (score >= C) return "C";
		return "D";
	}
}
