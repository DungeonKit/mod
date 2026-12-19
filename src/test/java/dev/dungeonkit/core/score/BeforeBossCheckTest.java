package dev.dungeonkit.core.score;

import static dev.dungeonkit.core.score.ScoreEstimateTest.F5;
import static dev.dungeonkit.core.score.ScoreEstimateTest.F7;
import static dev.dungeonkit.core.score.ScoreEstimateTest.FAILED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.PENDING;
import static dev.dungeonkit.core.score.ScoreEstimateTest.SOLVED;
import static dev.dungeonkit.core.score.ScoreEstimateTest.state;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.score.MissingPoint.Kind;
import dev.dungeonkit.core.splits.SplitStates;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BeforeBossCheckTest {
	private static final ChatEvent CLEARED = new ChatEvent.BloodCleared();
	private static final Puzzle ICE_FILL = new Puzzle("Ice Fill", Puzzle.State.PENDING);
	/** 33 of 40 secrets, and S+ takes 37 beside the 3 crypts; Ice Fill and 2 crypts are missing. */
	private static final DungeonState OPEN = state(F7, 90, 300, 33, 82.5, 3, 0, 2, List.of(SOLVED, ICE_FILL));
	private static final Optional<String> OPEN_TEXT = Optional.of("Ice Fill, 4 secrets, 2 crypts");

	private final Set<Kind> on = EnumSet.allOf(Kind.class);
	private final BeforeBossCheck check = new BeforeBossCheck(on::contains);

	private Optional<String> cleared(DungeonState s) {
		check.onState(s);
		return check.onChat(CLEARED, s);
	}

	private static DungeonState puzzles(Puzzle... puzzles) {
		return state(F7, 90, 300, 50, 100.0, 5, 0, puzzles.length, List.of(puzzles));
	}

	@Test
	void listsWhatIsOpenMostPointsFirst() {
		assertEquals(OPEN_TEXT, cleared(OPEN));
	}

	@Test
	void oneOfEachIsSingular() {
		assertEquals(Optional.of("1 puzzle, 1 secret, 1 crypt"),
				cleared(state(F7, 90, 300, 35, 87.5, 4, 0, 1, List.of(PENDING))));
	}

	/** One item a kind, so there are never more than three and no kind pushes another out. */
	@Test
	void severalPuzzlesAreCountedTogether() {
		assertEquals(Optional.of("2 puzzles"), cleared(puzzles(ICE_FILL, PENDING, SOLVED)));
	}

	/** Two puzzles are 20 points, more than the 12 the secrets still have to give, which are more than one puzzle's 10. */
	@Test
	void puzzlesCountTogetherForTheOrderToo() {
		assertEquals(Optional.of("2 puzzles, 12 secrets"),
				cleared(state(F7, 90, 300, 23, 57.5, 5, 0, 2, List.of(ICE_FILL, PENDING))));
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.of("12 secrets, Ice Fill"),
				cleared(state(F7, 90, 300, 23, 57.5, 5, 0, 1, List.of(ICE_FILL))));
	}

	@Test
	void nothingMissingSaysNothing() {
		// Below S+ because rooms are left, but nothing of the three kinds is.
		assertEquals(Optional.empty(), cleared(puzzles(SOLVED)));
	}

	@Test
	void quietOnceTheEstimateIsSPlus() {
		// 100 + 100 + 100 and no crypt is 300: crypts change nothing any more.
		assertEquals(Optional.empty(), cleared(state(F7, 100, 300, 50, 100.0, 0, 0, 0, List.of())));
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.of("5 crypts"), cleared(state(F7, 100, 300, 50, 100.0, 0, 1, 0, List.of())), "299 is not");
	}

	/**
	 * At the Watcher's last line the sidebar has neither his room nor the boss room. 30 of 32 is 94%: with every other
	 * room done the run is S+ without the crypts, with one room left it isn't.
	 */
	@Test
	void roomsStillToComeDoNotSpoilSPlus() {
		DungeonState s = state(F7, 94, 300, 50, 100.0, 0, 0, 0, List.of());
		assertEquals(Optional.empty(), cleared(ScoreEstimateTest.rooms(s, RunPhase.CLEARING, 30, false)));
		check.onState(DungeonState.OUTSIDE);
		DungeonState oneLeft = state(F7, 91, 300, 50, 100.0, 0, 0, 0, List.of());
		assertEquals(Optional.of("5 crypts"), cleared(ScoreEstimateTest.rooms(oneLeft, RunPhase.CLEARING, 29, false)));
	}

	/** One failed puzzle: 299 at most, so the list is for S. */
	@Test
	void listsWhatSTakesWhenSPlusIsOutOfReach() {
		// 60% of the rooms: 20 + 48 - 20 + 36 + 10 + 100 = 194.
		assertEquals(Optional.of("Ice Fill, Tic Tac Toe failed, 10 secrets"),
				cleared(state(F7, 60, 300, 10, 25.0, 0, 0, 2, List.of(FAILED, ICE_FILL))));
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.empty(), cleared(state(F7, 100, 300, 20, 50.0, 0, 0, 1, List.of(FAILED))), "270 is S");
	}

	@Test
	void quietWhenNotEvenSIsLeft() {
		assertEquals(Optional.empty(), cleared(state(F7, 90, 300, 10, 25.0, 0, 6, 4, List.of(FAILED, FAILED, FAILED, ICE_FILL))));
	}

	/** A failed puzzle can be reset with an Architect's First Draft: "Quiz failed", and with more kinds only the three worth most. */
	@Test
	void aFailedPuzzleIsListedAndThreeAtMost() {
		Puzzle quiz = new Puzzle("Quiz", Puzzle.State.FAILED);
		assertEquals(Optional.of("Quiz failed"), cleared(state(F7, 60, 300, 50, 100.0, 5, 0, 2, List.of(SOLVED, quiz))));
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.of("2 failed puzzles"), cleared(state(F7, 60, 300, 50, 100.0, 5, 0, 2, List.of(quiz, FAILED))));
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.of("Ice Fill, Quiz failed, 10 secrets"),
				cleared(state(F7, 60, 300, 10, 25.0, 0, 0, 2, List.of(quiz, ICE_FILL))));
		on.remove(Kind.FAILED_PUZZLE);
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.of("Ice Fill, 10 secrets, 5 crypts"),
				cleared(state(F7, 60, 300, 10, 25.0, 0, 0, 2, List.of(quiz, ICE_FILL))));
	}

	@Test
	void aKindTurnedOffIsLeftOut() {
		on.remove(Kind.PUZZLE);
		assertEquals(Optional.of("4 secrets, 2 crypts"), cleared(OPEN));
		on.clear();
		check.onState(DungeonState.OUTSIDE);
		assertEquals(Optional.empty(), cleared(OPEN));
	}

	@Test
	void onlyTheWatchersLastLineCounts() {
		check.onState(OPEN);
		assertEquals(Optional.empty(), check.onChat(new ChatEvent.BloodOpened(), OPEN));
		assertEquals(OPEN_TEXT, check.onChat(CLEARED, OPEN), "and the other line didn't use it up");
	}

	@Test
	void oncePerRun() {
		assertEquals(OPEN_TEXT, cleared(OPEN));
		assertEquals(Optional.empty(), cleared(OPEN));
		check.onState(null);
		assertEquals(OPEN_TEXT, cleared(OPEN), "left and came back");
		assertEquals(Optional.of("4 crypts"), cleared(state(F5, 90, 300, 50, 100.0, 1, 0, 0, List.of())), "another floor");
		check.onState(SplitStates.at(F5, RunPhase.LOBBY, null, false, false));
		assertEquals(Optional.of("4 crypts"), cleared(state(F5, 90, 300, 50, 100.0, 1, 0, 0, List.of())), "requeued");
	}

	/** Turning it on later doesn't bring the moment back when the line comes twice. */
	@Test
	void aRunItWasOffInIsOver() {
		on.clear();
		assertEquals(Optional.empty(), cleared(OPEN));
		on.addAll(EnumSet.allOf(Kind.class));
		assertEquals(Optional.empty(), cleared(OPEN));
	}

	@Test
	void onlyWhileClearing() {
		DungeonState boss = SplitStates.at(F7, RunPhase.BOSS, 300, true, true);
		for (DungeonState s : List.of(DungeonState.OUTSIDE, withCrypts(boss))) {
			assertEquals(Optional.empty(), cleared(s));
		}
		assertEquals(Optional.empty(), check.onChat(CLEARED, null));
	}

	private static DungeonState withCrypts(DungeonState s) {
		return new DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(), s.elapsedSeconds(),
				s.party(), s.localClass(), s.secretsFound(), s.secretsPercent(), OptionalInt.of(0), s.deaths(),
				s.puzzleCount(), s.puzzles(), 0, false, true, true, s.boss(), s.bossPhase(), s.score(), s.scoreRank());
	}

	/** The Watcher is the Entrance's boss: after him there is nothing left to do it in. */
	@Test
	void quietOnTheEntrance() {
		assertEquals(Optional.empty(), cleared(state(Floor.ENTRANCE, 90, 300, 50, 100.0, 1, 0, 0, List.of())));
	}
}
