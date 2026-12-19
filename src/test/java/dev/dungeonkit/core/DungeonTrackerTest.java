package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.dungeon.StateReport;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class DungeonTrackerTest {
	private static ScoreboardParser.Info board(String... lines) {
		return ScoreboardParser.parse("SKYBLOCK", List.of(lines));
	}

	private static TabListParser.Info tab(String... lines) {
		return TabListParser.parse(List.of(lines));
	}

	@Test
	void fullRunWalksThroughEveryPhase() {
		DungeonTracker t = new DungeonTracker();
		t.setLocalPlayer("Steve");
		assertEquals(RunPhase.NONE, t.state().phase());

		assertTrue(t.onScoreboard(board("The Catacombs (F7)", "Cleared: 0% (0)")));
		assertEquals(RunPhase.LOBBY, t.state().phase());
		assertEquals(Optional.of(new Floor(false, 7)), t.state().floor());

		t.onTabList(TabListParser.parse(Samples.lines("tab_f7_clearing.txt")));
		assertEquals(Optional.of(DungeonClass.MAGE), t.state().localClass());
		assertEquals(5, t.state().party().size());

		for (String line : Samples.lines("chat_run.txt")) {
			t.onChatLine(line);
			if (line.contains("Mort")) assertEquals(RunPhase.CLEARING, t.state().phase());
		}
		DungeonState s = t.state();
		assertEquals(RunPhase.END, s.phase());
		assertEquals(1, s.witherKeysPicked(), "one key with three lines");
		assertTrue(s.bloodOpened());
		assertTrue(s.bloodCleared());
		assertEquals(Optional.of("Maxor"), s.boss(), "boss is the first speaker, not later ones");
		assertEquals(OptionalInt.of(301), s.score());
		assertEquals(Optional.of("S+"), s.scoreRank());
		assertTrue(s.mimicKilled(), "Steve's call");
	}

	@Test
	void reconnectMidRunGoesStraightToClearing() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F5)", "Time Elapsed: 04m 10s", "Cleared: 60% (80)"));
		assertEquals(RunPhase.CLEARING, t.state().phase());
		assertEquals(OptionalInt.of(250), t.state().elapsedSeconds());
	}

	@Test
	void bossLinesOutsideDungeonsAreIgnored() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("⏣ Village"));
		assertFalse(t.onChatLine("[BOSS] Kuudra: hello").isEmpty(), "parser still reports it");
		assertEquals(RunPhase.NONE, t.state().phase());
		assertTrue(t.state().inSkyblock());
		assertFalse(t.state().inDungeon());
	}

	@Test
	void leavingTheDungeonResets() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F1)", "Time Elapsed: 10s"));
		t.onChatLine("The BLOOD DOOR has been opened!");
		assertTrue(t.state().bloodOpened());
		t.onScoreboard(board("⏣ Dungeon Hub"));
		assertTrue(ticks(t, DungeonTracker.EXIT_TICKS));
		assertFalse(t.state().inDungeon());
		assertFalse(t.state().bloodOpened());
		assertEquals(RunPhase.NONE, t.state().phase());
	}

	/** Whether any of {@code n} ticks changed the state. */
	private static boolean ticks(DungeonTracker t, int n) {
		boolean changed = false;
		for (int i = 0; i < n; i++) changed |= t.onTick();
		return changed;
	}

	@Test
	void aSidebarWithoutTheDungeonEndsTheRunOnlyAfterTwoSeconds() {
		DungeonTracker t = clearing("F7");
		DungeonState run = t.state();
		assertFalse(t.onScoreboard(board("⏣ Dungeon Hub")));
		assertFalse(ticks(t, 39));
		assertEquals(run, t.state());
		assertTrue(t.onTick(), "40 ticks are 2 s");
		assertFalse(t.state().inDungeon());
		assertTrue(t.state().inSkyblock());
		assertFalse(ticks(t, 100), "left once");
	}

	@Test
	void moreSidebarsWithoutTheDungeonDoNotStartTheWaitAgain() {
		DungeonTracker t = clearing("F7");
		t.onScoreboard(board("⏣ Dungeon Hub"));
		ticks(t, 30);
		t.onScoreboard(board("⏣ Dungeon Hub", "Purse: 10"));
		assertTrue(ticks(t, 10));
		assertFalse(t.state().inDungeon());
	}

	@Test
	void eachGapHasItsOwnTwoSeconds() {
		DungeonTracker t = clearing("F7");
		for (int i = 0; i < 3; i++) {
			t.onScoreboard(board("⏣ Dungeon Hub"));
			assertFalse(ticks(t, 30));
			t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 10m 00s"));
			assertFalse(ticks(t, 100), "back in the dungeon nothing counts down");
		}
		assertTrue(t.state().inDungeon());
	}

	@Test
	void leavingSkyblockWaitsToo() {
		DungeonTracker t = clearing("F7");
		assertFalse(t.onScoreboard(ScoreboardParser.parse("", List.of())));
		assertTrue(t.state().inSkyblock());
		assertTrue(ticks(t, DungeonTracker.EXIT_TICKS));
		assertEquals(DungeonState.OUTSIDE, t.state());
	}

	@Test
	void whereTheRunEndedIsTheLatestSidebar() {
		DungeonTracker t = clearing("F7");
		t.onScoreboard(ScoreboardParser.parse("", List.of()));
		t.onScoreboard(board("⏣ Dungeon Hub"));
		ticks(t, DungeonTracker.EXIT_TICKS);
		assertTrue(t.state().inSkyblock());
	}

	@Test
	void outsideADungeonTheSidebarCountsAtOnce() {
		DungeonTracker t = new DungeonTracker();
		assertTrue(t.onScoreboard(board("⏣ Village")));
		assertTrue(t.onScoreboard(ScoreboardParser.parse("LOBBY", List.of())));
		assertEquals(DungeonState.OUTSIDE, t.state());
	}

	@Test
	void aWorldChangeInAGapEndsTheRunAtOnceAndTheWaitWithIt() {
		DungeonTracker t = clearing("F7");
		t.onScoreboard(board("⏣ Dungeon Hub"));
		assertTrue(t.onWorldChange());
		t.onScoreboard(board("The Catacombs (F7)"));
		assertFalse(ticks(t, 100), "the old wait must not end the new run");
		assertTrue(t.state().inDungeon());
	}

	@Test
	void deathsAreCountedOnThroughAGap() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine(MORT);
		t.onScoreboard(board("⏣ Dungeon Hub"));
		t.onChatLine("☠ jeb_ was killed by Wither Skeleton and became a ghost.");
		t.onTabList(tab("Crypts: 3"));
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 20s"));
		assertEquals(OptionalInt.of(1), t.state().deaths());
		assertEquals(OptionalInt.of(3), t.state().crypts());
	}

	@Test
	void onlyAnEarlierTimeAfterAGapIsAnotherRun() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 05m 00s"));
		ScoreboardParser.Info earlier = board("The Catacombs (F7)", "Time Elapsed: 04m 59s");
		assertFalse(t.backInAnotherRun(earlier), "no gap");
		t.onScoreboard(board("⏣ Dungeon Hub"));
		assertTrue(t.backInAnotherRun(earlier));
		assertFalse(t.backInAnotherRun(board("The Catacombs (F7)", "Time Elapsed: 05m 00s")));
		assertFalse(t.backInAnotherRun(board("The Catacombs (F7)")), "a time not shown yet says nothing");
		assertFalse(t.backInAnotherRun(board("⏣ Dungeon Hub")));
	}

	@Test
	void worldChangeResetsEverything() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (M7)"));
		assertTrue(t.onWorldChange());
		assertEquals(DungeonState.OUTSIDE, t.state());
		assertFalse(t.onWorldChange(), "second reset changes nothing");
	}

	@Test
	void floorChangeWithoutWorldChangeStartsFresh() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F6)", "Time Elapsed: 05m 00s"));
		t.onChatLine("A Wither Key was picked up!");
		assertEquals(1, t.state().witherKeysPicked());
		t.onScoreboard(board("The Catacombs (F7)"));
		assertEquals(0, t.state().witherKeysPicked());
		assertEquals(RunPhase.LOBBY, t.state().phase());
	}

	/** The sidebar counts the blood room a moment after the Watcher's last line. */
	@Test
	void theBloodRoomCountsWithTheNextClearedPercentage() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 00s", "Cleared: 80% (1)"));
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 01s", "Cleared: 83% (1)"));
		assertFalse(t.state().bloodRoomCounted(), "another room, before the Watcher is done");
		t.onChatLine("[BOSS] The Watcher: You have proven yourself. You may pass.");
		assertTrue(t.state().bloodCleared());
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 02s", "Cleared: 83% (1)"));
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 03s"));
		assertFalse(t.state().bloodRoomCounted());
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 04s", "Cleared: 86% (1)"));
		assertTrue(t.state().bloodRoomCounted());
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 05s", "Cleared: 86% (1)"));
		assertTrue(t.state().bloodRoomCounted(), "and stays counted");
		t.onScoreboard(board("The Catacombs (F6)"));
		assertFalse(t.state().bloodRoomCounted(), "new run");
	}

	/** The first percentage ever seen is no change, so it says nothing about the blood room. */
	@Test
	void theFirstClearedPercentageDoesNotCountTheBloodRoom() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 00s"));
		t.onChatLine("[BOSS] The Watcher: You have proven yourself. You may pass.");
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 03m 01s", "Cleared: 83% (1)"));
		assertFalse(t.state().bloodRoomCounted());
	}

	@Test
	void completedRoomsStayWhenTheTabLeavesThemOut() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onTabList(tab("Completed Rooms: 12"));
		t.onTabList(tab("Crypts: 3"));
		assertEquals(OptionalInt.of(12), t.state().completedRooms());
		t.onScoreboard(board("The Catacombs (F6)"));
		assertEquals(OptionalInt.empty(), t.state().completedRooms());
	}

	@Test
	void localClassSurvivesDeath() {
		DungeonTracker t = new DungeonTracker();
		t.setLocalPlayer("steve");
		t.onScoreboard(board("The Catacombs (F3)"));
		t.onTabList(tab("[10] Steve (Archer 20)"));
		assertEquals(Optional.of(DungeonClass.ARCHER), t.state().localClass());
		t.onTabList(tab("[10] Steve (DEAD)"));
		assertEquals(Optional.of(DungeonClass.ARCHER), t.state().localClass());
		assertTrue(t.state().party().get(0).dead());
	}

	@Test
	void tabIgnoredOutsideDungeon() {
		DungeonTracker t = new DungeonTracker();
		assertFalse(t.onTabList(tab("[10] Steve (Archer 20)", "Crypts: 3")));
		assertEquals(DungeonState.OUTSIDE, t.state());
	}

	@Test
	void missingTabStatsKeepLastKnownValues() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F2)"));
		t.onTabList(tab("Crypts: 4", "Secrets Found: 10"));
		t.onTabList(tab("[1] Steve (Tank 5)"));
		assertEquals(OptionalInt.of(4), t.state().crypts());
		assertEquals(OptionalInt.of(10), t.state().secretsFound());
	}

	@Test
	void mortBeforeSidebarStillStartsRun() {
		DungeonTracker t = new DungeonTracker();
		t.onChatLine("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
		assertEquals(RunPhase.CLEARING, t.state().phase());
		assertTrue(t.state().inDungeon());
		t.onScoreboard(board("The Catacombs (F4)", "Time Elapsed: 01s"));
		assertEquals(RunPhase.CLEARING, t.state().phase());
		assertEquals(Optional.of(new Floor(false, 4)), t.state().floor());
	}

	@Test
	void bossDialogueAfterEndDoesNotReopenBoss() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F1)", "Time Elapsed: 10s"));
		t.onChatLine("Team Score: 270 (S)");
		t.onChatLine("[BOSS] Bonzo: Oh noes, you got me.. what ever will I do?!");
		assertEquals(RunPhase.END, t.state().phase());
	}

	@Test
	void deathsAndUnchangedInputReportNoChange() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F1)"));
		assertFalse(t.onScoreboard(board("The Catacombs (F1)")));
		t.onChatLine(" ☠ Steve died and became a ghost.");
		assertEquals(RunPhase.LOBBY, t.state().phase());
	}

	// Floor-aware boss entry. Boss names are written from memory: # synthetic until captured.

	private static DungeonTracker clearing(String floor) {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (" + floor + ")", "Time Elapsed: 01m 10s"));
		assertEquals(RunPhase.CLEARING, t.state().phase());
		return t;
	}

	@Test
	void strayBossSpeakerDoesNotEnterBossOnAKnownFloor() {
		DungeonTracker t = clearing("F1");
		t.onChatLine("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
		assertEquals(RunPhase.CLEARING, t.state().phase(), "Maxor is not F1's boss");
		assertEquals(Optional.empty(), t.state().boss());
		t.onChatLine("[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.");
		assertEquals(RunPhase.BOSS, t.state().phase());
		assertEquals(Optional.of("Bonzo"), t.state().boss());
	}

	@Test
	void everyFloorEntersBossOnItsOwnBoss() {
		String[][] cases = {{"F1", "Bonzo"}, {"F2", "Scarf"}, {"F3", "The Professor"}, {"F4", "Thorn"},
				{"F5", "Livid"}, {"F6", "Sadan"}, {"F7", "Maxor"}, {"M1", "Bonzo"}, {"M6", "Sadan"}, {"M7", "Maxor"}};
		for (String[] c : cases) {
			DungeonTracker t = clearing(c[0]);
			t.onChatLine("§c[BOSS] " + c[1] + "§r§f: hello");
			assertEquals(RunPhase.BOSS, t.state().phase(), c[0] + " / " + c[1]);
		}
	}

	@Test
	void unknownFloorFallsBackToAnyNonWatcherBoss() {
		DungeonTracker t = new DungeonTracker();
		t.onChatLine("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
		assertEquals(Optional.empty(), t.state().floor());
		t.onChatLine("[BOSS] The Watcher: Things feel a little more roomy now, eh?");
		assertEquals(RunPhase.CLEARING, t.state().phase());
		t.onChatLine("[BOSS] Sadan: So you made it all the way here.");
		assertEquals(RunPhase.BOSS, t.state().phase());
	}

	@Test
	void entranceHasNoBossListSoFallbackApplies() {
		DungeonTracker t = clearing("E");
		t.onChatLine("[BOSS] The Watcher: You have proven yourself. You may pass.");
		assertEquals(RunPhase.CLEARING, t.state().phase(), "the Watcher is never boss entry");
		assertTrue(t.state().bloodCleared());
	}

	@Test
	void laterF7BossesKeepTheFirstSpeaker() {
		DungeonTracker t = clearing("M7");
		t.onChatLine("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
		t.onChatLine("[BOSS] Wither King: You... again?");
		assertEquals(Optional.of("Maxor"), t.state().boss());
	}

	@Test
	void bossPhaseFollowsEachFloorSevenBoss() {
		DungeonTracker t = clearing("M7");
		assertEquals(Optional.empty(), t.state().bossPhase());
		for (BossPhase p : BossPhase.values()) {
			t.onChatLine("[BOSS] " + p.speaker() + ": hello");
			assertEquals(Optional.of(p), t.state().bossPhase());
		}
		assertEquals(Optional.of("Maxor"), t.state().boss());
	}

	@Test
	void lateLineFromAnEarlierBossDoesNotMoveThePhaseBack() {
		DungeonTracker t = clearing("F7");
		t.onChatLine("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
		t.onChatLine("[BOSS] Goldor: Who dares trespass into my domain?");
		t.onChatLine("[BOSS] Storm: late");
		assertEquals(Optional.of(BossPhase.GOLDOR), t.state().bossPhase());
	}

	@Test
	void bossesOfOtherFloorsSetNoPhase() {
		DungeonTracker f6 = clearing("F6");
		f6.onChatLine("[BOSS] Sadan: So you made it all the way here.");
		f6.onChatLine("[BOSS] Necron: hello");
		assertEquals(Optional.empty(), f6.state().bossPhase());
		DungeonTracker f7 = clearing("F7");
		f7.onChatLine("[BOSS] Necron: hello");
		f7.onChatLine("[BOSS] Wither King: hello");
		assertEquals(Optional.of(BossPhase.NECRON), f7.state().bossPhase(), "the Wither King is M7 only");
	}

	@Test
	void bossPhaseIsForgottenWithTheRunAndFrozenAtItsEnd() {
		DungeonTracker t = clearing("F7");
		t.onChatLine("[BOSS] Storm: hello");
		t.onChatLine("Team Score: 270 (S)");
		t.onChatLine("[BOSS] Necron: hello");
		assertEquals(Optional.of(BossPhase.STORM), t.state().bossPhase());
		t.onWorldChange();
		assertEquals(Optional.empty(), t.state().bossPhase());
	}

	@Test
	void reconnectIntoTheSameInstanceKeepsFloorAndResumesClearing() {
		DungeonTracker t = clearing("M3");
		t.onChatLine("The BLOOD DOOR has been opened!");
		t.onWorldChange();
		assertFalse(t.state().inDungeon());
		t.onScoreboard(board("The Catacombs (M3)", "Time Elapsed: 05m 00s"));
		assertEquals(RunPhase.CLEARING, t.state().phase());
		assertEquals(Floor.parse("M3"), t.state().floor());
		t.onChatLine("[BOSS] The Professor: I was burdened with terrible news recently...");
		assertEquals(RunPhase.BOSS, t.state().phase());
	}

	@Test
	void sidebarJunkAroundTheFloorCodeStillParses() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board(" §7⏣ §cThe Catac\uD83C\uDF82§combs §7(M5\u200B)", "Time Elapsed: §a1h 02m 03s"));
		assertEquals(Floor.parse("M5"), t.state().floor());
		assertEquals(OptionalInt.of(3723), t.state().elapsedSeconds());
	}

	// Facts other dungeon mods agree on

	private static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
	private static final String WITHER_HINT =
			"RIGHT CLICK on a WITHER door to open it. This key can only be used to open 1 door!";

	@Test
	void deathsAreCountedFromChatWhenTheTabListHasNone() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		assertEquals(OptionalInt.empty(), t.state().deaths());
		t.onChatLine(MORT);
		assertEquals(OptionalInt.of(0), t.state().deaths());
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		t.onChatLine(" ☠ You were killed by a Zombie and became a ghost.");
		t.onTabList(tab("Crypts: 3"));
		assertEquals(OptionalInt.of(2), t.state().deaths());
	}

	@Test
	void theTabListsDeathCountWinsOverChat() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine(MORT);
		t.onTabList(tab("Team Deaths: 1"));
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		assertEquals(OptionalInt.of(1), t.state().deaths(), "the tab list will say 2 itself");
	}

	@Test
	void deathsStayUnknownAfterJoiningLate() {
		DungeonTracker t = clearing("F7");
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		assertEquals(OptionalInt.empty(), t.state().deaths(), "there may have been others before");
	}

	@Test
	void theNextRunCountsDeathsFromChatAgain() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onTabList(tab("Team Deaths: 4"));
		t.onWorldChange();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine(MORT);
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		assertEquals(OptionalInt.of(1), t.state().deaths());
	}

	@Test
	void anotherFloorCountsDeathsFromChatAgain() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onTabList(tab("Team Deaths: 4"));
		t.onScoreboard(board("The Catacombs (F6)"));
		t.onChatLine(MORT);
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		assertEquals(OptionalInt.of(1), t.state().deaths(), "no world change was seen in between");
	}

	@Test
	void mortsLineKeepsDeathsAlreadyKnown() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onTabList(tab("Team Deaths: 1"));
		t.onChatLine(MORT);
		assertEquals(OptionalInt.of(1), t.state().deaths());
	}

	@Test
	void deathsAfterTheEndDoNotCount() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine(MORT);
		t.onChatLine("The Catacombs - Floor VII");
		assertEquals(RunPhase.END, t.state().phase());
		t.onChatLine(" ☠ Steve was killed by a Zombie.");
		assertEquals(OptionalInt.of(0), t.state().deaths(), "the score is already fixed");
	}

	@Test
	void aKeyCountsOnceHoweverManyLinesItHas() {
		DungeonTracker t = clearing("F7");
		t.onChatLine(WITHER_HINT);
		assertEquals(1, t.state().witherKeysPicked(), "the only line");
		t.onChatLine("Steve has obtained Wither Key!");
		assertEquals(1, t.state().witherKeysPicked(), "the same key");
		t.onChatLine("Steve has obtained Wither Key!");
		assertEquals(2, t.state().witherKeysPicked());
		t.onChatLine(WITHER_HINT);
		assertEquals(2, t.state().witherKeysPicked(), "in either order");
		t.onWorldChange();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine(WITHER_HINT);
		assertEquals(1, t.state().witherKeysPicked(), "counted anew in the next run");
	}

	@Test
	void namelessKeyLinesAreCountedAnewInTheNextRun() {
		DungeonTracker t = clearing("F7");
		t.onChatLine("A Wither Key was picked up!");
		t.onChatLine("A Wither Key was picked up!");
		assertEquals(2, t.state().witherKeysPicked());
		t.onWorldChange();
		t.onScoreboard(board("The Catacombs (F7)"));
		t.onChatLine("A Wither Key was picked up!");
		assertEquals(1, t.state().witherKeysPicked());
	}

	@Test
	void theBloodDoorLineIsTheBloodKey() {
		DungeonTracker t = clearing("F7");
		t.onChatLine("RIGHT CLICK on the BLOOD DOOR to open it. This key can only be used to open 1 door!");
		assertTrue(t.state().bloodKeyPicked());
		assertEquals(0, t.state().witherKeysPicked());
	}

	@Test
	void theWitherKingsBossBarStartsHisPhase() {
		DungeonTracker t = clearing("M7");
		t.onChatLine("[BOSS] Necron: hello");
		assertFalse(t.onBossBar("Necron"));
		assertTrue(t.onBossBar("﴾ Wither King ﴿"));
		assertEquals(Optional.of(BossPhase.WITHER_KING), t.state().bossPhase());
		assertFalse(t.onBossBar("﴾ Wither King ﴿"), "posted at every poll");
	}

	@Test
	void theWitherKingsBossBarMeansNothingElsewhere() {
		DungeonTracker f7 = clearing("F7");
		assertFalse(f7.onBossBar("Wither King"));
		DungeonTracker unknown = new DungeonTracker();
		unknown.onChatLine(MORT);
		assertFalse(unknown.onBossBar("Wither King"));
		assertFalse(new DungeonTracker().onBossBar("Wither King"));
	}

	/** A lost run has a score screen too; only "Defeated" says it was won, and the lines after it don't take that back. */
	@Test
	void onlyDefeatedWinsTheRun() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 5m 00s")));
		t.onChatLine("The Catacombs - Floor VII");
		assertEquals(RunPhase.END, t.state().phase());
		assertFalse(t.state().won());
		assertTrue(StateReport.rows(t.state()).contains(new StateReport.Row("Boss", "not defeated")));
		t.onChatLine("☠ Defeated Maxor, Storm, Goldor, and Necron in 05m 00s");
		t.onChatLine("Team Score: 301 (S+)");
		assertTrue(t.state().won());
		assertTrue(StateReport.rows(t.state()).contains(new StateReport.Row("Boss", "defeated")));
		t.onWorldChange();
		assertFalse(t.state().won());
	}

	private static final String MIMIC_CALL = "Party > [MVP+] Steve: Mimic Killed!";

	@Test
	void aMimicCallCountsOnFloorsWithAMimic() {
		for (String floor : List.of("F6", "F7", "M6", "M7")) {
			DungeonTracker t = clearing(floor);
			assertFalse(t.state().mimicKilled());
			t.onChatLine(MIMIC_CALL);
			assertTrue(t.state().mimicKilled(), floor);
			t.onChatLine(MIMIC_CALL);
			assertTrue(t.state().mimicKilled(), "a second call changes nothing on " + floor);
		}
	}

	@Test
	void aMimicCallOnAFloorWithoutOneCountsNothing() {
		for (String floor : List.of("E", "F5", "M5")) {
			DungeonTracker t = clearing(floor);
			t.onChatLine(MIMIC_CALL);
			assertFalse(t.state().mimicKilled(), floor);
		}
	}

	@Test
	void aMimicCallWithTheFloorUnknownCounts() {
		DungeonTracker t = new DungeonTracker();
		t.onChatLine("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
		assertEquals(RunPhase.CLEARING, t.state().phase());
		t.onChatLine(MIMIC_CALL);
		assertTrue(t.state().mimicKilled());
	}

	@Test
	void aMimicCallOutsideTheRunCountsNothing() {
		DungeonTracker lobby = new DungeonTracker();
		lobby.onScoreboard(board("The Catacombs (F7)", "Cleared: 0% (0)"));
		assertEquals(RunPhase.LOBBY, lobby.state().phase());
		lobby.onChatLine(MIMIC_CALL);
		assertFalse(lobby.state().mimicKilled(), "before Mort's line");

		DungeonTracker hub = new DungeonTracker();
		hub.onScoreboard(board("⏣ Village"));
		hub.onChatLine(MIMIC_CALL);
		assertFalse(hub.state().mimicKilled(), "outside a dungeon");
	}

	/** Joined again part-way: whether the Mimic died before is not known, so it isn't counted. */
	@Test
	void aRejoinForgetsTheMimic() {
		DungeonTracker t = clearing("F7");
		t.onChatLine(MIMIC_CALL);
		t.onWorldChange();
		assertFalse(t.state().mimicKilled());
		t.onScoreboard(board("The Catacombs (F7)", "Time Elapsed: 02m 10s", "Cleared: 30% (40)"));
		assertEquals(RunPhase.CLEARING, t.state().phase());
		assertFalse(t.state().mimicKilled());
	}

	@Test
	void theMimicStaysThroughTheBossAndAnotherFloorForgetsIt() {
		DungeonTracker t = clearing("F7");
		t.onChatLine(MIMIC_CALL);
		t.onChatLine("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
		assertEquals(RunPhase.BOSS, t.state().phase());
		assertTrue(t.state().mimicKilled());
		t.onScoreboard(board("The Catacombs (F6)", "Time Elapsed: 00m 05s", "Cleared: 0% (0)"));
		assertFalse(t.state().mimicKilled(), "a new instance");
	}
}
