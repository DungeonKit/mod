package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static dev.dungeonkit.core.splits.SplitStates.M7;
import static dev.dungeonkit.core.splits.SplitStates.at;
import static dev.dungeonkit.core.splits.SplitStates.boss;
import static dev.dungeonkit.core.splits.SplitStates.bossRun;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ScoreboardParser;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SplitTrackerTest {
	private static final AtomicLong NOW = new AtomicLong();

	/** Its own clock stands still, so every run whose sidebar counts falls back to the sidebar. */
	private static SplitTracker tracker() {
		NOW.set(0);
		return new SplitTracker(new RunClock(NOW::get));
	}

	private static void later(SplitTracker t, long now, DungeonState s) {
		NOW.set(now);
		t.update(s);
	}

	@Test
	void withMortHeardTheSplitsAreExact() {
		SplitTracker t = tracker();
		later(t, 5_000, at(F7, RunPhase.LOBBY, null, false, false));
		later(t, 9_000, at(F7, RunPhase.CLEARING, null, false, false));
		later(t, 70_700, at(F7, RunPhase.CLEARING, 61, false, false));
		later(t, 71_340, at(F7, RunPhase.CLEARING, 61, true, false));
		assertEquals(62_340, t.time(Split.BLOOD_OPEN));
		later(t, 160_000, at(F7, RunPhase.CLEARING, 61, true, true));
		assertEquals(151_001, t.time(Split.BLOOD_CLEARED), "exact, also when it falls on a second and the sidebar hangs");
	}

	@Test
	void afterADriftTheSidebarTakesOverAndWhatWasTimedStays() {
		SplitTracker t = tracker();
		later(t, 0, at(F7, RunPhase.LOBBY, null, false, false));
		later(t, 1_000, at(F7, RunPhase.CLEARING, 0, false, false));
		later(t, 62_400, at(F7, RunPhase.CLEARING, 61, true, false));
		later(t, 160_000, at(F7, RunPhase.CLEARING, 150, true, true));
		assertEquals(61_400, t.time(Split.BLOOD_OPEN));
		assertEquals(150_000, t.time(Split.BLOOD_CLEARED));
	}

	private static SplitTracker feed(Iterable<DungeonState> states) {
		SplitTracker t = tracker();
		for (DungeonState s : states) t.update(s);
		return t;
	}

	@Test
	void witnessedRunTimesEverySplitFromTheSidebarClock() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400));
		assertEquals(61_000, t.time(Split.BLOOD_OPEN));
		assertEquals(150_000, t.time(Split.BLOOD_CLEARED));
		assertEquals(212_000, t.time(Split.BOSS));
		assertEquals(400_000, t.time(Split.END));
		assertEquals(Optional.of(F7), t.floor());
		assertTrue(t.finished());
		assertTrue(t.countsForBests());
	}

	@Test
	void finishIsReportedExactlyOnce() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400));
		assertTrue(t.consumeFinish());
		assertFalse(t.consumeFinish());
		t.update(at(F7, RunPhase.END, 401, true, true));
		assertFalse(t.consumeFinish(), "later END states don't finish again");
		assertEquals(400_000, t.time(Split.END), "first END time kept");
	}

	@Test
	void splitsNotReachedYetAreUnknown() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400).subList(0, 4));
		assertEquals(61_000, t.time(Split.BLOOD_OPEN));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_CLEARED));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.END));
		assertFalse(t.finished());
	}

	@Test
	void reconnectMidRunLeavesPassedSplitsUnknownAndTimesLaterOnes() {
		SplitTracker t = tracker();
		// First state after rejoining: clock already at 3:00, blood already open.
		t.update(at(F7, RunPhase.CLEARING, 180, true, false));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_OPEN), "never timed at the join moment");
		t.update(at(F7, RunPhase.CLEARING, 190, true, true));
		assertEquals(190_000, t.time(Split.BLOOD_CLEARED), "seen happening after the join");
		t.update(at(F7, RunPhase.BOSS, 250, true, true));
		t.update(at(F7, RunPhase.END, 500, true, true));
		assertTrue(t.consumeFinish());
		assertFalse(t.countsForBests(), "start not seen: can't set bests");
	}

	@Test
	void reconnectDuringBossDoesNotTimeBossOrEnd() {
		SplitTracker t = tracker();
		t.update(at(F7, RunPhase.BOSS, 300, true, true));
		t.update(at(F7, RunPhase.BOSS, 310, true, true));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_CLEARED));
	}

	@Test
	void mortBeforeSidebarStillCountsAsAFreshStart() {
		SplitTracker t = tracker();
		t.update(at(null, RunPhase.CLEARING, null, false, false));
		t.update(at(F7, RunPhase.CLEARING, 5, false, false));
		assertTrue(t.countsForBests());
	}

	@Test
	void aHiddenSidebarClockIsNotNeededAfterMortsLine() {
		SplitTracker t = tracker();
		later(t, 0, at(F7, RunPhase.LOBBY, null, false, false));
		later(t, 0, at(F7, RunPhase.CLEARING, null, false, false));
		later(t, 61_700, at(F7, RunPhase.CLEARING, null, true, false));
		assertEquals(61_700, t.time(Split.BLOOD_OPEN));
	}

	@Test
	void splitWithoutAClockIsUnknownNotZero() {
		SplitTracker t = tracker();
		t.update(at(F7, RunPhase.CLEARING, 60, false, false)); // joined part-way, so our own clock has no start
		t.update(at(F7, RunPhase.CLEARING, null, true, false));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_OPEN));
		t.update(at(F7, RunPhase.CLEARING, 70, true, false));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_OPEN), "not re-armed once passed");
	}

	@Test
	void leavingMidRunForgetsTheRunWithoutFinishing() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400).subList(0, 6));
		int run = t.runId();
		assertTrue(t.update(DungeonState.OUTSIDE));
		assertFalse(t.active());
		assertFalse(t.consumeFinish());
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS));
		assertTrue(t.runId() != run);
		assertFalse(t.update(DungeonState.OUTSIDE), "nothing to forget twice");
		assertFalse(t.update(null));
	}

	@Test
	void requeueStartsAFreshRun() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400));
		t.consumeFinish();
		int run = t.runId();
		t.update(at(F7, RunPhase.LOBBY, null, false, false));
		assertTrue(t.runId() != run);
		assertFalse(t.finished());
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.END));
		for (DungeonState s : SplitStates.run(F7, 50, 140, 200, 380)) t.update(s);
		assertEquals(50_000, t.time(Split.BLOOD_OPEN));
		assertTrue(t.consumeFinish());
	}

	@Test
	void floorChangeStartsAFreshRun() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400).subList(0, 4));
		t.update(at(M3, RunPhase.CLEARING, 200, true, false));
		assertEquals(Optional.of(M3), t.floor());
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BLOOD_OPEN), "blood already open on the new floor");
		assertFalse(t.countsForBests());
	}

	@Test
	void versionMovesOnlyOnChange() {
		SplitTracker t = tracker();
		t.update(at(F7, RunPhase.CLEARING, 10, false, false));
		int v = t.version();
		assertFalse(t.update(at(F7, RunPhase.CLEARING, 11, false, false)), "clock ticks alone change nothing");
		assertEquals(v, t.version());
		assertTrue(t.update(at(F7, RunPhase.CLEARING, 12, true, false)));
		assertTrue(t.version() != v);
	}

	@Test
	void timesSnapshotIsImmutable() {
		SplitTracker t = feed(SplitStates.run(F7, 61, 150, 212, 400));
		SplitTimes snap = t.times();
		t.update(at(F7, RunPhase.LOBBY, null, false, false));
		assertEquals(400_000, snap.get(Split.END));
		assertTrue(t.times().isEmpty());
	}

	// Floor 7 boss phases

	private static List<Split> shownOn(Floor floor) {
		return Arrays.stream(Split.values()).filter(s -> s.on(Optional.ofNullable(floor))).toList();
	}

	@Test
	void onlyFloorSevenHasBossPhaseSplits() {
		List<Split> plain = List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.END);
		assertEquals(plain, shownOn(null), "floor not known yet");
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.END), shownOn(Floor.ENTRANCE),
				"the Watcher is the Entrance's only boss, so a Boss row would stay empty for good");
		for (int n = 1; n <= 6; n++) { // floors 1 to 6 have their boss parts instead (BossStepSplitsTest)
			int floor = n;
			List<Split> parts = Arrays.stream(Split.values()).filter(s -> s.bossStep().map(b -> b.getFloor() == floor).orElse(false)).toList();
			List<Split> expected = new java.util.ArrayList<>(plain.subList(0, 3));
			expected.addAll(parts);
			expected.add(Split.END);
			assertEquals(expected, shownOn(new Floor(false, n)));
			assertEquals(expected, shownOn(new Floor(true, n)));
		}
		assertEquals(List.of(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.STORM, Split.GOLDOR, Split.NECRON,
				Split.END), shownOn(F7));
		assertEquals(Arrays.stream(Split.values()).filter(s -> s.bossStep().isEmpty()).toList(), shownOn(M7));
	}

	@Test
	void masterSevenRunTimesEveryBossPhase() {
		SplitTracker t = feed(bossRun(M7, 520, 212, 250, 300, 380, 430));
		assertEquals(212_000, t.time(Split.BOSS));
		assertEquals(250_000, t.time(Split.STORM));
		assertEquals(300_000, t.time(Split.GOLDOR));
		assertEquals(380_000, t.time(Split.NECRON));
		assertEquals(430_000, t.time(Split.WITHER_KING));
		assertEquals(520_000, t.time(Split.END));
		assertTrue(t.countsForBests());
	}

	@Test
	void chatAndSidebarGiveThePhaseTimes() {
		DungeonTracker d = new DungeonTracker();
		SplitTracker t = tracker();
		Object[][] run = {{"0m 00s", "[NPC] Mort: Here, I found this map when I first entered the dungeon."},
				{"3m 40s", "[BOSS] Maxor: hello"}, {"3m 50s", "[BOSS] Maxor: again"}, {"4m 25s", "[BOSS] Storm: hello"},
				{"4m 30s", "[BOSS] Storm: again"}, {"5m 10s", "[BOSS] Goldor: hello"}, {"5m 12s", "[BOSS] Storm: late"},
				{"6m 00s", "[BOSS] Necron: hello"}, {"6m 40s", "Team Score: 301 (S+)"},
				{"6m 40s", "☠ Defeated Maxor, Storm, Goldor, and Necron in 06m 40s"}};
		for (Object[] step : run) {
			d.onScoreboard(ScoreboardParser.parse("SKYBLOCK",
					List.of("The Catacombs (F7)", "Time Elapsed: " + step[0])));
			t.update(d.state());
			d.onChatLine((String) step[1]);
			t.update(d.state());
		}
		assertEquals(220_000, t.time(Split.BOSS));
		assertEquals(265_000, t.time(Split.STORM));
		assertEquals(310_000, t.time(Split.GOLDOR));
		assertEquals(360_000, t.time(Split.NECRON));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.WITHER_KING));
		assertEquals(400_000, t.time(Split.END));
	}

	@Test
	void aPhaseWhoseLineWasMissedStaysUnknown() {
		SplitTracker t = feed(bossRun(F7, 400, 212).subList(0, 6));
		t.update(boss(F7, 300, BossPhase.GOLDOR));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.STORM), "never timed at Goldor's moment");
		assertEquals(300_000, t.time(Split.GOLDOR));
	}

	@Test
	void aMissedMaxorLineLeavesBossUnknown() {
		SplitTracker t = feed(bossRun(F7, 400, 212).subList(0, 5));
		t.update(boss(F7, 250, BossPhase.STORM));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS), "never timed at Storm's moment");
		assertEquals(250_000, t.time(Split.STORM), "the start was seen, so this is Storm's first line");
	}

	@Test
	void firstSeeingTheRunInALaterPhaseTimesOnlyWhatFollows() {
		SplitTracker t = tracker();
		t.update(boss(F7, 300, BossPhase.STORM));
		t.update(boss(F7, 310, BossPhase.STORM));
		t.update(boss(F7, 340, BossPhase.GOLDOR));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.STORM));
		assertEquals(340_000, t.time(Split.GOLDOR));
	}

	@Test
	void reconnectDuringAPhaseDoesNotTimeItAtItsNextLine() {
		SplitTracker t = tracker();
		// The sidebar alone can't tell the boss room from clearing, so a rejoined run resumes as CLEARING.
		t.update(at(F7, RunPhase.CLEARING, 300, false, false));
		t.update(boss(F7, 310, BossPhase.STORM));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS));
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.STORM), "may be any of Storm's lines, not the first");
		t.update(boss(F7, 340, BossPhase.GOLDOR));
		assertEquals(340_000, t.time(Split.GOLDOR), "seen taking over from Storm");
	}

	@Test
	void firstSeeingTheRunAtItsEndTimesNoPhase() {
		SplitTracker t = tracker();
		t.update(at(M7, RunPhase.END, 500, true, true, BossPhase.GOLDOR));
		assertTrue(t.times().isEmpty());
	}

	@Test
	void requeueForgetsThePhases() {
		SplitTracker t = feed(bossRun(F7, 400, 212, 250, 300, 350));
		for (DungeonState s : bossRun(F7, 390, 200, 240).subList(0, 6)) t.update(s);
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.STORM));
		t.update(boss(F7, 240, BossPhase.STORM));
		assertEquals(240_000, t.time(Split.STORM));
	}

	@Test
	void aWinIsReportedExactlyOnceAndNotToTheNextRun() {
		List<DungeonState> run = SplitStates.run(F7, 61, 150, 212, 400);
		SplitTracker t = feed(run);
		assertTrue(t.consumeWin());
		assertFalse(t.consumeWin());
		for (DungeonState s : run) t.update(s);
		t.update(at(F7, RunPhase.LOBBY, null, false, false));
		assertFalse(t.consumeWin(), "that run is over");
	}
}
