package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static dev.dungeonkit.core.splits.SplitStates.at;
import static dev.dungeonkit.core.splits.SplitStates.boss;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** The time a run is heading for. Best segments on M3: 61, 70, 62 and 180 s, 373 in all. */
class ProjectionTest {
	private final SplitBests bests = new SplitBests();
	private final AtomicLong clock = new AtomicLong(1_000);
	private final SplitTracker tracker = new SplitTracker(new RunClock(clock::get));

	ProjectionTest() {
		bests.record(M3, times(61_000, 150_000, 212_000, 400_000));
		bests.record(M3, times(70_000, 140_000, 230_000, 410_000));
	}

	private static SplitTimes times(long open, long cleared, long boss, long end) {
		return SplitTimes.NONE.with(Split.BLOOD_OPEN, open).with(Split.BLOOD_CLEARED, cleared).with(Split.BOSS, boss)
				.with(Split.END, end);
	}

	/** Seconds the run is heading for, -1 for none. */
	private long projected() {
		long ms = tracker.projection(bests).at(tracker.now());
		return ms == SplitTimes.UNKNOWN ? -1 : ms / 1000;
	}

	private long after(DungeonState s) {
		tracker.update(s);
		return projected();
	}

	private long clearing(Floor floor, int secs, boolean open, boolean cleared) {
		return after(at(floor, RunPhase.CLEARING, secs, open, cleared));
	}

	private void start(Floor floor) {
		assertEquals(-1, after(at(floor, RunPhase.LOBBY, null, false, false)), "lobby");
	}

	/** The sidebar's seconds only: our own clock is far off, so it isn't used. */
	private void startBySidebar(Floor floor) {
		start(floor);
		clearing(floor, 1, false, false);
	}

	@Test
	void everySplitPutsTheBestSegmentsAfterItOnTop() {
		startBySidebar(M3);
		assertEquals(373, projected());
		assertEquals(50 + 312, clearing(M3, 50, true, false), "ahead of the best");
		assertEquals(118 + 242, clearing(M3, 118, true, true));
		assertEquals(185 + 180, after(at(M3, RunPhase.BOSS, 185, true, true)));
	}

	@Test
	void itMovesOnWhileTheRunningSegmentIsSlowerThanItsBest() {
		startBySidebar(M3);
		assertEquals(373, clearing(M3, 61, false, false), "level is not late");
		assertEquals(374, clearing(M3, 62, false, false));
		assertEquals(392, clearing(M3, 80, false, false));
		assertEquals(392, clearing(M3, 80, true, false), "the split itself changes nothing");
		assertEquals(392, clearing(M3, 149, true, false));
		after(at(M3, RunPhase.BOSS, 300, true, true));
		assertEquals(500, after(at(M3, RunPhase.BOSS, 500, true, true)), "past the last best segment it is the run time");
	}

	@Test
	void ourOwnClockMovesItBetweenTwoReadingsOfTheSidebar() {
		start(M3);
		clearing(M3, 0, false, false);
		clock.addAndGet(61_500);
		assertEquals(373, projected());
		clock.addAndGet(1_000);
		assertEquals(374, projected());
	}

	/** Exact and whole times side by side round differently: it may stand still, but not go back. */
	@Test
	void itNeverGoesBackWhileASegmentRuns() {
		SplitTimes exact = SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_340).with(Split.BLOOD_CLEARED, 89_980)
				.with(Split.BOSS, 62_770).with(Split.END, 188_930);
		for (SplitTimes segments : new SplitTimes[] {exact, exact.with(Split.BLOOD_CLEARED, 89_000), exact.with(Split.END, 188_000)}) {
			for (long split : new long[] {60_000, 60_970}) {
				for (int step : new int[] {1_000, 70}) {
					Projection p = Projection.of(segments, M3, Split.BLOOD_OPEN, split);
					long last = 0;
					for (long now = 61_000; now < 200_000; now += step) {
						long sec = p.at(now) / 1000;
						assertTrue(sec >= last, segments + " at " + now + ": " + last + ", then " + sec);
						last = sec;
					}
				}
			}
		}
	}

	@Test
	void nothingWhileASegmentAheadHasNoBest() {
		bests.record(F7, times(61_000, 150_000, 212_000, 400_000)); // no phase was heard
		startBySidebar(F7);
		assertEquals(-1, projected());
		assertEquals(-1, after(boss(F7, 212, BossPhase.MAXOR)));
	}

	/** Only what is still ahead has to be known. */
	@Test
	void aMissingSegmentThatIsPastDoesNotMatter() {
		SplitBests some = new SplitBests();
		some.record(M3, SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_000).with(Split.BOSS, 212_000).with(Split.END, 400_000));
		startBySidebar(M3);
		assertSame(Projection.NONE, tracker.projection(some));
		tracker.update(at(M3, RunPhase.BOSS, 220, true, true));
		assertEquals(408_000, tracker.projection(some).at(tracker.now()));
	}

	@Test
	void nothingWhileTheRunningSegmentHasNoBestOrItsStartNoTime() {
		SplitTimes segments = bests.saved(M3).segments();
		assertSame(Projection.NONE, Projection.of(segments.with(Split.BOSS, -1), M3, Split.BLOOD_CLEARED, 150_000));
		assertSame(Projection.NONE, Projection.of(segments, M3, Split.BLOOD_CLEARED, SplitTimes.UNKNOWN));
		assertEquals(150_000 + 242_000, Projection.of(segments, M3, Split.BLOOD_CLEARED, 150_000).at(SplitTimes.UNKNOWN));
	}

	/** The Entrance has no such split, whatever phase its state says. */
	@Test
	void aBossOnTheEntranceIsNoSplit() {
		bests.record(Floor.ENTRANCE, SplitTimes.NONE.with(Split.BLOOD_OPEN, 40_000).with(Split.BLOOD_CLEARED, 90_000)
				.with(Split.END, 120_000));
		startBySidebar(Floor.ENTRANCE);
		clearing(Floor.ENTRANCE, 45, true, false);
		assertEquals(45 + 80, after(at(Floor.ENTRANCE, RunPhase.BOSS, 50, true, false)));
	}

	@Test
	void nothingWithoutAFloorOrOutsideARun() {
		assertEquals(-1, projected());
		startBySidebar(null);
		assertEquals(-1, projected());
		assertEquals(373, clearing(M3, 2, false, false), "once the sidebar says the floor");
		assertEquals(-1, after(DungeonState.OUTSIDE));
	}

	@Test
	void nothingOnceTheRunIsOver() {
		startBySidebar(M3);
		after(at(M3, RunPhase.BOSS, 212, true, true));
		assertEquals(-1, after(at(M3, RunPhase.END, 400, true, true)));
	}

	/** Whether the blood door was open before isn't known: the chat said it. */
	@Test
	void joinedPartWayItWaitsForASplit() {
		assertEquals(-1, clearing(M3, 100, false, false));
		assertEquals(-1, clearing(M3, 120, false, false));
		assertEquals(130 + 242, clearing(M3, 130, true, true));
		assertEquals(190 + 180, after(at(M3, RunPhase.BOSS, 190, true, true)));
	}

	@Test
	void aBossHeardFirstAfterJoiningIsNoEntry() {
		clearing(M3, 200, false, false);
		assertEquals(-1, after(at(M3, RunPhase.BOSS, 300, false, false)));
	}

	@Test
	void joinedInTheBossFightItWaitsForTheNextPhase() {
		bests.record(F7, times(61_000, 150_000, 212_000, 400_000).with(Split.STORM, 250_000).with(Split.GOLDOR, 290_000)
				.with(Split.NECRON, 350_000));
		assertEquals(-1, after(boss(F7, 260, BossPhase.STORM)));
		assertEquals(-1, after(boss(F7, 270, BossPhase.STORM)));
		assertEquals(300 + 110, after(boss(F7, 300, BossPhase.GOLDOR)));
	}
}
