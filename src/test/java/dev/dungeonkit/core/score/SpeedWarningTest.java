package dev.dungeonkit.core.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.splits.BestsReset;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SpeedWarningTest {
	private static final Floor F7 = new Floor(false, 7);
	private static final Floor M4 = new Floor(true, 4);

	private static DungeonState state(Floor floor, RunPhase phase, int elapsed, Puzzle.State puzzle) {
		return new DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.of(60),
				elapsed < 0 ? OptionalInt.empty() : OptionalInt.of(elapsed), List.of(), Optional.empty(), OptionalInt.of(10),
				OptionalDouble.of(50), OptionalInt.of(2), OptionalInt.of(0), OptionalInt.of(1),
				List.of(new Puzzle("Quiz", puzzle)), 0, false, false, false, Optional.empty(), Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState at(Floor floor, int elapsed) {
		return state(floor, RunPhase.CLEARING, elapsed, Puzzle.State.PENDING);
	}

	/** Without any best, so the moment is the limit. */
	private static boolean warns(SpeedWarning w, DungeonState s) {
		return w.update(s, new SplitBests()).isPresent();
	}

	/** One won F7 run: boss at {@code boss} s, then a fight of {@code fight} ms in four equal phases. */
	private static SplitBests f7(int boss, long fight) {
		SplitBests b = new SplitBests();
		long at = boss * 1000L;
		b.record(F7, SplitTimes.NONE.with(Split.BLOOD_OPEN, 60_001).with(Split.BLOOD_CLEARED, 150_001).with(Split.BOSS, at)
				.with(Split.STORM, at + fight / 4).with(Split.GOLDOR, at + fight / 2).with(Split.NECRON, at + fight * 3 / 4)
				.with(Split.END, at + fight));
		return b;
	}

	private static SplitBests m4(int boss, int end) {
		SplitBests b = new SplitBests();
		b.record(M4, SplitTimes.NONE.with(Split.BOSS, boss * 1000L).with(Split.END, end * 1000L));
		return b;
	}

	private static SpeedWarning.Moment enterBy(int seconds) {
		return new SpeedWarning.Moment(seconds, true);
	}

	private static SpeedWarning.Moment limit(int seconds) {
		return new SpeedWarning.Moment(seconds, false);
	}

	private static List<Floor> floors() {
		List<Floor> out = new ArrayList<>(List.of(Floor.ENTRANCE));
		for (int n = 1; n <= 7; n++) {
			out.add(new Floor(false, n));
			out.add(new Floor(true, n));
		}
		return out;
	}

	/** So the limit is the moment to warn about, on the Entrance with its smaller parts too. */
	@Test
	void theFirstPointGoesInTheSecondAfterTheLimit() {
		for (Floor f : floors()) {
			int limit = ScoreTables.timeLimitSeconds(f);
			int full = ScoreTables.scaled(f, ScoreTables.MAX_SPEED);
			assertEquals(full, ScoreTables.scaled(f, ScoreTables.speed(limit, limit)), f.toString());
			assertEquals(full - 1, ScoreTables.scaled(f, ScoreTables.speed(limit + 1, limit)), f.toString());
		}
	}

	@Test
	void warnsOnceAMinuteBeforeOnEveryFloorThatHasAnSPlus() {
		for (Floor f : floors()) {
			SpeedWarning w = new SpeedWarning();
			List<Integer> warned = new ArrayList<>();
			for (int t = 0; t <= 1_000; t++) if (warns(w, at(f, t))) warned.add(t);
			List<Integer> expected = f.equals(Floor.ENTRANCE) ? List.of() : List.of(ScoreTables.timeLimitSeconds(f) - 60);
			assertEquals(expected, warned, f.toString());
		}
	}

	@Test
	void aJumpOverTheMomentStillWarnsWhileSpeedIsFull() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(F7, 779)));
		assertTrue(warns(w, at(F7, 840)), "the last full second");
	}

	@Test
	void aJumpOverTheLimitComesTooLate() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(F7, 700)));
		assertFalse(warns(w, at(F7, 841)));
		assertFalse(warns(w, at(F7, 830)), "the clock may correct itself, the news is old");
	}

	@Test
	void aRunJoinedAfterTheMomentIsQuiet() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(F7, 780)), "may be a rejoin, and warned already");
		assertFalse(warns(w, at(F7, 800)));
	}

	@Test
	void aRunJoinedBeforeTheMomentIsWarned() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(F7, 779)));
		assertTrue(warns(w, at(F7, 780)));
	}

	@Test
	void aFloorKnownLateWarnsWhenItComes() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(null, 300)));
		assertFalse(warns(w, at(null, 430)));
		assertTrue(warns(w, at(M4, 440)));
		assertFalse(warns(w, at(M4, 441)));
	}

	@Test
	void unknownTimeSaysNothing() {
		SpeedWarning w = new SpeedWarning();
		assertFalse(warns(w, at(F7, -1)));
		assertFalse(warns(w, at(F7, 600)));
		assertFalse(warns(w, at(F7, -1)));
		assertTrue(warns(w, at(F7, 780)));
	}

	@Test
	void onlyWhileClearing() {
		for (RunPhase phase : List.of(RunPhase.LOBBY, RunPhase.BOSS, RunPhase.END)) {
			SpeedWarning w = new SpeedWarning();
			warns(w, at(F7, 600));
			assertFalse(warns(w, state(F7, phase, 790, Puzzle.State.PENDING)), phase.toString());
		}
	}

	@Test
	void quietWhileSPlusIsOutOfReachAndBackWithThePuzzle() {
		SpeedWarning w = new SpeedWarning();
		warns(w, at(F7, 600));
		assertFalse(warns(w, state(F7, RunPhase.CLEARING, 780, Puzzle.State.FAILED)));
		assertTrue(warns(w, state(F7, RunPhase.CLEARING, 800, Puzzle.State.PENDING)), "reset: it matters again");
		assertFalse(warns(w, at(F7, 801)));
	}

	@Test
	void aNewRunStartsOver() {
		SpeedWarning w = new SpeedWarning();
		warns(w, at(F7, 600));
		assertTrue(warns(w, at(F7, 780)));
		w.reset();
		assertFalse(warns(w, at(M4, 0)));
		assertTrue(warns(w, at(M4, 420)));
		w.reset();
		assertFalse(warns(w, at(M4, 430)), "the first time of a run is forgotten too");
	}

	@Test
	void withABestFightTheMomentIsTheBossRoom() {
		SplitBests bests = f7(400, 300_000);
		assertEquals(enterBy(540), SpeedWarning.moment(F7, bests), "14:00 minus 5:00");
		SpeedWarning w = new SpeedWarning();
		List<Integer> warned = new ArrayList<>();
		for (int t = 0; t <= 1_000; t++) {
			Optional<SpeedWarning.Moment> m = w.update(at(F7, t), bests);
			if (m.isEmpty()) continue;
			assertEquals(enterBy(540), m.get());
			warned.add(t);
		}
		assertEquals(List.of(480), warned, "once, and not again before the limit");
	}

	@Test
	void theFightIsTheOneOnThisFloor() {
		assertEquals(limit(480), SpeedWarning.moment(M4, f7(400, 300_000)));
		assertEquals(enterBy(390), SpeedWarning.moment(M4, m4(300, 390)));
		assertEquals(limit(720), SpeedWarning.moment(new Floor(false, 4), m4(300, 390)), "M4 isn't F4");
	}

	/** A fight of 300.4 s doesn't fit into the 300 s after 9:00. */
	@Test
	void aPartOfASecondCountsAsAWholeOne() {
		SplitBests b = new SplitBests();
		b.record(F7, SplitTimes.NONE.with(Split.BOSS, 400_001).with(Split.STORM, 475_101).with(Split.GOLDOR, 550_201)
				.with(Split.NECRON, 625_301).with(Split.END, 700_401));
		assertEquals(enterBy(539), SpeedWarning.moment(F7, b));
	}

	/** Covers a fight longer than the limit and a moment so early that it would only be noise. */
	@Test
	void aBossRoomYouNeverReachedInTimeIsNoGoal() {
		assertEquals(enterBy(540), SpeedWarning.moment(F7, f7(540, 300_000)), "just in time once");
		assertEquals(limit(840), SpeedWarning.moment(F7, f7(541, 300_000)));
		assertEquals(limit(840), SpeedWarning.moment(F7, f7(100, 900_000)), "the fight alone is over the limit");
		SpeedWarning w = new SpeedWarning();
		SplitBests slow = f7(541, 300_000);
		assertTrue(w.update(at(F7, 479), slow).isEmpty());
		assertTrue(w.update(at(F7, 480), slow).isEmpty());
		assertEquals(Optional.of(limit(840)), w.update(at(F7, 780), slow));
	}

	@Test
	void halfKnownBestsGoByTheLimit() {
		String file = "{\"version\":1,\"floors\":{\"M4\":{%s}}}";
		for (String bests : List.of("\"boss\":300000,\"end\":390000", "\"end\":390000,\"segments\":{\"end\":90000}")) {
			SplitBests b = SplitBests.fromJson(JsonParser.parseString(file.formatted(bests)));
			assertFalse(b.of(M4).isEmpty());
			assertEquals(limit(480), SpeedWarning.moment(M4, b), bests);
		}
	}

	@Test
	void afterTheBossMomentItIsTooLate() {
		SplitBests bests = f7(400, 300_000);
		SpeedWarning w = new SpeedWarning();
		w.update(at(F7, 479), bests);
		assertEquals(Optional.of(enterBy(540)), w.update(at(F7, 540), bests), "a jump, but still in time");
		w.reset();
		w.update(at(F7, 479), bests);
		assertTrue(w.update(at(F7, 541), bests).isEmpty());
		assertTrue(w.update(at(F7, 780), bests).isEmpty(), "nor before the limit");
		w.reset();
		assertTrue(w.update(at(F7, 480), bests).isEmpty(), "joined after the moment");
		assertTrue(w.update(at(F7, 500), bests).isEmpty());
	}

	@Test
	void bestsForgottenAfterTheWarningDontRepeatIt() {
		SplitBests bests = f7(400, 300_000);
		BestsReset reset = new BestsReset(bests, () -> {});
		SpeedWarning w = new SpeedWarning();
		w.update(at(F7, 400), bests);
		assertTrue(w.update(at(F7, 480), bests).isPresent());
		reset.reset(List.of(F7));
		assertTrue(w.update(at(F7, 780), bests).isEmpty());
		reset.undo();
		assertTrue(w.update(at(F7, 500), bests).isEmpty());
	}

	@Test
	void bestsForgottenBeforeTheWarningMoveItToTheLimit() {
		SplitBests bests = f7(400, 300_000);
		BestsReset reset = new BestsReset(bests, () -> {});
		SpeedWarning w = new SpeedWarning();
		w.update(at(F7, 400), bests);
		reset.reset(List.of(F7));
		assertTrue(w.update(at(F7, 500), bests).isEmpty());
		assertEquals(Optional.of(limit(840)), w.update(at(F7, 780), bests));
	}

	@Test
	void bestsThatComeBackWarnOnlyWhileThereIsTime() {
		for (int back : new int[] {500, 600}) {
			SplitBests bests = f7(400, 300_000);
			BestsReset reset = new BestsReset(bests, () -> {});
			reset.reset(List.of(F7));
			SpeedWarning w = new SpeedWarning();
			w.update(at(F7, 400), bests);
			assertTrue(w.update(at(F7, back), bests).isEmpty());
			reset.undo();
			assertEquals(back == 500 ? Optional.of(enterBy(540)) : Optional.empty(), w.update(at(F7, back + 1), bests));
			assertTrue(w.update(at(F7, 780), bests).isEmpty(), "said or missed, it is over");
		}
	}
}
