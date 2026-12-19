package dev.dungeonkit.core.splits

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.Puzzle
import java.util.OptionalDouble
import java.util.OptionalInt

/** [SplitStates] runs with the score's inputs known, so that the estimate has a total. */
object ScoredStates {
	private val SOLVED = listOf(Puzzle("Quiz", Puzzle.State.SOLVED), Puzzle("Tic Tac Toe", Puzzle.State.SOLVED))

	/**
	 * `s` with everything cleared, 5 crypts, no deaths and both puzzles solved, and `secretsPercent` of the secrets: 100 is
	 * an S+ (305 on a quick F7 or M3), 20 well under it.
	 */
	@JvmStatic
	fun scored(s: DungeonState, secretsPercent: Double): DungeonState = DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(),
		s.phase(), OptionalInt.of(100), s.elapsedSeconds(), s.party(), s.localClass(), OptionalInt.of(50),
		OptionalDouble.of(secretsPercent), OptionalInt.of(5), OptionalInt.of(0), OptionalInt.of(2), SOLVED, s.witherKeysPicked(),
		s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(), s.boss(), s.bossPhase(), s.score(), s.scoreRank(),
		s.completedRooms(), s.bloodRoomCounted(), s.won(), s.mimicKilled())

	/** A [SplitStates.run] whose estimate is under S+ until `sPlusFrom` (an index into the run), and S+ from there on. */
	@JvmStatic
	fun run(states: List<DungeonState>, sPlusFrom: Int): List<DungeonState> =
		states.mapIndexed { i, s -> scored(s, if (i >= sPlusFrom) 100.0 else 20.0) }
}
