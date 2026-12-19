package dev.dungeonkit.core.puzzle

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Puzzle

/** Something about the run's puzzles worth a toast, from [PuzzleFails]. */
sealed interface PuzzleNews {
	/** [puzzle] turned ✖ in the tab list; [player] is who the chat blamed, `null` if no line said. */
	data class Failed(val puzzle: String, val player: String?) : PuzzleNews

	/** A failed [puzzle] was reset with an Architect's First Draft. */
	data class OpenAgain(val puzzle: String) : PuzzleNews

	/** The last open puzzle turned ✔ and none is failed. */
	data object AllDone : PuzzleNews
}

/**
 * Failed puzzles and their reset, once per failure. Which puzzle failed is read from the tab list (✖), because Hypixel's
 * "PUZZLE FAIL! <player> …" names only the player; that line, or Oruo's for the Quiz, gives the name. The reset is the chat
 * line the player who used the Architect's First Draft sees, or the tab list turning ✖ back to ✦, whichever comes first.
 *
 * Only while clearing. The first state of a run (also one joined or rejoined part-way) is taken as it is, so what had
 * failed before is not news; a new run ([RunBoundary.newRun]) or leaving starts over.
 */
// Chat lines from NoammAddons (CC0) src/main/kotlin/com/github/noamm9/features/impl/dungeon/ArchitectDraft.kt; its fetching
// of the item from the sack is left out (not display-only).
class PuzzleFails {
	companion object {
		private val FAIL = Regex("""^PUZZLE FAIL! (\w{1,16}) .+$""")
		private val QUIZ_FAIL = Regex(
			"""^\[STATUE] Oruo the Omniscient: (\w{1,16}) chose the wrong answer! I shall never forget this moment of misrememberance\.$""")
		private val RESET = Regex("""^You used the Architect's First Draft to reset (.+)!$""")

		/** The tab list's name of the puzzle Oruo asks. */
		const val QUIZ = "Quiz"
	}

	private var followed: DungeonState? = null
	/** Names that are ✖ in the tab list (or were, until it says otherwise after a reset). */
	private val failed = HashSet<String>()
	/** Failed ones whose reset the chat already told, so the tab turning ✦ says nothing more. */
	private val reopened = HashSet<String>()
	private var blamed: String? = null
	private var quizBlamed: String? = null
	private var sawOpen = false
	private var allDoneSaid = false

	/** Every state the tracker publishes: what changed in the tab list's puzzles, in that order. */
	fun onState(s: DungeonState?): List<PuzzleNews> {
		val prev = followed
		if (s == null || !s.inDungeon()) {
			followed = null
			return emptyList()
		}
		followed = s
		if (prev == null || RunBoundary.newRun(prev, s)) {
			startOver(s)
			return emptyList()
		}
		if (s.phase() != RunPhase.CLEARING) return emptyList()
		val news = ArrayList<PuzzleNews>(1)
		for (p in s.puzzles()) {
			if (!p.revealed()) continue
			val name = p.name()
			if (p.state() == Puzzle.State.FAILED) {
				if (failed.add(name)) news += PuzzleNews.Failed(name, takeBlame(name))
			} else if (failed.remove(name)) {
				if (!reopened.remove(name)) news += PuzzleNews.OpenAgain(name)
			}
		}
		if (s.puzzles().any { it.state() != Puzzle.State.SOLVED }) sawOpen = true
		else if (sawOpen && !allDoneSaid && everyPuzzleListed(s)) {
			allDoneSaid = true
			news += PuzzleNews.AllDone
		}
		return news
	}

	/** A chat line without formatting: the reset of a failed puzzle, if it names one; a fail line only notes who it was. */
	fun onLine(plain: String): PuzzleNews? {
		if (followed == null) return null
		val line = plain.trim()
		QUIZ_FAIL.matchEntire(line)?.let { quizBlamed = it.groupValues[1]; return null }
		FAIL.matchEntire(line)?.let { blamed = it.groupValues[1]; return null }
		val named = RESET.matchEntire(line)?.groupValues?.get(1)?.trim() ?: return null
		val name = failed.firstOrNull { it.equals(named, ignoreCase = true) } ?: return null
		return if (reopened.add(name)) PuzzleNews.OpenAgain(name) else null
	}

	private fun takeBlame(name: String): String? {
		if (name == QUIZ) quizBlamed?.let { quizBlamed = null; return it }
		return blamed.also { blamed = null }
	}

	private fun everyPuzzleListed(s: DungeonState): Boolean {
		val listed = s.puzzles().size
		return listed > 0 && s.puzzleCount().orElse(listed) <= listed
	}

	private fun startOver(s: DungeonState) {
		failed.clear()
		reopened.clear()
		blamed = null
		quizBlamed = null
		s.puzzles().filter { it.revealed() && it.state() == Puzzle.State.FAILED }.mapTo(failed) { it.name() }
		sawOpen = false
		allDoneSaid = false
	}
}
