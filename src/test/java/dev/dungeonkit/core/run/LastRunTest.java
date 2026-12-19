package dev.dungeonkit.core.run;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M7;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitTable;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class LastRunTest {
	/** What Splits hands over at the end; {@code null} while it has no table (off, or not the whole run). */
	SplitTable table;
	final LastRun last = new LastRun(() -> table);

	static DungeonState state(Floor floor, RunPhase phase, Integer secs) {
		return state(floor, phase, secs, null, null, false);
	}

	static DungeonState state(Floor floor, RunPhase phase, Integer secs, Integer score, String rank, boolean won) {
		return new DungeonState(true, true, Optional.of(floor), phase, OptionalInt.of(100),
				secs == null ? OptionalInt.empty() : OptionalInt.of(secs), List.of(), Optional.empty(), OptionalInt.of(48),
				OptionalDouble.of(100), OptionalInt.of(5), OptionalInt.of(1), OptionalInt.empty(), List.of(), 0, false,
				true, true, Optional.empty(), Optional.empty(),
				score == null ? OptionalInt.empty() : OptionalInt.of(score), Optional.ofNullable(rank),
				OptionalInt.empty(), true, won);
	}

	void play(DungeonState... states) {
		for (DungeonState s : states) last.onState(s);
	}

	/** Lobby, Mort, clearing, boss: everything before the score screen of a whole run. */
	void start(Floor floor) {
		play(state(floor, RunPhase.LOBBY, null), state(floor, RunPhase.CLEARING, 0), state(floor, RunPhase.CLEARING, 200),
				state(floor, RunPhase.BOSS, 300));
	}

	static SplitTimes times(long open, long cleared, long boss, long end) {
		return SplitTimes.NONE.with(Split.BLOOD_OPEN, open).with(Split.BLOOD_CLEARED, cleared).with(Split.BOSS, boss)
				.with(Split.END, end);
	}

	@Test
	void nothingBeforeARunHasEnded() {
		assertTrue(last.run().isEmpty());
		start(F7);
		assertTrue(last.run().isEmpty(), "the run that is on isn't the last one yet");
	}

	@Test
	void aWonRunWithItsSplitsHasTheExactTimeTheDeltaAndTheLoss() {
		start(M7);
		// M7 has no Storm/Goldor/Necron times here: those rows stay unknown, End is still compared.
		table = SplitTable.of(Optional.of(M7), times(61_300, 165_400, 225_200, 341_200),
				times(61_100, 150_100, 212_100, 338_100));
		play(state(M7, RunPhase.END, 342, 302, "S+", true));
		FinishedRun r = last.run().orElseThrow();
		assertEquals(Optional.of(M7), r.floor());
		assertTrue(r.won());
		assertTrue(r.whole());
		assertEquals(OptionalLong.of(341_200), r.time());
		assertEquals(OptionalLong.of(3_100), r.delta(), "+3.1 on the best");
		assertEquals(Optional.of(new SplitTable.Loss(Split.BLOOD_CLEARED, 15_100)), r.loss());
		assertTrue(r.compared());
		assertEquals(OptionalInt.of(302), r.score());
		assertEquals(Optional.of("S+"), r.rank());
		assertEquals(OptionalInt.of(48), r.secrets());
		assertEquals(OptionalInt.of(5), r.crypts());
		assertEquals(OptionalInt.of(1), r.deaths());
	}

	@Test
	void withoutSplitsTheTimeIsTheSidebarsAndNothingIsCompared() {
		start(F7);
		play(state(F7, RunPhase.END, 401, 300, "S+", true));
		FinishedRun r = last.run().orElseThrow();
		assertEquals(OptionalLong.of(401_000), r.time(), "whole seconds");
		assertTrue(r.delta().isEmpty());
		assertTrue(r.loss().isEmpty());
		assertFalse(r.compared());
	}

	@Test
	void aFloorWithoutBestsIsNotCompared() {
		start(F7);
		table = SplitTable.of(Optional.of(F7), times(61_300, 165_400, 225_200, 341_200), SplitTimes.NONE);
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		FinishedRun r = last.run().orElseThrow();
		assertEquals(OptionalLong.of(341_200), r.time());
		assertFalse(r.compared());
		assertTrue(r.loss().isEmpty());
	}

	@Test
	void aLostRunHasTheSidebarsTime() {
		start(F7);
		table = SplitTable.of(Optional.of(F7), times(61_300, 165_400, 225_200, SplitTimes.UNKNOWN),
				times(61_100, 150_100, 212_100, 338_100));
		play(state(F7, RunPhase.END, 512, 180, "C", false));
		FinishedRun r = last.run().orElseThrow();
		assertFalse(r.won());
		assertEquals(OptionalLong.of(512_000), r.time());
		assertTrue(r.delta().isEmpty(), "a lost run has no End to compare");
		assertTrue(r.compared(), "its splits were compared");
		assertEquals(Optional.of("C"), r.rank());
	}

	@Test
	void aScoreThatComesLaterIsTakenIn() {
		start(F7);
		play(state(F7, RunPhase.END, 342, null, null, true));
		assertTrue(last.run().orElseThrow().score().isEmpty());
		play(state(F7, RunPhase.END, 342, 305, "S+", true));
		assertEquals(OptionalInt.of(305), last.run().orElseThrow().score());
	}

	@Test
	void itStaysThroughTheHubAndTheNextRunUntilThatOneEnds() {
		start(F7);
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		last.onState(DungeonState.OUTSIDE);
		last.onState(null);
		start(M7);
		assertEquals(Optional.of(F7), last.run().orElseThrow().floor());
		play(state(M7, RunPhase.END, 400, 290, "S", true));
		assertEquals(Optional.of(M7), last.run().orElseThrow().floor());
	}

	@Test
	void aRunLeftBeforeItsEndLeavesTheOneBefore() {
		start(F7);
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		start(F7);
		last.onState(DungeonState.OUTSIDE);
		assertEquals(OptionalInt.of(302), last.run().orElseThrow().score());
	}

	@Test
	void aRequeueStraightFromTheScoreScreenIsANewRun() {
		start(F7);
		play(state(F7, RunPhase.END, 342, 302, "S+", true), state(F7, RunPhase.LOBBY, null),
				state(F7, RunPhase.CLEARING, 0), state(F7, RunPhase.END, 380, 299, "S", true));
		assertEquals(OptionalInt.of(299), last.run().orElseThrow().score());
		assertTrue(last.run().orElseThrow().whole());
	}

	@Test
	void aRunJoinedPartWayIsNotWhole() {
		play(state(F7, RunPhase.CLEARING, 120), state(F7, RunPhase.END, 342, 302, "S+", true));
		assertFalse(last.run().orElseThrow().whole());
	}

	@Test
	void aRunFirstSeenAtItsScoreScreenIsNotWhole() {
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		assertFalse(last.run().orElseThrow().whole());
	}

	@Test
	void aRunLeftAndRejoinedIsNotWhole() {
		start(F7);
		last.onState(DungeonState.OUTSIDE);
		play(state(F7, RunPhase.BOSS, 320), state(F7, RunPhase.END, 342, 302, "S+", true));
		assertFalse(last.run().orElseThrow().whole());
	}

	@Test
	void theListenerHearsEachRunOnceAndEachChangeAsTheSameRun() {
		List<String> heard = new java.util.ArrayList<>();
		LastRun told = new LastRun(() -> table, (run, again) -> heard.add(run.score() + " " + again));
		DungeonState lobby = state(F7, RunPhase.LOBBY, null);
		DungeonState end = state(F7, RunPhase.END, 342, null, null, true);
		DungeonState scored = state(F7, RunPhase.END, 342, 305, "S+", true);
		for (DungeonState s : List.of(lobby, state(F7, RunPhase.CLEARING, 0), end, end, scored, scored)) told.onState(s);
		assertEquals(List.of("OptionalInt.empty false", "OptionalInt[305] true"), heard, "nothing new, nothing told");
		told.onState(DungeonState.OUTSIDE);
		for (DungeonState s : List.of(lobby, state(F7, RunPhase.CLEARING, 0), scored)) told.onState(s);
		assertEquals("OptionalInt[305] false", heard.getLast(), "the next run is another one, even with the same numbers");
	}

	@Test
	void theRunKeepsItsOwnSplitTimes() {
		start(F7);
		table = SplitTable.of(Optional.of(F7), times(61_300, 165_400, 225_200, 341_200), SplitTimes.NONE);
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		SplitTimes own = last.run().orElseThrow().splits();
		assertEquals(165_400, own.get(Split.BLOOD_CLEARED));
		assertEquals(341_200, own.get(Split.END));
		start(F7);
		table = null;
		play(state(F7, RunPhase.END, 342, 302, "S+", true));
		assertEquals(SplitTimes.NONE, last.run().orElseThrow().splits(), "Splits off: none");
	}
}
