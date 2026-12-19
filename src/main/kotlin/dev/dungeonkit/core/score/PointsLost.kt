package dev.dungeonkit.core.score

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.model.Puzzle
import dev.dungeonkit.core.score.PointLoss.Kind
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Score points a run didn't get, as data: whoever shows them picks the words.
 *
 * @param name   the puzzle's name; `null` for one nobody found, and for the other kinds
 * @param points what it cost, on the run's floor
 */
data class PointLoss(val kind: Kind, val name: String?, val points: Int) {
	/** In the order losses of the same size are listed. */
	enum class Kind { PUZZLE, SECRETS, DEATHS, TIME, ROOMS, CRYPTS, MIMIC }
}

/**
 * What kept a run from full marks: each part of [ScoreEstimate] against its maximum in [ScoreTables], with Skill split into
 * puzzles (failed and open alike, one entry each), deaths and rooms. Unlike [MissingPoint], which lists what can still be got,
 * this is for after the run. Prince and bat aren't tracked, so they are never lost; the Mimic only on floors that have one.
 * Skill's floor of 20 is left out: a run so bad that it matters has more to fix than these rows.
 */
object PointsLost {
	/** Every loss, largest first, ties in the order of [PointLoss.Kind]; empty outside a dungeon. What isn't known isn't listed. */
	@JvmStatic
	fun of(s: DungeonState?): List<PointLoss> {
		if (s == null || !s.inDungeon()) return emptyList()
		val floor: Floor? = s.floor().orElse(null)
		fun scaled(points: Int) = ScoreTables.scaled(floor, points)
		val all = mutableListOf<PointLoss>()
		fun add(kind: Kind, points: Int, name: String? = null) {
			if (points > 0) all += PointLoss(kind, name, points)
		}

		val unsolved = s.puzzles().filter { it.state() != Puzzle.State.SOLVED }
		unsolved.forEach { add(Kind.PUZZLE, scaled(ScoreTables.PUZZLE_PENALTY), if (it.revealed()) it.name() else null) }
		val unlisted = if (s.puzzleCount().isPresent) s.puzzleCount().asInt - s.puzzles().size else 0
		repeat(max(0, unlisted)) { add(Kind.PUZZLE, scaled(ScoreTables.PUZZLE_PENALTY)) }

		if (floor != null && s.secretsPercent().isPresent) {
			add(Kind.SECRETS, scaled(ScoreTables.EXPLORE_SECRETS) -
				scaled(ScoreEstimate.secretsPart(floor, s.secretsPercent().asDouble)))
		}
		if (s.deaths().isPresent) add(Kind.DEATHS, scaled(ScoreEstimate.deathPenalty(s.deaths().asInt)))
		ScoreEstimate.speed(floor, s.elapsedSeconds()).ifPresent {
			add(Kind.TIME, scaled(ScoreTables.MAX_SPEED) - scaled(it))
		}
		val rooms = ScoreEstimate.roomShare(s)
		if (!rooms.isNaN()) {
			add(Kind.ROOMS, scaled(ScoreTables.SKILL_ROOMS) - scaled(roomsPart(ScoreTables.SKILL_ROOMS, rooms)) +
				scaled(ScoreTables.EXPLORE_ROOMS) - scaled(roomsPart(ScoreTables.EXPLORE_ROOMS, rooms)))
		}
		if (s.crypts().isPresent) {
			add(Kind.CRYPTS, scaled(ScoreTables.CRYPT_CAP) - scaled(min(ScoreTables.CRYPT_CAP, max(0, s.crypts().asInt))))
		}
		if (floor?.hasMimic() == true && !s.mimicKilled()) add(Kind.MIMIC, scaled(ScoreTables.MIMIC_BONUS))
		// Stable: ties stay in the order they were added, which is that of Kind.
		return all.sortedByDescending { it.points }
	}

	/** As [ScoreEstimate]'s rooms part: rounded down. */
	private fun roomsPart(max: Int, rooms: Double): Int = floor(max * rooms + 1e-6).toInt()
}
