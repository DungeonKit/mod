package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static dev.dungeonkit.core.splits.SplitStates.at;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ScoreboardParser;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RunClockTest {
	private final AtomicLong now = new AtomicLong(50_000);
	private final RunClock clock = new RunClock(now::get);

	private void see(RunPhase phase, Integer sidebar) {
		clock.update(at(F7, phase, sidebar, false, false));
	}

	/** In the lobby, then Mort's line at this moment. */
	private void start() {
		see(RunPhase.LOBBY, null);
		see(RunPhase.CLEARING, null);
	}

	@Test
	void countsFromMortsLine() {
		assertEquals(SplitTimes.UNKNOWN, clock.millis());
		see(RunPhase.LOBBY, 0);
		now.addAndGet(30_000);
		assertEquals(SplitTimes.UNKNOWN, clock.millis(), "waiting in the lobby");
		see(RunPhase.CLEARING, 0);
		assertEquals(1, clock.millis());
		now.addAndGet(4_230);
		assertEquals(4_230, clock.millis());
		see(RunPhase.CLEARING, 4);
		see(RunPhase.BOSS, 4);
		assertEquals(4_230, clock.millis(), "nothing after the start moves it");
	}

	@Test
	void mortBeforeTheSidebarIsAStartToo() {
		clock.update(at(null, RunPhase.CLEARING, null, false, false));
		now.addAndGet(1_700);
		see(RunPhase.CLEARING, 1);
		assertEquals(1_700, clock.millis());
	}

	@Test
	void aRunJoinedPartWayHasNoStart() {
		see(RunPhase.CLEARING, 180);
		assertEquals(SplitTimes.UNKNOWN, clock.millis());
		see(RunPhase.LOBBY, null);
		see(RunPhase.CLEARING, 1);
		assertEquals(SplitTimes.UNKNOWN, clock.millis(), "Mort's line was missed: up to a second and a half is gone");
	}

	@Test
	void aLateSidebarIsNoDrift() {
		start();
		now.addAndGet(12_500);
		see(RunPhase.CLEARING, 10);
		assertEquals(12_500, clock.millis());
		now.addAndGet(20_000);
		see(RunPhase.CLEARING, 10);
		assertEquals(32_500, clock.millis(), "it hangs: only a change says anything");
	}

	@Test
	void aSidebarThatHasNotBegunToCountSaysNothing() {
		start();
		now.addAndGet(2_600);
		see(RunPhase.CLEARING, 0);
		assertEquals(2_600, clock.millis());
	}

	@Test
	void aSidebarTooFarBehindStopsTheClockForTheRun() {
		start();
		now.addAndGet(12_501);
		see(RunPhase.CLEARING, 10);
		assertEquals(SplitTimes.UNKNOWN, clock.millis());
		see(RunPhase.CLEARING, 12);
		assertEquals(SplitTimes.UNKNOWN, clock.millis(), "not trusted again");
	}

	@Test
	void theSidebarMayBeASecondAheadButNoMore() {
		start();
		now.addAndGet(9_000);
		see(RunPhase.CLEARING, 10);
		assertEquals(9_001, clock.millis());
		now.addAndGet(999);
		see(RunPhase.CLEARING, 11);
		assertEquals(SplitTimes.UNKNOWN, clock.millis());
	}

	@Test
	void leavingARequeueAndAnotherFloorStopIt() {
		List<DungeonState> ends = List.of(DungeonState.OUTSIDE, at(F7, RunPhase.LOBBY, null, false, false),
				at(M3, RunPhase.CLEARING, 3, false, false));
		for (DungeonState end : ends) {
			start();
			now.addAndGet(3_000);
			clock.update(end);
			assertEquals(SplitTimes.UNKNOWN, clock.millis(), end.toString());
		}
		start();
		clock.update(null);
		assertEquals(SplitTimes.UNKNOWN, clock.millis());
		start();
		now.addAndGet(70);
		assertEquals(70, clock.millis(), "and the next run counts from its own start");
	}

	/** Through the real tracker: the sidebar is read before Mort speaks, and lags behind him. */
	@Test
	void throughTheTracker() {
		DungeonTracker tracker = new DungeonTracker();
		List<String> sidebar = List.of("SKYBLOCK", "The Catacombs (F7)");
		tracker.onScoreboard(ScoreboardParser.parse(sidebar.getFirst(), sidebar.subList(1, 2)));
		clock.update(tracker.state());
		assertEquals(RunPhase.LOBBY, tracker.state().phase());
		tracker.onChatLine("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
		clock.update(tracker.state());
		now.addAndGet(2_640);
		tracker.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 02s")));
		clock.update(tracker.state());
		assertEquals(Floor.parse("F7"), tracker.state().floor());
		assertEquals(2_640, clock.millis());
	}
}
