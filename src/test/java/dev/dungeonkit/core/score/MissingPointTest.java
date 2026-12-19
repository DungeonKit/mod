package dev.dungeonkit.core.score;

import static dev.dungeonkit.core.score.ScoreEstimateTest.F5;
import static dev.dungeonkit.core.score.ScoreEstimateTest.F7;
import static dev.dungeonkit.core.score.ScoreEstimateTest.FAILED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.PENDING;
import static dev.dungeonkit.core.score.ScoreEstimateTest.SOLVED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.state;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.score.MissingPoint.Kind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MissingPointTest {
	private static final Puzzle ICE_FILL = new Puzzle("Ice Fill", Puzzle.State.PENDING);

	private static MissingPoint puzzle(String name) {
		return new MissingPoint(Kind.PUZZLE, Optional.ofNullable(name), 1, 10);
	}

	private static MissingPoint of(Kind kind, int count, int worth) {
		return new MissingPoint(kind, Optional.empty(), count, worth);
	}

	@Test
	void everythingMissingMostPointsFirst() {
		// 20 of 40 secrets on F7, and S+ takes 37 points of them beside the 3 crypts.
		assertEquals(List.of(of(Kind.SECRETS, 17, 17), puzzle("Ice Fill"), of(Kind.CRYPTS, 2, 2)),
				MissingPoint.of(state(F7, 90, 300, 20, 50.0, 3, 0, 2, List.of(SOLVED, ICE_FILL))));
		// 37 of 40 secrets, 39 needed beside one crypt: 2 points, fewer than 4 crypts.
		assertEquals(List.of(puzzle("Ice Fill"), of(Kind.CRYPTS, 4, 4), of(Kind.SECRETS, 2, 2)),
				MissingPoint.of(state(F7, 90, 300, 37, 92.5, 1, 0, 2, List.of(SOLVED, ICE_FILL))));
	}

	@Test
	void aPerfectRunMissesNothing() {
		assertEquals(List.of(), MissingPoint.of(ScoreEstimateTest.perfect(F7)));
	}

	@Test
	void unknownIsNotMissing() {
		assertEquals(List.of(), MissingPoint.of(state(F7, 90, 300, null, null, null, null, null, List.of())));
		assertEquals(List.of(), MissingPoint.of(DungeonState.OUTSIDE));
		assertEquals(List.of(), MissingPoint.of(null));
		// No secret found yet: the floor's total can't be worked out.
		assertEquals(List.of(), MissingPoint.of(state(F7, 90, 300, 0, 0.0, 5, 0, 0, List.of())));
		// Floor unknown: so is how many secrets it needs.
		assertEquals(List.of(), MissingPoint.of(state(null, 90, 300, 20, 50.0, 5, 0, 0, List.of())));
	}

	/** The tracker clears everything on leaving, but the numbers of a run mean nothing outside one. */
	@Test
	void nothingOutsideADungeon() {
		DungeonState in = state(F7, 90, 300, 20, 50.0, 3, 0, 1, List.of(ICE_FILL));
		assertEquals(3, MissingPoint.of(in).size());
		assertEquals(List.of(), MissingPoint.of(new DungeonState(true, false, in.floor(), in.phase(), in.clearedPercent(),
				in.elapsedSeconds(), in.party(), in.localClass(), in.secretsFound(), in.secretsPercent(), in.crypts(), in.deaths(),
				in.puzzleCount(), in.puzzles(), 0, false, false, false, in.boss(), in.bossPhase(), in.score(), in.scoreRank())));
	}

	/** An Architect's First Draft resets a failed puzzle, so its points are still there to get. */
	@Test
	void aFailedPuzzleIsListedApart() {
		assertEquals(List.of(new MissingPoint(Kind.FAILED_PUZZLE, Optional.of("Tic Tac Toe"), 1, 10)),
				MissingPoint.of(state(F7, 90, 300, 50, 100.0, 5, 0, 2, List.of(SOLVED, FAILED))));
	}

	/** "???" is a puzzle nobody has found yet; one the tab only counts could be in any state, so it isn't listed. */
	@Test
	void aPuzzleNotFoundHasNoNameAndACountedOneIsLeftOut() {
		assertEquals(List.of(puzzle(null), puzzle(null)),
				MissingPoint.of(state(F7, 90, 300, 50, 100.0, 5, 0, 4, List.of(PENDING, SOLVED, PENDING))));
	}

	/** The Entrance gives 0.7 of every part: 20 points of secrets are 14, a puzzle 7, 5 crypts 4. */
	@Test
	void pointsOnTheEntranceAreWorthLess() {
		assertEquals(List.of(of(Kind.SECRETS, 3, 14), new MissingPoint(Kind.PUZZLE, Optional.of("Ice Fill"), 1, 7),
				of(Kind.CRYPTS, 5, 4)),
				MissingPoint.of(state(Floor.ENTRANCE, 90, 300, 3, 15.0, 0, 0, 1, List.of(ICE_FILL))));
	}

	@Test
	void moreThanEnoughIsNotMissing() {
		assertEquals(List.of(), MissingPoint.of(state(F5, 90, 300, 30, 80.0, 9, 0, 0, List.of())));
	}

	/** F5 gives all 40 points for 70%, 28 of 40; the 35 that S+ takes beside 5 crypts are 24.5 secrets. */
	@Test
	void secretsCountUpToWhatTheRunNeeds() {
		assertEquals(List.of(of(Kind.SECRETS, 11, 15)),
				MissingPoint.of(state(F5, 90, 300, 14, 35.0, 5, 0, 0, List.of())));
		assertEquals(List.of(), MissingPoint.of(state(F5, 90, 300, 25, 62.5, 5, 0, 0, List.of())));
	}

	/** S+ is gone with a failed puzzle; 15 points make it S beside 5 crypts. */
	@Test
	void secretsCountUpToSWhenThatIsAllThatIsLeft() {
		assertEquals(List.of(new MissingPoint(Kind.FAILED_PUZZLE, Optional.of("Tic Tac Toe"), 1, 10), of(Kind.SECRETS, 5, 5)),
				MissingPoint.of(state(F7, 90, 300, 10, 25.0, 5, 0, 1, List.of(FAILED))));
	}

	/** Found, percent and total are rounded apart from each other: neither "0 secrets" nor a secret worth nothing. */
	@Test
	void roundingMakesNoEmptyItem() {
		// 99.9%: a point short by the percentage, but 100 found of 100.1 is all of them.
		assertEquals(List.of(), MissingPoint.of(state(F7, 90, 300, 100, 99.9, 5, 0, 0, List.of())));
		// F1 needs 30%: 5.1 of 17 rounds up to 6, while 30.0% already gives all points.
		assertEquals(List.of(), MissingPoint.of(state(new Floor(false, 1), 90, 300, 5, 30.0, 5, 0, 0, List.of())));
	}
}
