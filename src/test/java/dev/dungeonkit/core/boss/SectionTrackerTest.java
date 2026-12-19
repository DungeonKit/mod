package dev.dungeonkit.core.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.boss.SectionTracker.Gate;
import dev.dungeonkit.core.boss.SectionTracker.Task;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatEvent.TaskKind;
import dev.dungeonkit.core.splits.SplitStates;
import java.util.List;
import org.junit.jupiter.api.Test;

class SectionTrackerTest {
	private static final DungeonState GOLDOR = SplitStates.boss(SplitStates.F7, 300, BossPhase.GOLDOR);
	private static final DungeonState STORM = SplitStates.boss(SplitStates.F7, 250, BossPhase.STORM);

	private final SectionTracker t = new SectionTracker();
	private long clock = 100_000;

	private void witnessed() {
		t.onState(STORM);
		t.onState(GOLDOR);
	}

	/** A line long after the one before. */
	private void say(ChatEvent e) {
		clock += 5_000;
		t.onChat(e, clock);
	}

	/** The same line again, as a subtitle a moment later. */
	private void again(ChatEvent e) {
		t.onChat(e, clock + 50);
	}

	private static ChatEvent task(String player, int done, int total) {
		return new ChatEvent.SectionTask(player, TaskKind.TERMINAL, done, total);
	}

	private void tasks(int from, int to, int total) {
		for (int i = from; i <= to; i++) say(task("Steve", i, total));
	}

	private void is(int done, int total, Gate gate) {
		assertEquals(done + "/" + total + " " + gate, t.done() + "/" + t.total() + " " + t.gate());
	}

	@Test
	void onlyGoldorsPhaseCounts() {
		assertFalse(t.active());
		t.onState(STORM);
		say(task("Steve", 1, 7));
		assertFalse(t.active());
		t.onState(GOLDOR);
		assertTrue(t.active());
		is(0, 7, Gate.NONE);
		t.onState(SplitStates.boss(SplitStates.F7, 400, BossPhase.NECRON));
		assertFalse(t.active());
	}

	@Test
	void tasksCountWithWhoDidThem() {
		witnessed();
		say(new ChatEvent.SectionTask("Steve", TaskKind.TERMINAL, 1, 7));
		say(new ChatEvent.SectionTask("jeb_", TaskKind.DEVICE, 2, 7));
		is(2, 7, Gate.NONE);
		assertEquals(List.of(new Task("Steve", TaskKind.TERMINAL), new Task("jeb_", TaskKind.DEVICE)), t.tasks());
	}

	@Test
	void chatAndSubtitleAreOneTask() {
		witnessed();
		say(task("Steve", 1, 7));
		again(task("Steve", 1, 7));
		is(1, 7, Gate.NONE);
		assertEquals(1, t.tasks().size());
	}

	@Test
	void twoTasksInOneMomentMayRepeatInAnyOrder() {
		witnessed();
		say(task("Steve", 1, 7));
		again(task("Alex", 2, 7));
		again(task("Steve", 1, 7));
		again(task("Alex", 2, 7));
		is(2, 7, Gate.NONE);
		assertEquals(2, t.tasks().size());
	}

	@Test
	void allFourSectionsOfAWitnessedPhase() {
		witnessed();
		tasks(1, 7, 7);
		is(7, 7, Gate.CLOSED);
		say(new ChatEvent.GateOpening());
		is(7, 7, Gate.OPENING);
		say(new ChatEvent.GateDestroyed());
		is(0, 8, Gate.NONE);
		assertEquals(List.of(), t.tasks());
		tasks(1, 8, 8);
		say(new ChatEvent.GateDestroyed());
		is(0, 7, Gate.NONE);
		tasks(1, 7, 7);
		say(new ChatEvent.GateDestroyed());
		is(0, 7, Gate.NONE);
		tasks(1, 7, 7);
		is(7, 7, Gate.NONE);
		assertTrue(t.active(), "until the core opens");
		say(new ChatEvent.CoreOpening());
		assertFalse(t.active());
		t.onState(SplitStates.boss(SplitStates.F7, 390, BossPhase.GOLDOR));
		assertFalse(t.active(), "Goldor is still alive, but the sections are over");
	}

	@Test
	void aGateDestroyedEarlyEndsTheSectionWithItsLastTask() {
		witnessed();
		tasks(1, 3, 7);
		say(new ChatEvent.GateDestroyed());
		is(3, 7, Gate.NONE);
		tasks(4, 6, 7);
		is(6, 7, Gate.NONE);
		tasks(7, 7, 7);
		is(0, 8, Gate.NONE);
	}

	@Test
	void theLastTaskRepeatedAfterTheSectionEndedIsNotTheNextSection() {
		witnessed();
		say(new ChatEvent.GateDestroyed());
		tasks(1, 7, 7);
		again(task("Steve", 7, 7));
		is(0, 8, Gate.NONE);
	}

	@Test
	void theGateRepeatedAfterTheSectionEndedIsNotTheNextGate() {
		witnessed();
		tasks(1, 7, 7);
		say(new ChatEvent.GateDestroyed());
		again(new ChatEvent.GateDestroyed());
		tasks(1, 8, 8);
		is(8, 8, Gate.CLOSED);
	}

	@Test
	void joinedPartWayIsUnknownUntilTheGameSaysACount() {
		t.onState(GOLDOR);
		assertTrue(t.active());
		is(0, 0, Gate.NONE);
		say(task("Steve", 4, 7));
		is(4, 7, Gate.NONE);
		assertEquals(1, t.tasks().size());
		tasks(5, 7, 7);
		is(7, 7, Gate.NONE); // the gate may be gone already, and the fourth section has none
		say(new ChatEvent.GateOpening());
		is(7, 7, Gate.OPENING);
		say(new ChatEvent.GateDestroyed());
		is(0, 0, Gate.NONE);
	}

	@Test
	void hearingGoldorInTheMiddleOfTheRunAfterRejoiningIsNotTheStart() {
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 320, true, true));
		t.onState(GOLDOR);
		is(0, 0, Gate.NONE);
	}

	@Test
	void aRunSeenFromItsLobbyKnowsTheFirstSection() {
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 0, false, false));
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 100, true, true));
		t.onState(GOLDOR);
		is(0, 7, Gate.NONE);
	}

	@Test
	void eightTasksAreTheSecondSection() {
		t.onState(GOLDOR);
		tasks(6, 8, 8);
		is(8, 8, Gate.NONE); // it may have fallen before we came
		say(new ChatEvent.GateDestroyed());
		is(0, 7, Gate.NONE);
	}

	@Test
	void aJumpTakesTheGamesCount() {
		witnessed();
		tasks(1, 2, 7);
		say(task("Alex", 5, 7));
		is(5, 7, Gate.NONE);
		assertEquals(3, t.tasks().size(), "only the ones that were seen");
	}

	@Test
	void aCountThatFallsIsTheNextSection() {
		witnessed();
		tasks(1, 7, 7);
		say(task("Alex", 1, 8)); // the gate's line was missed
		is(1, 8, Gate.NONE);
		assertEquals(List.of(new Task("Alex", TaskKind.TERMINAL)), t.tasks());
		tasks(2, 8, 8);
		say(task("Alex", 2, 7));
		is(2, 7, Gate.NONE);
		tasks(3, 7, 7);
		say(task("Alex", 1, 7));
		is(1, 7, Gate.NONE);
		tasks(2, 7, 7);
		is(7, 7, Gate.NONE); // the fourth, which has no gate
		say(task("Alex", 1, 7));
		is(1, 7, Gate.NONE); // there is no fifth: which one it is isn't known any more
	}

	@Test
	void anotherTotalIsTheNextSectionEvenWithAHigherCount() {
		witnessed();
		tasks(1, 1, 7);
		say(task("Alex", 3, 8));
		is(3, 8, Gate.NONE);
		assertEquals(1, t.tasks().size());
	}

	@Test
	void theGamesTotalWinsOverOurs() {
		witnessed();
		say(task("Steve", 1, 5));
		is(1, 5, Gate.NONE);
		tasks(2, 5, 5);
		is(5, 5, Gate.CLOSED); // still the first section
		say(new ChatEvent.GateDestroyed());
		is(0, 8, Gate.NONE);
	}

	@Test
	void aSecondSectionWithoutEightTasksIsNotTheSecond() {
		witnessed();
		tasks(1, 7, 7);
		say(new ChatEvent.GateDestroyed());
		tasks(1, 7, 7);
		is(7, 7, Gate.NONE);
		say(new ChatEvent.GateDestroyed());
		is(0, 0, Gate.NONE);
	}

	@Test
	void aGateThatFellBeforeTheFirstCountStillCounts() {
		t.onState(GOLDOR);
		say(new ChatEvent.GateDestroyed());
		tasks(6, 6, 7);
		is(6, 7, Gate.NONE);
		tasks(7, 7, 7);
		is(0, 0, Gate.NONE);
	}

	@Test
	void rejoiningForgetsThatTheStartWasSeen() {
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		t.onState(GOLDOR);
		t.onState(DungeonState.OUTSIDE);
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 320, true, true));
		t.onState(GOLDOR);
		is(0, 0, Gate.NONE);
	}

	@Test
	void leavingOrANewRunForgetsEverything() {
		witnessed();
		tasks(1, 2, 7);
		t.onState(null);
		assertFalse(t.active());
		t.onState(GOLDOR);
		is(0, 0, Gate.NONE);
		say(new ChatEvent.CoreOpening());
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		t.onState(STORM);
		t.onState(GOLDOR);
		assertTrue(t.active(), "the core of the last run");
		is(0, 7, Gate.NONE);
	}

	@Test
	void versionMovesOnlyWithWhatCanBeRead() {
		witnessed();
		say(task("Steve", 1, 7));
		int v = t.version();
		List<Task> tasks = t.tasks();
		again(task("Steve", 1, 7));
		t.onState(GOLDOR);
		say(new ChatEvent.CrystalsActive(1));
		assertEquals(v, t.version());
		assertSame(tasks, t.tasks());
		say(task("Steve", 2, 7));
		assertNotEquals(v, t.version());
	}

	/** Rejoining shows the sidebar before its time line is there, which looks like the lobby for a moment. */
	@Test
	void aLobbyFollowedByARunUnderWayWasNone() {
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		t.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 290, true, true));
		t.onState(GOLDOR);
		assertEquals(0, t.total(), "no telling which section this is");
	}
}
