package dev.dungeonkit.core.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.boss.CrystalTracker.Crystal;
import dev.dungeonkit.core.boss.CrystalTracker.Kind;
import dev.dungeonkit.core.boss.CrystalTracker.Signal;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.splits.SplitStates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CrystalTrackerTest {
	private static final Floor F7 = SplitStates.F7;
	private static final DungeonState LOBBY = SplitStates.at(F7, RunPhase.LOBBY, null, false, false);
	private static final DungeonState STARTED = SplitStates.at(F7, RunPhase.CLEARING, 0, false, false);
	private static final DungeonState CLEARING = SplitStates.at(F7, RunPhase.CLEARING, 200, true, true);
	private static final DungeonState MAXOR = SplitStates.boss(F7, 240, BossPhase.MAXOR);
	private static final DungeonState STORM = SplitStates.boss(F7, 280, BossPhase.STORM);
	private static final Optional<Signal> READY = Optional.of(new Signal(Kind.LASER_READY, null));

	private final CrystalTracker t = new CrystalTracker(() -> "Steve");

	private void start() {
		t.onState(LOBBY);
		t.onState(STARTED);
		t.onState(CLEARING);
		t.onState(MAXOR);
	}

	private Optional<Signal> pick(String player, long at) {
		return t.onChat(new ChatEvent.CrystalPickedUp(player), at);
	}

	private Optional<Signal> place(String player, long at) {
		return t.onChat(new ChatEvent.CrystalPlaced(player), at);
	}

	private Optional<Signal> count(int n, long at) {
		return t.onChat(new ChatEvent.CrystalsActive(n), at);
	}

	private void died(String player, long at) {
		t.onChat(new ChatEvent.PlayerDied(player, "Maxor"), at);
	}

	private static Crystal carried(String player) {
		return new Crystal(player, false, false);
	}

	private static Crystal placed(String player) {
		return new Crystal(player, true, false);
	}

	private void assertCrystals(int placed, Crystal... crystals) {
		assertTrue(t.countKnown(), "count known");
		assertEquals(placed, t.placed());
		assertEquals(List.of(crystals), t.crystals());
	}

	@Test
	void startsAtNoneWhenThePhaseStartWasSeen() {
		start();
		assertTrue(t.active());
		assertCrystals(0);
	}

	@Test
	void bothCrystalsPickedUpAndPlaced() {
		start();
		assertEquals(Optional.empty(), pick("Steve", 0));
		assertEquals(Optional.empty(), pick("jeb_", 1_000));
		assertCrystals(0, carried("Steve"), carried("jeb_"));
		assertEquals(Optional.empty(), place("jeb_", 4_000));
		assertCrystals(1, carried("Steve"), placed("jeb_"));
		assertEquals(READY, place("Steve", 5_000));
		assertCrystals(2, placed("Steve"), placed("jeb_"));
	}

	@Test
	void sampleThroughTheDungeonTracker() {
		DungeonTracker dungeon = new DungeonTracker();
		dungeon.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)")));
		t.onState(dungeon.state());
		List<Signal> signals = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		long now = 0;
		for (String line : Samples.lines("chat_f7_crystals.txt")) {
			var event = dungeon.onChatLine(line);
			t.onState(dungeon.state());
			t.onChat(event.orElseThrow(), now += 50).ifPresent(signals::add);
			counts.add(t.active() ? t.placed() : -1);
		}
		assertEquals(List.of(0, 0, 0, 1, 1, 2, 2, -1), counts);
		assertEquals(List.of(READY.get()), signals);
	}

	@Test
	void samePlayerCanCarryBoth() {
		start();
		pick("Alex", 0);
		pick("Alex", 3_000);
		assertCrystals(0, carried("Alex"), carried("Alex"));
		assertEquals(Optional.empty(), place("Alex", 5_000));
		assertCrystals(1, placed("Alex"), carried("Alex"));
		assertEquals(READY, place("Alex", 7_000));
		assertCrystals(2, placed("Alex"), placed("Alex"));
	}

	@Test
	void repeatedLinesCountOnce() {
		start();
		pick("Alex", 0);
		pick("Alex", 50);
		assertCrystals(0, carried("Alex"));
		place("Alex", 3_000);
		assertEquals(Optional.empty(), place("Alex", 3_050));
		assertCrystals(1, placed("Alex"));
	}

	@Test
	void placedWithoutAPickupLineStillCounts() {
		start();
		place("Alex", 0);
		assertCrystals(1, placed("Alex"));
		assertEquals(READY, place("jeb_", 2_000));
		assertCrystals(2, placed("Alex"), placed("jeb_"));
	}

	@Test
	void neverMoreThanTwo() {
		start();
		place("Alex", 0);
		place("jeb_", 1_000);
		assertEquals(Optional.empty(), place("Notch", 2_000));
		assertCrystals(2, placed("Alex"), placed("jeb_"));
	}

	@Test
	void aThirdPlayerTakesOverADroppedCrystal() {
		start();
		pick("Alex", 0);
		pick("jeb_", 1_000);
		place("jeb_", 2_000);
		pick("Notch", 5_000);
		assertCrystals(1, carried("Notch"), placed("jeb_"));
		assertEquals(READY, place("Steve", 8_000), "handed over without a pickup line");
		assertCrystals(2, placed("Steve"), placed("jeb_"));
	}

	@Test
	void aDeadCarrierDropsTheirCrystalButNotAPlacedOne() {
		start();
		pick("Alex", 0);
		pick("jeb_", 1_000);
		place("jeb_", 2_000);
		died("jeb_", 3_000);
		died("Alex", 3_000);
		assertCrystals(1, placed("jeb_"));
		assertEquals(Optional.empty(), t.tick(60_000), "nobody carries it, so nobody is late");
	}

	@Test
	void youIsTheLocalPlayer() {
		start();
		pick("Steve", 0);
		died("You", 1_000);
		assertCrystals(0);
		pick("You", 2_000);
		assertCrystals(0, carried("Steve"));
	}

	@Test
	void lateAfterTenSecondsOnce() {
		start();
		pick("Alex", 1_000);
		assertEquals(Optional.empty(), t.tick(10_999));
		int before = t.version();
		assertEquals(Optional.of(new Signal(Kind.NOT_PLACED, "Alex")), t.tick(11_000));
		assertNotEquals(before, t.version(), "the panel has to redraw");
		assertCrystals(0, new Crystal("Alex", false, true));
		assertEquals(Optional.empty(), t.tick(11_050));
		place("Alex", 12_000);
		assertCrystals(1, placed("Alex"));
	}

	@Test
	void notLateOncePlaced() {
		start();
		pick("Alex", 0);
		place("Alex", 9_999);
		assertEquals(Optional.empty(), t.tick(20_000));
	}

	@Test
	void joiningMidPhaseLeavesTheCountUnknown() {
		t.onState(MAXOR);
		assertTrue(t.active());
		assertFalse(t.countKnown());
		place("Alex", 0);
		assertFalse(t.countKnown(), "the other one may have been placed before");
		assertEquals(List.of(placed("Alex")), t.crystals());
		pick("jeb_", 1_000);
		assertCrystals(1, placed("Alex"), carried("jeb_"));
		died("jeb_", 2_000);
		assertCrystals(1, placed("Alex"));
	}

	@Test
	void reconnectingIntoTheBossRoomLeavesTheCountUnknown() {
		start();
		t.onState(DungeonState.OUTSIDE);
		t.onState(CLEARING); // the sidebar is back before Maxor's next line
		t.onState(MAXOR);
		assertTrue(t.active());
		assertFalse(t.countKnown());
	}

	@Test
	void theGamesCountSettlesAnUnknownCount() {
		t.onState(MAXOR);
		assertEquals(Optional.empty(), count(1, 0));
		assertCrystals(1, placed(null));
		assertEquals(READY, count(2, 1_000));
		assertCrystals(2, placed(null), placed(null));
	}

	@Test
	void theGamesCountAloneMarksTheCarrier() {
		start();
		pick("Alex", 0);
		count(1, 3_000);
		assertCrystals(1, placed("Alex"));
		assertEquals(Optional.empty(), t.tick(20_000), "no false warning when there is no placed line");
		pick("jeb_", 20_000);
		assertEquals(READY, count(2, 21_000));
		assertCrystals(2, placed("Alex"), placed("jeb_"));
	}

	@Test
	void countWithTwoCarriersDoesNotGuessWho() {
		start();
		pick("Alex", 0);
		pick("jeb_", 1_000);
		count(1, 3_000);
		assertCrystals(1, placed(null), carried(null));
		assertEquals(Optional.of(new Signal(Kind.NOT_PLACED, null)), t.tick(11_000));
		assertEquals(READY, count(2, 12_000));
		assertCrystals(2, placed("Alex"), placed("jeb_"));
	}

	@Test
	void countAndPlacedLineForTheSameCrystalCountOnce() {
		start();
		pick("Alex", 0);
		pick("jeb_", 1_000);
		count(1, 3_000);
		place("jeb_", 3_000);
		assertCrystals(1, placed("jeb_"), carried("Alex"));
		place("Alex", 5_000);
		count(2, 5_000);
		assertCrystals(2, placed("jeb_"), placed("Alex"));
	}

	@Test
	void aLaterPlacedLineSaysWhoPlacedTheFirst() {
		start();
		pick("Alex", 0);
		pick("jeb_", 1_000);
		count(1, 3_000);
		assertEquals(READY, place("Alex", 6_000));
		assertCrystals(2, placed("jeb_"), placed("Alex"));
	}

	@Test
	void countNamesAnUnseenPlacerFromThePlacedLine() {
		start();
		count(1, 0);
		place("Notch", 0);
		assertCrystals(1, placed("Notch"));
	}

	@Test
	void aPickupAfterBothWerePlacedStartsANewRound() {
		start();
		place("Alex", 0);
		place("jeb_", 1_000);
		pick("Alex", 20_000);
		assertCrystals(0, carried("Alex"));
		place("Alex", 22_000);
		assertEquals(READY, place("jeb_", 23_000));
	}

	@Test
	void aLowerCountStartsANewRound() {
		start();
		place("Alex", 0);
		place("jeb_", 1_000);
		count(1, 20_000);
		assertCrystals(1, placed(null));
	}

	@Test
	void stopsWhenAnotherBossSpeaksOrTheRunEnds() {
		start();
		pick("Alex", 0);
		t.onState(STORM);
		assertFalse(t.active());
		assertTrue(t.crystals().isEmpty());
		assertEquals(Optional.empty(), t.tick(60_000));
		assertEquals(Optional.empty(), place("Alex", 60_000));
		assertTrue(t.crystals().isEmpty());

		CrystalTracker missedStorm = new CrystalTracker(() -> "");
		missedStorm.onState(MAXOR);
		missedStorm.onState(SplitStates.at(F7, RunPhase.END, 400, true, true, BossPhase.MAXOR));
		assertFalse(missedStorm.active());
	}

	@Test
	void leavingAndRequeuingForget() {
		start();
		pick("Alex", 0);
		t.onState(DungeonState.OUTSIDE);
		assertFalse(t.active());
		assertTrue(t.crystals().isEmpty());
		start();
		assertCrystals(0);
		place("Alex", 0);
		t.onState(LOBBY); // direct requeue
		assertFalse(t.active());
		t.onState(STARTED);
		t.onState(CLEARING);
		t.onState(MAXOR);
		assertCrystals(0);
	}

	@Test
	void aNewRunJoinedPartWayDoesNotInheritTheSeenStart() {
		start();
		t.onState(SplitStates.at(SplitStates.M7, RunPhase.CLEARING, 200, true, true)); // another floor, no world change
		t.onState(SplitStates.boss(SplitStates.M7, 240, BossPhase.MAXOR));
		assertTrue(t.active());
		assertFalse(t.countKnown());
	}

	@Test
	void linesOutsideThePhaseAreIgnored() {
		t.onState(LOBBY);
		t.onState(STARTED);
		t.onState(CLEARING);
		pick("Alex", 0);
		t.onState(MAXOR);
		assertCrystals(0);
	}

	@Test
	void unchangedReadsReturnTheSameList() {
		start();
		pick("Alex", 0);
		int version = t.version();
		assertSame(t.crystals(), t.crystals());
		t.tick(1_000);
		t.onState(MAXOR);
		assertEquals(version, t.version());
	}

	@Test
	void twoCrystalsLateAtOnceAreOneSignal() {
		start();
		pick("Alex", 1_000);
		pick("Notch", 1_020);
		assertEquals(Optional.of(new Signal(Kind.NOT_PLACED, "Alex")), t.tick(11_020));
		assertCrystals(0, new Crystal("Alex", false, true), new Crystal("Notch", false, true));
		assertEquals(Optional.empty(), t.tick(11_070));
	}

	/** Rejoining shows the sidebar before its time line is there, which looks like the lobby for a moment. */
	@Test
	void aLobbyFollowedByARunUnderWayWasNone() {
		t.onState(LOBBY);
		t.onState(CLEARING);
		t.onState(MAXOR);
		assertFalse(t.countKnown());
	}
}
