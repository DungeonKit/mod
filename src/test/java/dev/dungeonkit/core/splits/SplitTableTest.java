package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static dev.dungeonkit.core.splits.SplitStates.M7;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.SplitTable.Row;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SplitTableTest {
	private static final OptionalLong NONE = OptionalLong.empty();

	/** Times in seconds for the splits {@code floor} has, in order; -1 for a missing one. */
	private static SplitTimes times(Floor floor, long... secs) {
		SplitTimes t = SplitTimes.NONE;
		int i = 0;
		for (Split s : Split.values()) {
			// The parts of a floor 1 to 6 fight stay unheard: no rows (BossStepSplitsTest).
			if (!s.on(Optional.of(floor)) || s.bossStep().isPresent()) continue;
			t = t.with(s, secs[i] < 0 ? SplitTimes.UNKNOWN : secs[i] * 1000);
			i++;
		}
		assertEquals(secs.length, i, "one time per split of the floor");
		return t;
	}

	private static List<OptionalLong> segments(SplitTable t) {
		return t.rows().stream().map(Row::segment).toList();
	}

	private static List<OptionalLong> deltas(SplitTable t) {
		return t.rows().stream().map(Row::delta).toList();
	}

	private static Split mostLost(SplitTable t) {
		List<Split> marked = t.rows().stream().filter(Row::mostLost).map(Row::split).toList();
		assertTrue(marked.size() <= 1, "marked once at most: " + marked);
		return marked.isEmpty() ? null : marked.getFirst();
	}

	private static OptionalLong s(long seconds) {
		return OptionalLong.of(seconds * 1000);
	}

	@Test
	void segmentsRunFromTheSplitBefore() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 61, 150, 212, 400), SplitTimes.NONE);
		assertEquals(List.of(s(61), s(89), s(62), s(188)), segments(t));
		assertEquals(s(212), t.rows().get(2).time());
	}

	@Test
	void withoutABestThereIsNoDeltaAndNoLoss() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 61, 150, 212, 400), SplitTimes.NONE);
		assertEquals(List.of(NONE, NONE, NONE, NONE), deltas(t));
		assertNull(mostLost(t));
	}

	@Test
	void theSplitWhereTheDeltaGrewMostIsMarked() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 63, 165, 225, 420), times(M3, 61, 150, 212, 400));
		assertEquals(List.of(s(2), s(15), s(13), s(20)), deltas(t));
		assertEquals(Split.BLOOD_CLEARED, mostLost(t), "lost 13 s there; the end has the biggest delta but lost only 7");
	}

	@Test
	void theLossIsHowMuchTheDeltaGrewThere() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 63, 165, 225, 420), times(M3, 61, 150, 212, 400));
		assertEquals(Optional.of(new SplitTable.Loss(Split.BLOOD_CLEARED, 13_000)), t.loss());
	}

	@Test
	void aLossAtTheFirstSplitIsItsDelta() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 70, 150, 212, 400), times(M3, 61, 150, 212, 400));
		assertEquals(Optional.of(new SplitTable.Loss(Split.BLOOD_OPEN, 9_000)), t.loss());
	}

	@Test
	void noLossWithoutAMarkedRow() {
		SplitTimes best = times(M3, 61, 150, 212, 400);
		assertEquals(Optional.empty(), SplitTable.of(Optional.of(M3), best, best).loss());
		assertEquals(Optional.empty(), SplitTable.of(Optional.of(M3), best, SplitTimes.NONE).loss());
	}

	@Test
	void aRunAheadOfItsBestStillSaysWhereItLostTime() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 40, 135, 190, 380), times(M3, 61, 150, 212, 400));
		assertEquals(Split.BLOOD_CLEARED, mostLost(t));
	}

	@Test
	void nothingLostMarksNothing() {
		SplitTimes best = times(M3, 61, 150, 212, 400);
		assertNull(mostLost(SplitTable.of(Optional.of(M3), best, best)));
		assertNull(mostLost(SplitTable.of(Optional.of(M3), times(M3, 60, 148, 209, 390), best)));
	}

	@Test
	void theFirstOfTwoEqualLossesIsMarked() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 61, 155, 222, 410), times(M3, 61, 150, 212, 400));
		assertEquals(Split.BLOOD_CLEARED, mostLost(t));
	}

	@Test
	void aMissedSplitLeavesItsOwnAndTheNextSegmentOpen() {
		SplitTable t = SplitTable.of(Optional.of(F7), times(F7, 61, 150, 212, -1, 300, 380, 430),
				times(F7, 61, 150, 212, 250, 290, 375, 420));
		assertEquals(List.of(s(61), s(89), s(62), NONE, NONE, s(80), s(50)), segments(t));
		assertEquals(List.of(s(0), s(0), s(0), NONE, s(10), s(5), s(10)), deltas(t));
		assertEquals(Split.END, mostLost(t), "Goldor's +10 can't be pinned on one segment");
	}

	@Test
	void aSplitMissingInTheBestHasASegmentButNoLoss() {
		SplitTable t = SplitTable.of(Optional.of(F7), times(F7, 61, 150, 212, 290, 350, 430, 483),
				times(F7, 61, 150, 212, -1, 290, 370, 420));
		assertEquals(s(78), t.rows().get(3).segment());
		assertEquals(NONE, t.rows().get(3).delta());
		assertEquals(Split.END, mostLost(t), "3 s, the only growth between two known deltas");
	}

	/** Cumulative bests come from different runs, so subtracting two can be negative; the delta still says what it says. */
	@Test
	void bestsFromDifferentRunsThatOverlapStillGiveALoss() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 100, 150, 212, 400), times(M3, 61, 150, 140, 400));
		assertEquals(Split.BOSS, mostLost(t));
	}

	@Test
	void splitsOutOfOrderHaveNoSegment() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 61, 220, 212, 400), times(M3, 61, 150, 212, 400));
		assertEquals(List.of(s(61), s(159), NONE, s(188)), segments(t));
		assertEquals(Split.BLOOD_CLEARED, mostLost(t));
	}

	@Test
	void aRowWithoutASegmentIsNeverTheMarkedOne() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, 61, 220, 212, 400), times(M3, 61, 219, 150, 400));
		assertEquals(Split.BLOOD_CLEARED, mostLost(t), "Boss' delta grew by 61 s, but it has no segment to mark");
	}

	@Test
	void entranceGoesFromBloodClearedToTheEnd() {
		SplitTable t = SplitTable.of(Optional.of(Floor.ENTRANCE), times(Floor.ENTRANCE, 61, 150, 160),
				times(Floor.ENTRANCE, 61, 150, 155));
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.END), t.rows().stream().map(Row::split).toList());
		assertEquals(s(10), t.rows().getLast().segment());
		assertEquals(Split.END, mostLost(t));
	}

	@Test
	void masterSevenHasARowPerPhase() {
		SplitTable t = SplitTable.of(Optional.of(M7), times(M7, 61, 150, 212, 250, 300, 380, 430, 520),
				times(M7, 61, 150, 212, 250, 300, 370, 420, 500));
		assertEquals(8, t.rows().size());
		assertEquals(s(90), t.rows().getLast().segment());
		assertEquals(Split.NECRON, mostLost(t), "10 s there, 10 s at the end: the first one");
	}

	/** A rejoined run: what passed before is unknown, and so is the first segment after it. */
	@Test
	void aRunJoinedPartWay() {
		SplitTable t = SplitTable.of(Optional.of(M3), times(M3, -1, 150, 212, 400), times(M3, 61, 140, 200, 380));
		assertEquals(List.of(NONE, NONE, s(62), s(188)), segments(t));
		assertEquals(Split.END, mostLost(t));
	}

	@Test
	void exactTimesGiveTenths() {
		SplitTimes run = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_940).with(Split.BLOOD_CLEARED, 150_210);
		SplitTimes best = SplitTimes.NONE.with(Split.BLOOD_OPEN, 62_350).with(Split.BLOOD_CLEARED, 150_190);
		SplitTable t = SplitTable.of(Optional.of(M3), run, best);
		assertEquals(OptionalLong.of(61_940), t.rows().get(0).segment(), "from the start");
		assertEquals(OptionalLong.of(-400), t.rows().get(0).delta(), "61.9 - 62.3, as shown");
		assertEquals(OptionalLong.of(88_300), t.rows().get(1).segment());
		assertEquals(OptionalLong.of(100), t.rows().get(1).delta());
		assertEquals(Split.BLOOD_CLEARED, mostLost(t));
	}

	@Test
	void theSameTimeToTheTenthLosesNothing() {
		SplitTimes run = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_940).with(Split.BLOOD_CLEARED, 150_290);
		SplitTimes best = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_900).with(Split.BLOOD_CLEARED, 150_210);
		assertNull(mostLost(SplitTable.of(Optional.of(M3), run, best)));
	}

	/** Compared in the coarser unit: a best from before the exact clock has whole seconds. */
	@Test
	void againstAWholeSecondBestFractionsAreCut() {
		SplitTimes run = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_900), best = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_000);
		SplitTable t = SplitTable.of(Optional.of(M3), run, best);
		assertEquals(OptionalLong.of(61_900), t.rows().getFirst().time());
		assertEquals(s(0), t.rows().getFirst().delta());
		assertNull(mostLost(t));
	}

	@Test
	void anUnknownFloorHasTheSplitsEveryFloorHas() {
		assertEquals(4, SplitTable.of(Optional.empty(), SplitTimes.NONE, SplitTimes.NONE).rows().size());
	}

	// Rows that can have a value by a moment

	private static List<Split> shown(SplitTable t, dev.dungeonkit.core.dungeon.RunPhase phase, boolean heading) {
		return t.shown(phase, heading).stream().map(Row::split).toList();
	}

	@Test
	void eachMomentShowsTheRowsItCanFill() {
		SplitTable t = SplitTable.of(Optional.of(F7), SplitTimes.NONE, SplitTimes.NONE);
		assertEquals(List.of(), shown(t, dev.dungeonkit.core.dungeon.RunPhase.LOBBY, true));
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS), shown(t, dev.dungeonkit.core.dungeon.RunPhase.CLEARING, false));
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.END),
				shown(t, dev.dungeonkit.core.dungeon.RunPhase.CLEARING, true));
		assertEquals(7, shown(t, dev.dungeonkit.core.dungeon.RunPhase.BOSS, false).size());
		assertEquals(7, shown(t, dev.dungeonkit.core.dungeon.RunPhase.END, false).size());
	}

	/** Whatever the phase says: a time that is known is never hidden. */
	@Test
	void aRowWithATimeIsAlwaysShown() {
		SplitTable t = SplitTable.of(Optional.of(F7), times(F7, 61, 150, 212, 250, -1, -1, -1), SplitTimes.NONE);
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.STORM),
				shown(t, dev.dungeonkit.core.dungeon.RunPhase.CLEARING, false));
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.STORM),
				shown(t, dev.dungeonkit.core.dungeon.RunPhase.LOBBY, false));
	}
}
