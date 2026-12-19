package dev.dungeonkit.core.score;

import static dev.dungeonkit.core.score.ScoreEstimateTest.E;
import static dev.dungeonkit.core.score.ScoreEstimateTest.F1;
import static dev.dungeonkit.core.score.ScoreEstimateTest.F5;
import static dev.dungeonkit.core.score.ScoreEstimateTest.F7;
import static dev.dungeonkit.core.score.ScoreEstimateTest.FAILED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.M4;
import static dev.dungeonkit.core.score.ScoreEstimateTest.PENDING;
import static dev.dungeonkit.core.score.ScoreEstimateTest.SOLVED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class RunGoalTest {
	private static final int S_PLUS = ScoreTables.S_PLUS, S = ScoreTables.S, NONE = RunGoal.NONE;
	private static final Floor F6 = new Floor(false, 6);

	/** 9 of 45 secrets found, half the rooms done, in time. */
	private static RunGoal f7(Integer crypts, Integer deaths, Puzzle... puzzles) {
		return RunGoal.of(state(F7, 50, 300, 9, 20.0, crypts, deaths, puzzles.length, List.of(puzzles)));
	}

	private static RunGoal goal(int threshold, int secrets) {
		return new RunGoal(threshold, OptionalInt.of(secrets));
	}

	private static RunGoal late(Floor floor, int seconds, int crypts) {
		return RunGoal.of(state(floor, 50, seconds, 9, 20.0, crypts, 0, 0, List.of()));
	}

	@Test
	void cryptsLowerTheNumberAndDeathsRaiseIt() {
		assertEquals(goal(S_PLUS, 45), f7(0, 0));
		assertEquals(goal(S_PLUS, 40), f7(5, 0));
		assertEquals(goal(S_PLUS, 40), f7(9, 0), "only five crypts count");
		assertEquals(goal(S_PLUS, 41), f7(5, 1), "36 points are 40.5 secrets");
		assertEquals(goal(S_PLUS, 43), f7(5, 2));
	}

	@Test
	void roomsAndOpenPuzzlesCountAsDone() {
		assertEquals(goal(S_PLUS, 40), f7(5, 0, SOLVED, PENDING, PENDING));
		assertEquals(goal(S_PLUS, 40), RunGoal.of(state(F7, 50, 300, 9, 20.0, 5, 0, 4, List.of(SOLVED))), "one only counted");
	}

	/** 299 at most: 60 + 90 + 100 + 40, 5 crypts, Mimic, Prince and bat. */
	@Test
	void oneFailedPuzzleLeavesS() {
		assertEquals(goal(S, 23), f7(0, 0, FAILED), "20 points");
		assertEquals(goal(S, 17), f7(5, 0, FAILED), "15 points");
	}

	/** Nothing is remembered: a reset puzzle or a death the tab takes back counts at once. */
	@Test
	void sPlusComesBack() {
		assertEquals(S, f7(5, 0, FAILED).threshold());
		assertEquals(goal(S_PLUS, 40), f7(5, 0, PENDING));
		assertEquals(S, f7(5, 6).threshold());
		assertEquals(goal(S_PLUS, 45), f7(5, 3));
	}

	/** Four points short with all secrets: Mimic, Prince and bat still give them, and the target is every secret. */
	@Test
	void betweenTheTwoItIsEverySecret() {
		// 5 deaths cost 9, so the best without Mimic, Prince and bat is 296.
		assertEquals(goal(S_PLUS, 45), f7(5, 5));
		// 11 points for 6 deaths: 294 + 4.
		assertEquals(S, f7(5, 6).threshold());
		// Crypts still to come count the same: 291 + 5 + 4.
		assertEquals(goal(S_PLUS, 45), f7(0, 5));
	}

	/** With 5 crypts and a speed of 91 a run has 296: Prince and bat make it 298, the Mimic 300. */
	@Test
	void theMimicIsOnFloorsSixAndSevenOnly() {
		// F5's limit is 600 s and F6's 720 s: 2% over costs a point, so 9 points are 18% of it.
		int f5 = 600 + 108, f6 = 720 + 129;
		assertEquals(91, ScoreTables.speed(f5, 600));
		assertEquals(91, ScoreTables.speed(f6, 720));
		assertEquals(S, late(F5, f5, 5).threshold(), "298 at most");
		assertEquals(S_PLUS, late(F6, f6, 5).threshold(), "300 at most");
		assertEquals(S_PLUS, late(F5, 600 + 84, 5).threshold(), "300 at most");
		assertEquals(S, late(M4, 480 + 86, 5).threshold(), "not in all of Master Mode");
		assertEquals(S_PLUS, late(new Floor(true, 6), 600 + 108, 5).threshold());
	}

	/** Enough failed puzzles and not even S is left: the number is the floor's full share again. */
	@Test
	void sCanBeOutOfReachToo() {
		assertEquals(goal(S, 45), f7(5, 5, FAILED, FAILED, FAILED), "60 + 61 + 100 + 40 + 5 is 266, and four more");
		assertEquals(goal(NONE, 45), f7(5, 6, FAILED, FAILED, FAILED), "264");
	}

	@Test
	void unknownPartsAreNotLost() {
		assertEquals(goal(S_PLUS, 45), RunGoal.of(state(F7, null, null, 9, 20.0, null, null, null, List.of())),
				"no crypt is counted before it is seen");
		assertEquals(new RunGoal(S_PLUS, OptionalInt.empty()), RunGoal.of(state(F7, 50, 300, 0, 0.0, 5, 0, 0, List.of())));
		assertEquals(new RunGoal(S_PLUS, OptionalInt.empty()), RunGoal.of(state(F7, 50, 300, 9, null, 5, 0, 0, List.of())));
		assertEquals(new RunGoal(S_PLUS, OptionalInt.empty()), RunGoal.of(state(null, 50, 300, 9, 20.0, 5, 0, 0, List.of())));
	}

	@Test
	void nothingOutsideADungeon() {
		RunGoal none = new RunGoal(NONE, OptionalInt.empty());
		assertEquals(none, RunGoal.of(null));
		assertEquals(none, RunGoal.of(DungeonState.OUTSIDE));
	}

	/** A perfect Entrance is 214. 30% of 20 secrets are 6. */
	@Test
	void theEntranceKeepsItsFullShare() {
		assertEquals(goal(NONE, 6), RunGoal.of(state(E, 50, 300, 5, 25.0, 5, 0, 0, List.of())));
	}

	/** 30.0% on F1 gives every point although 5 of 17 are 29.4%: the tab's percentage is what the score goes by. */
	@Test
	void thoseFoundAreEnoughWhenTheirPercentageIs() {
		assertEquals(goal(S_PLUS, 5), RunGoal.of(state(F1, 50, 300, 5, 30.0, 0, 0, 0, List.of())));
		assertEquals(goal(S_PLUS, 6), RunGoal.of(state(F1, 50, 300, 4, 23.5, 0, 0, 0, List.of())));
		assertEquals(goal(S_PLUS, 6), RunGoal.of(state(F1, 50, 300, 7, 41.2, 0, 0, 0, List.of())), "more are more");
	}

	/**
	 * Every count of secrets on every floor against the estimate itself, with all else done: the number gives the goal's
	 * points and one secret less doesn't.
	 */
	@Test
	void theEstimateAgreesOnEveryCount() {
		int checked = 0;
		for (int number = 1; number <= 7; number++) {
			for (boolean master : new boolean[] {false, true}) {
				Floor floor = new Floor(master, number);
				for (int total = 10; total <= 99; total++) {
					for (int crypts = 0; crypts <= 5; crypts += 5) {
						for (int deaths = 0; deaths <= 2; deaths++) {
							for (List<Puzzle> puzzles : List.of(List.of(SOLVED), List.of(FAILED))) {
								checked += compare(floor, total, crypts, deaths, puzzles);
							}
						}
					}
				}
			}
		}
		assertTrue(checked > 5_000, "enough cases where secrets decide: " + checked);
	}

	private static int compare(Floor floor, int total, int crypts, int deaths, List<Puzzle> puzzles) {
		RunGoal goal = RunGoal.of(at(floor, total, total, crypts, deaths, puzzles));
		String what = floor + ", " + total + " secrets, " + crypts + " crypts, " + deaths + " deaths, " + puzzles;
		int smallest = -1;
		for (int n = 0; n <= total && smallest < 0; n++) {
			if (score(floor, n, total, crypts, deaths, puzzles) >= goal.threshold()) smallest = n;
		}
		if (smallest < 0) {
			assertEquals(ScoreEstimate.secretsNeeded(at(floor, total, total, crypts, deaths, puzzles)), goal.secrets(), what);
			return 0;
		}
		assertEquals(smallest, goal.secrets().getAsInt(), what);
		return 1;
	}

	private static int score(Floor floor, int found, int total, int crypts, int deaths, List<Puzzle> puzzles) {
		return ScoreEstimate.of(at(floor, found, total, crypts, deaths, puzzles)).total().getAsInt();
	}

	private static DungeonState at(Floor floor, int found, int total, int crypts, int deaths, List<Puzzle> puzzles) {
		return state(floor, 100, 300, found, found * 100.0 / total, crypts, deaths, puzzles.size(), puzzles);
	}

	/** The Mimic's 2 points are counted once called, so fewer secrets are needed for the same rank; it is no longer ahead. */
	@Test
	void aKilledMimicLowersTheNumber() {
		DungeonState alive = state(F7, 50, 300, 9, 20.0, 5, 1, 0, List.of());
		assertEquals(goal(S_PLUS, 41), RunGoal.of(alive));
		assertEquals(goal(S_PLUS, 39), RunGoal.of(alive.withMimicKilled()), "34 points are 38.25 secrets");
		// 5 deaths: 296 without Mimic, Prince and bat. With the Mimic in, Prince and bat are the only bonus ahead.
		DungeonState five = state(F7, 50, 300, 9, 20.0, 5, 5, 0, List.of());
		assertEquals(goal(S_PLUS, 45), RunGoal.of(five));
		assertEquals(goal(S_PLUS, 45), RunGoal.of(five.withMimicKilled()), "298 counted, 2 ahead");
		// 6 deaths: 294 + 4 is short; counted, the Mimic changes nothing about that.
		DungeonState six = state(F7, 50, 300, 9, 20.0, 5, 6, 0, List.of());
		assertEquals(S, RunGoal.of(six).threshold());
		assertEquals(S, RunGoal.of(six.withMimicKilled()).threshold());
	}
}
