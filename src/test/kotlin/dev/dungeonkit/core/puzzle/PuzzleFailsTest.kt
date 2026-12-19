package dev.dungeonkit.core.puzzle

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.model.Puzzle
import dev.dungeonkit.core.model.Puzzle.State.FAILED
import dev.dungeonkit.core.model.Puzzle.State.PENDING
import dev.dungeonkit.core.model.Puzzle.State.SOLVED
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.OptionalInt

class PuzzleFailsTest {
	companion object {
		private val F7 = Floor(false, 7)

		/** A state on [floor] in [phase] whose tab list shows [puzzles]; [count] is the "Puzzles: (n)" header, `null` for none. */
		fun state(vararg puzzles: Puzzle, phase: RunPhase = RunPhase.CLEARING, floor: Floor = F7, count: Int? = puzzles.size)
			: DungeonState {
			val s = SplitStates.at(floor, phase, if (phase == RunPhase.LOBBY) null else 200, false, false)
			return DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(), s.elapsedSeconds(), s.party(),
				s.localClass(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(),
				count?.let { OptionalInt.of(it) } ?: OptionalInt.empty(), puzzles.toList(), s.witherKeysPicked(), s.bloodKeyPicked(),
				s.bloodOpened(), s.bloodCleared(), s.boss(), s.bossPhase(), s.score(), s.scoreRank(), s.completedRooms(),
				s.bloodRoomCounted(), s.won(), s.mimicKilled())
		}

		fun quiz(state: Puzzle.State) = Puzzle("Quiz", state)
		fun blaze(state: Puzzle.State) = Puzzle("Higher Or Lower", state)
		val WEIRDOS = Puzzle("Three Weirdos", SOLVED)
	}

	/** The fixture's rows: kind, player or puzzle, line. */
	private val rows = javaClass.getResourceAsStream("/samples/puzzle_fails.txt")!!.bufferedReader().readLines()
		.filter { it.isNotBlank() && !it.startsWith("#") }
		.map { it.split('\t') }

	private fun line(kind: String, who: String) = rows.first { it[0] == kind && it[1] == who }[2]

	/** A tracker in a run already under way with [puzzles]. */
	private fun inRun(vararg puzzles: Puzzle): PuzzleFails {
		val f = PuzzleFails()
		f.onState(state(phase = RunPhase.LOBBY, count = null))
		f.onState(state(*puzzles))
		return f
	}

	@Test
	fun aFailNamesThePuzzleFromTheTabAndThePlayerFromChat() {
		val f = inRun(WEIRDOS, blaze(PENDING), quiz(PENDING))
		assertNull(f.onLine(line("fail", "Alex_01")))
		assertEquals(listOf(PuzzleNews.Failed("Higher Or Lower", "Alex_01")), f.onState(state(WEIRDOS, blaze(FAILED), quiz(PENDING))))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, blaze(FAILED), quiz(PENDING))), "once per failure")
	}

	@Test
	fun oruoBlamesTheQuizOnly() {
		val f = inRun(WEIRDOS, blaze(PENDING), quiz(PENDING))
		f.onLine(line("quiz", "Steve"))
		f.onLine(line("fail", "Alex_01"))
		assertEquals(listOf(PuzzleNews.Failed("Quiz", "Steve")), f.onState(state(WEIRDOS, blaze(PENDING), quiz(FAILED))))
		assertEquals(listOf(PuzzleNews.Failed("Higher Or Lower", "Alex_01")), f.onState(state(WEIRDOS, blaze(FAILED), quiz(FAILED))))
	}

	@Test
	fun aFailWithoutALineHasNoPlayerAndABlameIsUsedOnce() {
		val f = inRun(blaze(PENDING), quiz(PENDING))
		f.onLine(line("fail", "Steve"))
		assertEquals(listOf(PuzzleNews.Failed("Quiz", "Steve")), f.onState(state(blaze(PENDING), quiz(FAILED))))
		assertEquals(listOf(PuzzleNews.Failed("Higher Or Lower", null)), f.onState(state(blaze(FAILED), quiz(FAILED))))
	}

	@Test
	fun theResetLineReopensItOnceAndTheTabSaysNothingMore() {
		val g = inRun(WEIRDOS, quiz(PENDING))
		g.onState(state(WEIRDOS, quiz(FAILED)))
		assertEquals(PuzzleNews.OpenAgain("Quiz"), g.onLine(line("reset", "Quiz")))
		assertNull(g.onLine(line("reset", "Quiz")))
		assertEquals(listOf<PuzzleNews>(), g.onState(state(WEIRDOS, quiz(FAILED))), "the tab hasn't caught up yet")
		assertEquals(listOf<PuzzleNews>(), g.onState(state(WEIRDOS, quiz(PENDING))))
		assertEquals(listOf(PuzzleNews.Failed("Quiz", null)), g.onState(state(WEIRDOS, quiz(FAILED))), "failed again is news again")
	}

	@Test
	fun withoutTheResetLineTheTabReopensIt() {
		val f = inRun(quiz(PENDING), blaze(PENDING))
		f.onState(state(quiz(FAILED), blaze(PENDING)))
		assertNull(f.onLine(line("reset", "Higher Or Lower")), "not a failed one")
		assertEquals(listOf(PuzzleNews.OpenAgain("Quiz")), f.onState(state(quiz(PENDING), blaze(PENDING))))
	}

	@Test
	fun allDoneOnceWhenTheLastTurnsSolved() {
		val f = inRun(WEIRDOS, quiz(PENDING), Puzzle("???", PENDING))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, quiz(SOLVED), Puzzle("???", PENDING))))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, quiz(SOLVED), count = 3)), "one isn't listed")
		assertEquals(listOf(PuzzleNews.AllDone), f.onState(state(WEIRDOS, quiz(SOLVED), blaze(SOLVED))))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, quiz(SOLVED), blaze(SOLVED))))
	}

	@Test
	fun aFailedOneSolvedAfterAResetCountsForAllDone() {
		val f = inRun(WEIRDOS, quiz(PENDING))
		f.onState(state(WEIRDOS, quiz(FAILED)))
		assertEquals(listOf(PuzzleNews.OpenAgain("Quiz"), PuzzleNews.AllDone), f.onState(state(WEIRDOS, quiz(SOLVED))))
	}

	@Test
	fun aRunJoinedPartWayKeepsWhatWasThere() {
		val f = PuzzleFails()
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, quiz(FAILED))))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(WEIRDOS, quiz(FAILED))))
		val g = PuzzleFails()
		g.onState(state(WEIRDOS, quiz(SOLVED)))
		assertEquals(listOf<PuzzleNews>(), g.onState(state(WEIRDOS, quiz(SOLVED))), "all done before it came")
	}

	@Test
	fun aNewRunOrLeavingStartsOver() {
		val f = inRun(quiz(PENDING))
		f.onLine(line("quiz", "Steve"))
		f.onState(state(phase = RunPhase.LOBBY, count = null))
		f.onState(state(quiz(PENDING)))
		assertEquals(listOf(PuzzleNews.Failed("Quiz", null)), f.onState(state(quiz(FAILED))), "the blame was the last run's")
		f.onState(DungeonState.OUTSIDE)
		assertNull(f.onLine(line("reset", "Quiz")), "outside")
		f.onState(state(quiz(FAILED)))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(quiz(FAILED))))
	}

	@Test
	fun quietOutsideTheClearing() {
		val f = inRun(quiz(PENDING))
		assertEquals(listOf<PuzzleNews>(), f.onState(state(quiz(FAILED), phase = RunPhase.BOSS)))
	}

	@Test
	fun everyFixtureLineIsRead() {
		for ((kind, who, text) in rows) {
			val f = inRun(quiz(PENDING), blaze(PENDING))
			when (kind) {
				"fail", "quiz" -> {
					assertNull(f.onLine(text))
					val failing = if (kind == "quiz") quiz(FAILED) else blaze(FAILED)
					val other = if (kind == "quiz") blaze(PENDING) else quiz(PENDING)
					assertEquals(listOf(PuzzleNews.Failed(failing.name(), who)), f.onState(state(failing, other)), text)
				}
				"reset" -> {
					f.onState(state(quiz(FAILED), blaze(FAILED)))
					assertEquals(PuzzleNews.OpenAgain(who), f.onLine(text))
				}
				else -> error(kind)
			}
		}
	}
}
