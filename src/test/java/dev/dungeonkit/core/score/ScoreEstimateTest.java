package dev.dungeonkit.core.score;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** The formula is the one other dungeon mods use (see {@link ScoreTables}); no real score screen has confirmed it yet. */
class ScoreEstimateTest {
	static final Floor E = Floor.ENTRANCE, F1 = new Floor(false, 1), F5 = new Floor(false, 5), F7 = new Floor(false, 7), M4 = new Floor(true, 4);
	static final Puzzle SOLVED = new Puzzle("Quiz", Puzzle.State.SOLVED);
	static final Puzzle FAILED = new Puzzle("Tic Tac Toe", Puzzle.State.FAILED);
	static final Puzzle PENDING = new Puzzle("???", Puzzle.State.PENDING);

	/** In-dungeon state with the score inputs; {@code null} = unknown. */
	static DungeonState state(Floor floor, Integer cleared, Integer secs, Integer found, Double pct, Integer crypts,
			Integer deaths, Integer puzzleCount, List<Puzzle> puzzles) {
		return new DungeonState(true, true, Optional.ofNullable(floor), RunPhase.CLEARING, opt(cleared), opt(secs),
				List.of(), Optional.empty(), opt(found), pct == null ? OptionalDouble.empty() : OptionalDouble.of(pct),
				opt(crypts), opt(deaths), opt(puzzleCount), puzzles, 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	static OptionalInt opt(Integer v) {
		return v == null ? OptionalInt.empty() : OptionalInt.of(v);
	}

	/** A perfect F7 run: everything cleared, all secrets, 5 crypts, no deaths, puzzles solved, in time. */
	static DungeonState perfect(Floor floor) {
		return state(floor, 100, 300, 50, 100.0, 5, 0, 2, List.of(SOLVED, SOLVED));
	}

	@Test
	void perfectRunIsThreeHundredFive() {
		ScoreEstimate e = ScoreEstimate.of(perfect(F7));
		assertEquals(100, e.skill().getAsInt());
		assertEquals(100, e.explore().getAsInt());
		assertEquals(100, e.speed().getAsInt());
		assertEquals(5, e.bonus().getAsInt());
		assertEquals(305, e.total().getAsInt());
		assertEquals(0, e.missingFor(ScoreTables.S_PLUS).getAsInt());
	}

	@Test
	void outsideOrNullIsUnknownNotZero() {
		assertEquals(ScoreEstimate.UNKNOWN, ScoreEstimate.of(DungeonState.OUTSIDE));
		assertEquals(ScoreEstimate.UNKNOWN, ScoreEstimate.of(null));
		assertTrue(ScoreEstimate.UNKNOWN.total().isEmpty());
		assertTrue(ScoreEstimate.UNKNOWN.missingFor(ScoreTables.S).isEmpty());
	}

	@Test
	void noTabYetLeavesTabPartsUnknown() {
		// Sidebar known (floor, cleared, time), tab not read yet.
		ScoreEstimate e = ScoreEstimate.of(state(F7, 20, 60, null, null, null, null, null, List.of()));
		assertTrue(e.skill().isEmpty());
		assertTrue(e.explore().isEmpty());
		assertEquals(100, e.speed().getAsInt());
		assertTrue(e.bonus().isEmpty());
		assertTrue(e.total().isEmpty());
	}

	@Test
	void unknownFloorLeavesExploreAndSpeedUnknown() {
		ScoreEstimate e = ScoreEstimate.of(state(null, 50, 60, 10, 30.0, 2, 0, 0, List.of()));
		assertTrue(e.explore().isEmpty());
		assertTrue(e.speed().isEmpty());
		assertEquals(60, e.skill().getAsInt());
	}

	@Test
	void skillFromRoomsPuzzlesAndDeaths() {
		// 20 + floor(80 × 0.57) = 20 + 45 = 65; one failed and one pending puzzle −20; 3 deaths −5.
		assertEquals(40, ScoreEstimate.skill(0.57, OptionalInt.of(3), List.of(SOLVED, FAILED, PENDING),
				OptionalInt.of(3)).getAsInt());
	}

	@Test
	void theFirstDeathCostsOnePoint() {
		for (int[] c : new int[][] {{0, 100}, {1, 99}, {2, 97}, {3, 95}}) {
			assertEquals(c[1], ScoreEstimate.skill(1.0, OptionalInt.of(0), List.of(),
					OptionalInt.of(c[0])).getAsInt(), c[0] + " deaths");
		}
	}

	@Test
	void skillNeverBelowItsBase() {
		assertEquals(20, ScoreEstimate.skill(0.0, OptionalInt.of(4), List.of(), OptionalInt.of(20))
				.getAsInt());
	}

	@Test
	void puzzlesCountedButNotListedAreUnfinished() {
		// The tab says 3 puzzles but only one line has arrived: the other two still cost 10 each.
		assertEquals(80, ScoreEstimate.skill(1.0, OptionalInt.of(3), List.of(SOLVED),
				OptionalInt.of(0)).getAsInt());
	}

	@Test
	void puzzleLinesWithoutACountStillCount() {
		assertEquals(90, ScoreEstimate.skill(1.0, OptionalInt.empty(), List.of(SOLVED, FAILED),
				OptionalInt.of(0)).getAsInt());
	}

	@Test
	void noPuzzleInfoAtAllIsUnknown() {
		assertTrue(ScoreEstimate.skill(1.0, OptionalInt.empty(), List.of(), OptionalInt.of(0))
				.isEmpty());
	}

	@Test
	void zeroPuzzleFloorHasNoPenalty() {
		assertEquals(100, ScoreEstimate.skill(1.0, OptionalInt.of(0), List.of(), OptionalInt.of(0))
				.getAsInt());
	}

	@Test
	void exploreUsesTheFloorsSecretRequirement() {
		// F5 needs 70%: 35% found is half the secret part.
		assertEquals(60 + 20, ScoreEstimate.explore(F5, 1.0, 35.0).getAsInt());
		// F1 needs 30%: 30% is the full 40. So does the Entrance, where every part gives 0.7 of that.
		assertEquals(30 + 40, ScoreEstimate.explore(F1, 0.5, 30.0).getAsInt());
		assertEquals(21 + 28, ScoreEstimate.explore(E, 0.5, 30.0).getAsInt());
		// Master needs 100%.
		assertEquals(60 + 36, ScoreEstimate.explore(M4, 1.0, 90.0).getAsInt());
	}

	@Test
	void exploreCapsSecretsAtTheRequirement() {
		assertEquals(100, ScoreEstimate.explore(F5, 1.0, 100.0).getAsInt());
	}

	@Test
	void zeroSecretsFoundIsKnownZeroPart() {
		ScoreEstimate e = ScoreEstimate.of(state(F7, 0, 10, 0, 0.0, 0, 0, 3, List.of()));
		assertEquals(0, e.explore().getAsInt());
		assertTrue(e.secretsNeeded().isEmpty(), "total secrets can't be known from 0 found");
	}

	@Test
	void negativeSecretsPercentDoesNotEatTheRoomsPart() {
		// Regression: a junk negative percentage made the secret part negative and lowered Explore below
		// what the cleared rooms alone give.
		assertEquals(60, ScoreEstimate.explore(F7, 1.0, -5.0).getAsInt());
	}

	@Test
	void exactlyTheRequirementGivesTheFullSecretPart() {
		// Float edges: 85 / 100 / 0.85 and 30 / 100 / 0.3 must not round down to 39.
		Floor f6 = new Floor(false, 6);
		assertEquals(40, ScoreEstimate.explore(f6, 0.0, 85.0).getAsInt());
		assertEquals(40, ScoreEstimate.explore(F1, 0.0, 30.0).getAsInt());
		assertEquals(40, ScoreEstimate.explore(new Floor(false, 3), 0.0, 50.0).getAsInt());
		assertEquals(39, ScoreEstimate.explore(f6, 0.0, 84.9).getAsInt(), "just short rounds down");
	}

	@Test
	void freshRunWithOpenPuzzlesIsLowButKnown() {
		// 0% cleared, three puzzles not done yet: skill 20 − 30 stays at the base 20, explore 0, speed full, no crypts.
		ScoreEstimate e = ScoreEstimate.of(state(F7, 0, 5, 0, 0.0, 0, 0, 3, List.of()));
		assertEquals(20, e.skill().getAsInt());
		assertEquals(120, e.total().getAsInt());
		assertEquals(ScoreTables.S - 120, e.missingFor(ScoreTables.S).getAsInt());
	}

	@Test
	void deathsBeforeTheFirstSecretStillCount() {
		ScoreEstimate e = ScoreEstimate.of(state(F5, 20, 60, 0, 0.0, 0, 2, 0, List.of()));
		assertEquals(20 + 16 - 3, e.skill().getAsInt());
		assertTrue(e.secretsNeeded().isEmpty());
	}

	@Test
	void masterModeNeedsEverySecret() {
		// 45 found = 90% → 50 total; Master needs all 50.
		assertEquals(50, ScoreEstimate.secretsNeeded(M4, OptionalInt.of(45), 90.0).getAsInt());
	}

	/** The state with its rooms: {@code done} completed, in {@code phase}, the blood room counted by the sidebar or not. */
	static DungeonState rooms(DungeonState s, RunPhase phase, int done, boolean bloodCounted) {
		return new DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), phase, s.clearedPercent(), s.elapsedSeconds(),
				s.party(), s.localClass(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(), s.puzzleCount(),
				s.puzzles(), 0, false, bloodCounted, bloodCounted, s.boss(), s.bossPhase(), s.score(), s.scoreRank(),
				OptionalInt.of(done), bloodCounted, s.won());
	}

	private static int[] roomParts(Floor floor, int cleared, RunPhase phase, int done, boolean bloodCounted) {
		ScoreEstimate e = ScoreEstimate.of(rooms(state(floor, cleared, 300, 0, 0.0, 0, 0, 0, List.of()), phase, done,
				bloodCounted));
		return new int[] {e.skill().getAsInt() - 20, e.explore().getAsInt()};
	}

	/** Nobody can clear the blood and the boss room early, so both count as done until the sidebar can have them. */
	@Test
	void bloodAndBossRoomCountBeforeTheyAreDone() {
		// 20 rooms done are 63%: floor(20 / 0.63 + 0.4) = 32 rooms in all.
		assertArrayEquals(new int[] {55, 41}, roomParts(F7, 63, RunPhase.CLEARING, 20, false), "22 of 32");
		assertArrayEquals(new int[] {52, 39}, roomParts(F7, 63, RunPhase.CLEARING, 20, true), "21 of 32");
		assertArrayEquals(new int[] {50, 37}, roomParts(F7, 63, RunPhase.BOSS, 20, true), "20 of 32");
		assertArrayEquals(new int[] {50, 37}, roomParts(F7, 63, RunPhase.END, 20, true), "20 of 32");
	}

	@Test
	void everyRoomButTheBossRoomIsFullMarks() {
		// 31 of 32 is 97%.
		assertArrayEquals(new int[] {80, 60}, roomParts(F7, 97, RunPhase.CLEARING, 31, true));
		assertArrayEquals(new int[] {80, 60}, roomParts(F7, 100, RunPhase.CLEARING, 32, false), "never more than all");
	}

	/** Without a first room there is no telling how many there are, and without the tab's count neither. */
	@Test
	void roomsThatCannotBeCountedGiveThePlainPercentage() {
		assertArrayEquals(new int[] {0, 0}, roomParts(F7, 0, RunPhase.CLEARING, 0, false));
		assertArrayEquals(new int[] {0, 0}, roomParts(F7, 0, RunPhase.CLEARING, 1, false));
		assertArrayEquals(new int[] {2, 1}, roomParts(F7, 3, RunPhase.CLEARING, 0, false));
		ScoreEstimate e = ScoreEstimate.of(state(F7, 63, 300, 0, 0.0, 0, 0, 0, List.of()));
		assertEquals(70, e.skill().getAsInt());
		assertEquals(37, e.explore().getAsInt());
	}

	/** Every part is worth 0.7 there, rounded on its own. The blood room is the last one: there is no boss room. */
	@Test
	void theEntranceGivesSeventyPercent() {
		ScoreEstimate e = ScoreEstimate.of(state(E, 100, 200, 10, 100.0, 5, 0, 0, List.of()));
		assertEquals(70, e.skill().getAsInt());
		assertEquals(70, e.explore().getAsInt());
		assertEquals(70, e.speed().getAsInt());
		assertEquals(4, e.bonus().getAsInt(), "3.5");
		assertEquals(214, e.total().getAsInt());
		// 10 rooms done are 50% of 20, the blood room makes it 11: (20 + 44) × 0.7 = 44.8 and 33 × 0.7 = 23.1.
		ScoreEstimate half = ScoreEstimate.of(rooms(state(E, 50, 200, 0, 0.0, 0, 0, 0, List.of()), RunPhase.CLEARING, 10,
				false));
		assertEquals(45, half.skill().getAsInt());
		assertEquals(23, half.explore().getAsInt());
		// Secrets and rooms are rounded apart: 15 × 0.7 is 10.5 twice, so 22 and not 21.
		assertEquals(22, ScoreEstimate.of(state(E, 25, 200, 2, 11.25, 0, 0, 0, List.of())).explore().getAsInt());
	}

	@Test
	void secretsNeededFromFoundAndPercent() {
		// 12 found = 40% → 30 total; F5 needs 70% → 21.
		assertEquals(21, ScoreEstimate.secretsNeeded(F5, OptionalInt.of(12), 40.0).getAsInt());
		// Rounded percentages: 7 found shown as 18.4% → 38 total; F7 needs all 38.
		assertEquals(38, ScoreEstimate.secretsNeeded(F7, OptionalInt.of(7), 18.4).getAsInt());
		// Entrance: 30% of 20 = 6.
		assertEquals(6, ScoreEstimate.secretsNeeded(E, OptionalInt.of(5), 25.0).getAsInt());
	}

	@Test
	void speedFullUntilTheLimitThenFalls() {
		assertEquals(100, ScoreTables.speed(600, 600));
		assertEquals(99, ScoreTables.speed(601, 600));
		assertEquals(90, ScoreTables.speed(720, 600)); // +20%
		assertEquals(84, ScoreTables.speed(840, 600)); // +40%: 10 + 20/3.5 = 15.7 lost
		assertEquals(81, ScoreTables.speed(900, 600)); // +50%: and 10/4 = 18.2
		assertEquals(79, ScoreTables.speed(960, 600)); // +60%: and 10/5 = 20.2
		assertEquals(73, ScoreTables.speed(1200, 600)); // +100%: and 40/6 = 26.9
		assertEquals(56, ScoreTables.speed(1800, 600)); // +200%: and 140/6 = 43.5
		assertEquals(0, ScoreTables.speed(100_000, 600));
		int last = 101;
		for (int t = 0; t < 6000; t += 7) {
			int v = ScoreTables.speed(t, 600);
			assertTrue(v <= last, "speed never rises with time");
			last = v;
		}
	}

	@Test
	void timeLimitsPerFloor() {
		assertEquals(600, ScoreTables.timeLimitSeconds(E));
		assertEquals(840, ScoreTables.timeLimitSeconds(F7));
		assertEquals(480, ScoreTables.timeLimitSeconds(M4));
		assertEquals(840, ScoreTables.timeLimitSeconds(new Floor(true, 7)));
	}

	@Test
	void bonusCapsCryptsAtFive() {
		assertEquals(0, ScoreEstimate.bonus(OptionalInt.of(0), false).getAsInt());
		assertEquals(3, ScoreEstimate.bonus(OptionalInt.of(3), false).getAsInt());
		assertEquals(5, ScoreEstimate.bonus(OptionalInt.of(14), false).getAsInt());
	}

	@Test
	void aKilledMimicAddsTwoBesideTheCrypts() {
		assertEquals(2, ScoreEstimate.bonus(OptionalInt.of(0), true).getAsInt());
		assertEquals(7, ScoreEstimate.bonus(OptionalInt.of(14), true).getAsInt(), "the cap is the crypts' alone");
		assertTrue(ScoreEstimate.bonus(OptionalInt.empty(), true).isEmpty(), "crypts unknown: the tab list isn't read yet");
		ScoreEstimate e = ScoreEstimate.of(perfect(F7).withMimicKilled());
		assertEquals(7, e.bonus().getAsInt());
		assertEquals(307, e.total().getAsInt());
	}

	@Test
	void clearedOverHundredIsClamped() {
		assertArrayEquals(new int[] {80, 60}, roomParts(F7, 130, RunPhase.CLEARING, 0, false));
	}

	@Test
	void tiers() {
		assertEquals("S+", ScoreTables.tier(300));
		assertEquals("S", ScoreTables.tier(299));
		assertEquals("S", ScoreTables.tier(270));
		assertEquals("A", ScoreTables.tier(269));
		assertEquals("A", ScoreTables.tier(230));
		assertEquals("B", ScoreTables.tier(160));
		assertEquals("C", ScoreTables.tier(100));
		assertEquals("D", ScoreTables.tier(99));
	}

	@Test
	void missingPointsForThresholds() {
		ScoreEstimate e = new ScoreEstimate(OptionalInt.of(80), OptionalInt.of(85), OptionalInt.of(100),
				OptionalInt.of(3), OptionalInt.empty());
		assertEquals(268, e.total().getAsInt());
		assertEquals(2, e.missingFor(ScoreTables.S).getAsInt());
		assertEquals(32, e.missingFor(ScoreTables.S_PLUS).getAsInt());
	}
}
