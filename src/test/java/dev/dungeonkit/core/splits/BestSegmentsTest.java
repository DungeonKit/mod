package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.dungeonkit.core.model.Floor;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The best time of each segment (split to split) and their sum, the run that was possible. */
class BestSegmentsTest {
	private static final Split[] EVERY_FLOOR = {Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.END};

	private final SplitBests bests = new SplitBests();

	/** Blood opened, blood cleared, boss, end; -1 for unknown. */
	private static SplitTimes times(long... ms) {
		SplitTimes t = SplitTimes.NONE;
		for (int i = 0; i < ms.length; i++) t = t.with(EVERY_FLOOR[i], ms[i]);
		return t;
	}

	private SplitTimes segments(Floor floor) {
		return bests.saved(floor).segments();
	}

	private static SplitBests read(String json) {
		return SplitBests.fromJson(JsonParser.parseString(json));
	}

	@Test
	void aFirstRunSetsEverySegmentAndIsAllThatIsPossible() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		assertEquals(times(61_000, 89_000, 62_000, 188_000), segments(M3));
		assertEquals(400_000, bests.possible(M3));
	}

	@Test
	void theBestSegmentsOfTwoRunsAddUp() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		bests.record(M3, times(70_000, 140_000, 230_000, 410_000));
		assertEquals(times(61_000, 70_000, 62_000, 180_000), segments(M3));
		assertEquals(373_000, bests.possible(M3));
	}

	/** Best splits 61 and 130 come from different runs: nobody ever took 69 s from one to the other. */
	@Test
	void theDifferenceOfTwoBestSplitsIsNoSegment() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		bests.record(M3, times(50_000, 149_000, 211_000, 399_000));
		assertEquals(89_000, segments(M3).get(Split.BLOOD_CLEARED));
	}

	@Test
	void aMissedSplitGivesNoSegmentOnEitherSide() {
		bests.record(M3, times(61_000, -1, 212_000, 400_000));
		assertEquals(times(61_000, -1, -1, 188_000), segments(M3));
		assertEquals(SplitTimes.UNKNOWN, bests.possible(M3));
	}

	@Test
	void splitsOutOfOrderOrAtOneMomentGiveNoSegment() {
		bests.record(M3, times(61_000, 220_000, 212_000, 400_000));
		assertFalse(segments(M3).known(Split.BOSS), "boss before blood cleared");
		bests.record(F7, times(61_250, 150_310, 150_340, 400_100));
		assertFalse(segments(F7).known(Split.BOSS), "no time between them");
	}

	@Test
	void floorSevenNeedsItsPhases() {
		SplitTimes run = times(61_000, 150_000, 212_000, 400_000);
		bests.record(F7, run);
		assertEquals(SplitTimes.UNKNOWN, bests.possible(F7));
		bests.record(F7, run.with(Split.STORM, 250_000).with(Split.GOLDOR, 290_000).with(Split.NECRON, 350_000));
		assertEquals(400_000, bests.possible(F7));
	}

	@Test
	void theEntranceHasNoBossSegment() {
		bests.record(Floor.ENTRANCE, SplitTimes.NONE.with(Split.BLOOD_OPEN, 40_000).with(Split.BLOOD_CLEARED, 90_000)
				.with(Split.END, 120_000));
		assertEquals(120_000, bests.possible(Floor.ENTRANCE));
	}

	@Test
	void exactSegmentsAddUpToTheTenthThatIsShown() {
		bests.record(M3, times(61_250, 150_001, 212_990, 400_420));
		assertEquals("6:40.4", SplitMillis.text(bests.possible(M3)));
	}

	/** 1:01.2 and 1:28.8 make 2:30.0 on the way to the sum: that is still exact, not a time known to the second only. */
	@Test
	void aSumThatPassesAFullSecondKeepsItsTenths() {
		bests.record(M3, times(61_200, 150_001, 212_990, 400_490));
		assertEquals("6:40.4", SplitMillis.text(bests.possible(M3)));
	}

	@Test
	void oneSegmentInWholeSecondsMakesTheSumWhole() {
		bests.record(M3, times(61_250, 150_310, 212_000, 400_000));
		assertEquals("6:40", SplitMillis.text(bests.possible(M3)));
	}

	/** Bests from before segments were kept, or a best run with a missed split: the segments don't know how fast it was. */
	@Test
	void possibleIsNeverSlowerThanTheBestRun() {
		bests.record(M3, times(61_000, -1, 212_000, 380_000));
		bests.record(M3, times(70_000, 160_000, 225_000, 420_000));
		assertEquals(380_000, bests.possible(M3));
	}

	@Test
	void nothingIsKnownWithoutARun() {
		assertEquals(SplitTimes.UNKNOWN, bests.possible(F7));
		assertTrue(segments(F7).isEmpty());
	}

	// The file

	@Test
	void segmentsAreSavedBesideTheTimes() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		assertEquals("""
				{"version":1,"floors":{"M3":{"blood_open":61000,"blood_cleared":150000,"boss":212000,"end":400000,\
				"segments":{"blood_open":61000,"blood_cleared":89000,"boss":62000,"end":188000}}}}""", bests.toJson().toString());
		SplitBests back = read(bests.toJson().toString());
		assertEquals(bests.saved(M3), back.saved(M3));
		assertEquals(400_000, back.possible(M3));
	}

	@Test
	void aFileFromBeforeSegmentsLoadsAndIsWrittenUnchanged() {
		String old = "{\"version\":1,\"floors\":{\"F7\":{\"blood_open\":61000,\"boss\":212300,\"end\":400000},\"M3\":{\"end\":300100}}}";
		SplitBests b = read(old);
		assertEquals(old, b.toJson().toString());
		assertTrue(b.saved(F7).segments().isEmpty());
		assertEquals(SplitTimes.UNKNOWN, b.possible(F7));
	}

	@Test
	void junkAmongTheSegmentsIsSkipped() {
		SplitBests b = read("""
				{"floors": {
				  "M3": {"end": 300000, "segments": {"blood_open": 61000, "boss": "fast", "end": -5, "storm": 4000, "x": 1}},
				  "F7": {"end": 400000, "segments": [1, 2]},
				  "F1": {"segments": {}},
				  "F2": {"segments": {"boss": 5000}}
				}}""");
		assertEquals(SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_000), b.saved(M3).segments());
		assertEquals(400_000, b.of(F7).get(Split.END));
		assertEquals(List.of(new Floor(false, 2), F7, M3), b.floors(), "segments alone are kept, so /dk bests can reset them");
	}

	// Reset and undo

	@Test
	void aResetForgetsTheSegmentsAndUndoBringsThemBack() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		bests.record(M3, times(50_000, 149_000, 230_000, 410_000));
		SplitBests.Saved before = bests.saved(M3);
		BestsReset reset = new BestsReset(bests, () -> { });
		reset.reset(List.of(M3));
		assertTrue(segments(M3).isEmpty());
		assertEquals(SplitTimes.UNKNOWN, bests.possible(M3));
		reset.undo();
		assertEquals(before, bests.saved(M3), "not worked out again from the best splits");
	}

	@Test
	void undoKeepsAFasterSegmentSetSince() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		BestsReset reset = new BestsReset(bests, () -> { });
		reset.reset(List.of(M3));
		bests.record(M3, times(70_000, 140_000, 230_000, 410_000));
		reset.undo();
		assertEquals(times(61_000, 70_000, 62_000, 180_000), segments(M3));
	}
}
