package dev.dungeonkit.core.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.model.Puzzle.State;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

public class PuzzleStatusTest {
	private static final Floor F7 = new Floor(false, 7);
	private static final Puzzle QUIZ_FAILED = new Puzzle("Quiz", State.FAILED);
	private static final Puzzle ICE_OPEN = new Puzzle("Ice Fill", State.PENDING);
	private static final Puzzle MAZE_DONE = new Puzzle("Teleport Maze", State.SOLVED);
	private static final Puzzle HIDDEN = new Puzzle("???", State.PENDING);

	/** @param count what "Puzzles: (n)" says; {@code null} when the tab list hasn't got the line */
	public static DungeonState state(Floor floor, RunPhase phase, Integer count, Puzzle... puzzles) {
		return new DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.empty(), OptionalInt.of(60),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), count == null ? OptionalInt.empty() : OptionalInt.of(count), List.of(puzzles), 0, false,
				false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
	}

	private static PuzzleStatus shown(Integer count, Puzzle... puzzles) {
		return PuzzleStatus.of(state(F7, RunPhase.CLEARING, count, puzzles)).orElseThrow();
	}

	private static boolean hidden(DungeonState s) {
		return PuzzleStatus.of(s).isEmpty();
	}

	@Test
	void theSampleTabList() {
		TabListParser.Info tab = TabListParser.parse(Samples.lines("tab_f7_clearing.txt"));
		PuzzleStatus s = shown(tab.puzzleCount().orElseThrow(), tab.puzzles().toArray(Puzzle[]::new));
		assertEquals(List.of(new Puzzle("Three Weirdos", State.SOLVED), QUIZ_FAILED), s.named());
		assertEquals(1, s.notFound());
		assertEquals(0, s.notListed());
		assertEquals(1, s.solved());
		assertEquals(3, s.total());
		assertEquals(10, s.cost());
	}

	@Test
	void unknownUntilTheTabListSaysSomething() {
		assertFalse(shown(null).known());
		assertTrue(shown(null, ICE_OPEN).known(), "lines without the count");
		assertTrue(shown(2).known(), "the count without lines");
	}

	@Test
	void whatTheTabOnlyCountsIsNotCalledOpen() {
		PuzzleStatus s = shown(4, MAZE_DONE, HIDDEN);
		assertEquals(2, s.notListed());
		assertEquals(1, s.notFound());
		assertEquals(4, s.total());
		assertEquals(3, shown(3).notListed());
	}

	@Test
	void oneWithoutANameThatIsNotOpenStillCounts() {
		Puzzle failed = new Puzzle("???", State.FAILED);
		PuzzleStatus s = shown(2, failed, HIDDEN);
		assertEquals(List.of(failed), s.named());
		assertEquals(1, s.notFound());
		assertEquals(2, s.total());
		assertEquals(10, s.cost());
	}

	@Test
	void moreLinesThanTheCountSaysAreAllThere() {
		PuzzleStatus s = shown(1, MAZE_DONE, ICE_OPEN);
		assertEquals(0, s.notListed());
		assertEquals(2, s.total());
		assertEquals(2, shown(null, MAZE_DONE, ICE_OPEN).total(), "no count line");
	}

	@Test
	void goneOnceAllAreSolvedButNotBefore() {
		assertTrue(hidden(state(F7, RunPhase.CLEARING, 1, MAZE_DONE)));
		assertTrue(hidden(state(F7, RunPhase.CLEARING, null, MAZE_DONE)));
		assertFalse(hidden(state(F7, RunPhase.CLEARING, 2, MAZE_DONE)), "the tab counts one more");
		assertFalse(hidden(state(F7, RunPhase.CLEARING, 2, MAZE_DONE, QUIZ_FAILED)), "a failed one can be reset");
	}

	@Test
	void aRunWithoutPuzzlesHasNothingToShow() {
		assertTrue(hidden(state(F7, RunPhase.CLEARING, 0)));
	}

	@Test
	void onlyWhileClearing() {
		for (RunPhase phase : RunPhase.values()) {
			assertEquals(phase != RunPhase.CLEARING, hidden(state(F7, phase, 2, ICE_OPEN, QUIZ_FAILED)), phase.name());
		}
		assertTrue(hidden(DungeonState.OUTSIDE));
		assertTrue(hidden(null));
	}

	@Test
	void everyFailedOneCostsAndTheEntranceChargesLess() {
		assertEquals(0, shown(2, MAZE_DONE, ICE_OPEN).cost());
		assertEquals(20, shown(2, QUIZ_FAILED, new Puzzle("Boulder", State.FAILED)).cost());
		assertEquals(7, PuzzleStatus.of(state(Floor.ENTRANCE, RunPhase.CLEARING, 1, QUIZ_FAILED)).orElseThrow().cost());
		assertEquals(10, PuzzleStatus.of(state(null, RunPhase.CLEARING, 1, QUIZ_FAILED)).orElseThrow().cost(),
				"floor not known");
	}
}
