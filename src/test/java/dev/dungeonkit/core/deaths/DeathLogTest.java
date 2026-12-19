package dev.dungeonkit.core.deaths;

import static dev.dungeonkit.core.deaths.RunStates.state;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.deaths.DeathLog.Death;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class DeathLogTest {
	String local = "Steve";
	final DeathLog log = new DeathLog(() -> local);

	void die(String player, String cause) {
		log.onChat(new ChatEvent.PlayerDied(player, cause));
	}

	/** A run on floor 7, seen from the lobby on, {@code seconds} in. */
	void run(int seconds) {
		log.onState(state(7, RunPhase.LOBBY, -1));
		log.onState(state(7, RunPhase.CLEARING, 0));
		log.onState(state(7, RunPhase.CLEARING, seconds));
	}

	@Test
	void writesDownWhoToWhatAndWhen() {
		run(247);
		die("jeb_", "Wither Skeleton");
		log.onState(state(7, RunPhase.BOSS, 400));
		die("Alex", "fell into the void");
		assertEquals(List.of(new Death("jeb_", "Wither Skeleton", OptionalInt.of(247)),
				new Death("Alex", "fell into the void", OptionalInt.of(400))), log.deaths());
		assertTrue(log.seenRun());
		assertTrue(log.running());
		assertFalse(log.gaps());
	}

	@Test
	void youAreTheLocalPlayer() {
		run(10);
		die("You", "Zombie");
		die("Steve", "Zombie");
		die("jeb_", "Zombie");
		assertEquals(2, log.count("Steve"), "both spellings are one player");
		assertEquals(1, log.count("jeb_"));
		assertEquals(0, log.count("Alex"));
		assertTrue(log.isLocal(log.deaths().get(0)));
		assertFalse(log.isLocal(log.deaths().get(2)));
	}

	@Test
	void youWithoutAKnownNameIsStillYou() {
		local = null;
		run(10);
		die("You", "Zombie");
		assertEquals("You", log.deaths().getFirst().player());
		assertTrue(log.isLocal(log.deaths().getFirst()));
	}

	@Test
	void unknownRunTimeStaysUnknown() {
		log.onState(state(7, RunPhase.CLEARING, -1));
		die("jeb_", "died");
		assertEquals(OptionalInt.empty(), log.deaths().getFirst().seconds());
	}

	@Test
	void nothingCountsOutsideARun() {
		die("jeb_", "Zombie");
		log.onState(DungeonState.OUTSIDE);
		die("jeb_", "Zombie");
		log.onState(state(7, RunPhase.LOBBY, -1));
		die("jeb_", "Zombie");
		assertFalse(log.seenRun());
		run(10);
		log.onState(state(7, RunPhase.END, 300));
		die("jeb_", "Zombie");
		assertTrue(log.deaths().isEmpty());
	}

	/** After the run is when people look; the party rows of the next lobby start clean all the same. */
	@Test
	void readableUntilTheNextRunStarts() {
		run(100);
		die("jeb_", "Zombie");
		log.onState(state(7, RunPhase.END, 300));
		assertTrue(log.running(), "the score screen still belongs to the run");
		assertEquals(1, log.count("jeb_"));
		log.onState(DungeonState.OUTSIDE);
		assertEquals(1, log.deaths().size());
		assertFalse(log.running());
		log.onState(state(7, RunPhase.LOBBY, -1));
		assertEquals(1, log.deaths().size());
		assertEquals(0, log.count("jeb_"), "not a death of the party in this lobby");
		log.onState(state(7, RunPhase.CLEARING, 0));
		assertTrue(log.deaths().isEmpty());
		assertTrue(log.running());
	}

	@Test
	void directRequeueAndFloorChangeAreNewRuns() {
		run(100);
		die("jeb_", "Zombie");
		log.onState(state(7, RunPhase.LOBBY, 0));
		log.onState(state(7, RunPhase.CLEARING, 1));
		assertTrue(log.deaths().isEmpty());
		die("jeb_", "Zombie");
		log.onState(state(5, RunPhase.CLEARING, 200));
		assertTrue(log.deaths().isEmpty());
	}

	@Test
	void comingBackToTheSameRunKeepsTheLog() {
		run(100);
		die("jeb_", "Zombie");
		log.onState(DungeonState.OUTSIDE);
		log.onState(state(7, RunPhase.LOBBY, -1)); // the sidebar isn't complete yet
		log.onState(state(7, RunPhase.CLEARING, 160));
		assertEquals(1, log.deaths().size());
		assertEquals(1, log.count("jeb_"));
		assertTrue(log.gaps(), "nobody saw what happened meanwhile");
	}

	@Test
	void aFinishedAnEarlierOrAnotherFloorsRunIsNotTheSame() {
		run(100);
		die("jeb_", "Zombie");
		log.onState(DungeonState.OUTSIDE);
		log.onState(state(7, RunPhase.CLEARING, 60));
		assertTrue(log.deaths().isEmpty(), "the clock never runs backwards");
		die("jeb_", "Zombie");
		log.onState(DungeonState.OUTSIDE);
		log.onState(state(6, RunPhase.CLEARING, 90));
		assertTrue(log.deaths().isEmpty(), "another floor");
		die("jeb_", "Zombie");
		log.onState(state(6, RunPhase.END, 300));
		log.onState(DungeonState.OUTSIDE);
		log.onState(state(6, RunPhase.CLEARING, 400));
		assertTrue(log.deaths().isEmpty(), "that run was over");
	}

	@Test
	void deathsWhileAwayBelongToNoRun() {
		run(100);
		log.onState(DungeonState.OUTSIDE);
		die("jeb_", "Zombie");
		assertTrue(log.deaths().isEmpty());
	}

	@Test
	void aRunLeftAtOnceIsNotTakenForTheNextOne() {
		run(0);
		die("jeb_", "Zombie");
		log.onState(DungeonState.OUTSIDE);
		log.onState(state(7, RunPhase.CLEARING, 1));
		assertTrue(log.deaths().isEmpty());
		assertFalse(log.gaps());
	}

	@Test
	void joiningLateLeavesAGapUntilTheNextRun() {
		log.onState(state(7, RunPhase.CLEARING, 200));
		assertTrue(log.gaps());
		log.onState(DungeonState.OUTSIDE);
		run(5);
		assertFalse(log.gaps());
	}

	@Test
	void versionMovesOnlyWhenRowsChange() {
		run(10);
		int v = log.version();
		log.onState(state(7, RunPhase.CLEARING, 11));
		assertEquals(v, log.version());
		die("jeb_", "Zombie");
		assertNotEquals(v, log.version());
		v = log.version();
		log.onState(DungeonState.OUTSIDE);
		assertNotEquals(v, log.version(), "counts are hidden now");
	}

	@Test
	void theListHandedOutDoesNotChange() {
		run(10);
		List<Death> before = log.deaths();
		die("jeb_", "Zombie");
		assertTrue(before.isEmpty());
	}

	/** Real lines through the tracker and the bus, in the order {@code DungeonKit} wires them. */
	@Test
	void worksBehindTheTracker() {
		EventBus bus = new EventBus((e, ex) -> fail(ex));
		new TrackerBinding(new DungeonTracker(), bus);
		bus.subscribe(DungeonStateChanged.class, e -> log.onState(e.current()));
		bus.subscribe(ChatEvent.class, log::onChat);
		bus.post(new ChatLineEvent("[NPC] Mort: Here, I found this map when I first entered the dungeon."));
		bus.post(new ChatLineEvent(" ☠ You were killed by Zombie Commander and became a ghost."));
		bus.post(new ChatLineEvent(" ☠ jeb_ fell into the void."));
		bus.post(new ChatLineEvent(" ☠ jeb_ reconnected."));
		assertEquals(List.of(new Death("Steve", "Zombie Commander", OptionalInt.empty()),
				new Death("jeb_", "fell into the void", OptionalInt.empty())), log.deaths());
	}
}
