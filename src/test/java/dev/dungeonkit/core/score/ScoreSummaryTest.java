package dev.dungeonkit.core.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ScoreSummaryTest {
	private static final Floor F7 = new Floor(false, 7);

	private static ScoreEstimate estimate(int total) {
		// Split anywhere; only the sum matters here.
		return new ScoreEstimate(OptionalInt.of(0), OptionalInt.of(0), OptionalInt.of(total), OptionalInt.of(0),
				OptionalInt.empty());
	}

	private static DungeonState end(OptionalInt score, Optional<String> rank) {
		return new DungeonState(true, true, Optional.of(F7), RunPhase.END, OptionalInt.empty(), OptionalInt.empty(),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(), score,
				rank);
	}

	private static ScoreSummary estimateOnly(int total) {
		return ScoreSummary.of(end(OptionalInt.empty(), Optional.empty()), estimate(total));
	}

	@Test
	void unknownEstimateWithoutHypixelScoreIsUnknown() {
		ScoreSummary s = ScoreSummary.of(end(OptionalInt.empty(), Optional.empty()), ScoreEstimate.UNKNOWN);
		assertEquals(ScoreSummary.UNKNOWN, s);
		assertTrue(s.nextThreshold().isEmpty());
		assertTrue(s.missing().isEmpty());
		assertFalse(s.sPlusReached());
	}

	@Test
	void hypixelsScoreWinsOverTheEstimate() {
		// Regression: the header showed Hypixel's 296 S while the target row still said "S+ Reached" from a
		// 305 estimate.
		ScoreSummary s = ScoreSummary.of(end(OptionalInt.of(296), Optional.of("S")), estimate(305));
		assertTrue(s.actual());
		assertEquals(296, s.total().getAsInt());
		assertEquals("S", s.rank().orElseThrow());
		assertFalse(s.sPlusReached());
		assertEquals(4, s.missing().getAsInt());
	}

	@Test
	void hypixelsScoreAloneIsEnoughAndMissingRankIsDerived() {
		ScoreSummary s = ScoreSummary.of(end(OptionalInt.of(301), Optional.empty()), ScoreEstimate.UNKNOWN);
		assertEquals("S+", s.rank().orElseThrow());
		assertTrue(s.sPlusReached());
		ScoreSummary blank = ScoreSummary.of(end(OptionalInt.of(240), Optional.of(" ")), ScoreEstimate.UNKNOWN);
		assertEquals("A", blank.rank().orElseThrow());
	}

	@Test
	void nextThresholdAtEveryBoundary() {
		assertEquals(ScoreTables.S, estimateOnly(0).nextThreshold().getAsInt());
		assertEquals(270, estimateOnly(0).missing().getAsInt());
		assertEquals(1, estimateOnly(269).missing().getAsInt());
		assertEquals(ScoreTables.S_PLUS, estimateOnly(270).nextThreshold().getAsInt());
		assertEquals(30, estimateOnly(270).missing().getAsInt());
		assertEquals(1, estimateOnly(299).missing().getAsInt());
		assertTrue(estimateOnly(300).nextThreshold().isEmpty());
		assertTrue(estimateOnly(300).sPlusReached());
		assertTrue(estimateOnly(317).missing().isEmpty());
		assertFalse(estimateOnly(300).actual());
		assertEquals("S", estimateOnly(270).rank().orElseThrow());
	}

	/** 290 with a failed puzzle: 299 is the most it can get. Hypixel's own score still says how far off it was. */
	@Test
	void sPlusOutOfReachIsNoTarget() {
		DungeonState s = ScoreEstimateTest.state(F7, 100, 300, 50, 100.0, 0, 0, 1, List.of(ScoreEstimateTest.FAILED));
		ScoreSummary summary = ScoreSummary.of(s, ScoreEstimate.of(s));
		assertEquals(OptionalInt.of(290), summary.total());
		assertEquals(OptionalInt.empty(), summary.nextThreshold());
		assertEquals(OptionalInt.empty(), summary.missing());
		assertEquals(OptionalInt.of(ScoreTables.S_PLUS), summary.outOfReach());
		assertEquals(OptionalInt.empty(), estimateOnly(290).outOfReach());
		assertEquals(OptionalInt.empty(), estimateOnly(300).outOfReach());
		DungeonState over = new DungeonState(true, true, Optional.of(F7), RunPhase.END, s.clearedPercent(), s.elapsedSeconds(),
				List.of(), Optional.empty(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(), s.puzzleCount(),
				s.puzzles(), 0, false, false, false, Optional.empty(), Optional.empty(), OptionalInt.of(290), Optional.of("S"));
		assertEquals(OptionalInt.of(10), ScoreSummary.of(over, ScoreEstimate.of(over)).missing());
	}

	/** A perfect Entrance is 214, so "65 to S" would ask for something nobody can do. */
	@Test
	void theEntranceHasNoTargetOutOfReach() {
		DungeonState s = ScoreEstimateTest.perfect(ScoreEstimateTest.E);
		ScoreSummary summary = ScoreSummary.of(s, ScoreEstimate.of(s));
		assertEquals(OptionalInt.of(214), summary.total());
		assertEquals(OptionalInt.empty(), summary.nextThreshold());
		assertEquals(OptionalInt.empty(), summary.missing());
		assertEquals(OptionalInt.empty(), summary.outOfReach());
	}
}
