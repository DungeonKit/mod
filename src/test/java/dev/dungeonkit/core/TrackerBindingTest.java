package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.BossBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.SubtitleEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TrackerBindingTest {
	private final EventBus bus = new EventBus((e, ex) -> {
		throw new AssertionError(ex);
	});
	private final TrackerBinding binding = new TrackerBinding(new DungeonTracker(), bus);
	private final TickEvent tick = new TickEvent();
	private final List<Object> out = new ArrayList<>();

	TrackerBindingTest() {
		bus.subscribe(DungeonStateChanged.class, out::add);
		bus.subscribe(ChatEvent.class, out::add);
	}

	private static ScoreboardEvent board(String... lines) {
		return new ScoreboardEvent("SKYBLOCK", List.of(lines), ScoreboardParser.parse("SKYBLOCK", List.of(lines)));
	}

	@Test
	void scoreboardChangePublishesStateChangeOnce() {
		bus.post(board("The Catacombs (F7)", "Cleared: 0% (0)"));
		bus.post(board("The Catacombs (F7)", "Cleared: 0% (0)"));
		assertEquals(1, out.size());
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertEquals(DungeonState.OUTSIDE, c.previous());
		assertEquals(RunPhase.LOBBY, c.current().phase());
	}

	@Test
	void chatLinePublishesStateChangeThenParsedEvent() {
		bus.post(board("The Catacombs (F7)"));
		out.clear();
		bus.post(new ChatLineEvent("The BLOOD DOOR has been opened!"));
		assertEquals(2, out.size());
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertTrue(c.current().bloodOpened());
		assertInstanceOf(ChatEvent.BloodOpened.class, out.get(1));
	}

	@Test
	void chatEventWithoutStateChangeIsStillPosted() {
		bus.post(new ChatLineEvent("☠ jeb_ was killed by Wither Skeleton and became a ghost."));
		assertEquals(1, out.size());
		assertInstanceOf(ChatEvent.PlayerDied.class, out.get(0));
	}

	@Test
	void unrelatedChatPostsNothing() {
		bus.post(new ChatLineEvent("[NPC] Someone: hello"));
		assertEquals(List.of(), out);
	}

	@Test
	void worldChangeResetsAndPublishes() {
		bus.post(board("The Catacombs (F3)"));
		out.clear();
		bus.post(WorldChangeEvent.INSTANCE);
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertEquals(DungeonState.OUTSIDE, c.current());
		out.clear();
		bus.post(WorldChangeEvent.INSTANCE);
		assertEquals(List.of(), out);
	}

	@Test
	void tabListAndLocalPlayerResolveClass() {
		bus.post(board("The Catacombs (F7)"));
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
		out.clear();
		binding.setLocalPlayer("Steve");
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertEquals(Optional.of(DungeonClass.MAGE), c.current().localClass());
		assertEquals(Optional.of(DungeonClass.MAGE), binding.state().localClass());
	}

	@Test
	void parsedChatSubscriberSeesUpdatedState() {
		bus.post(board("The Catacombs (F7)"));
		List<Boolean> seen = new ArrayList<>();
		bus.subscribe(ChatEvent.BloodOpened.class, e -> seen.add(binding.state().bloodOpened()));
		bus.post(new ChatLineEvent("The BLOOD DOOR has been opened!"));
		assertEquals(List.of(true), seen);
	}

	@Test
	void sidebarWithoutDungeonMidRunEndsRun() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 01m 00s"));
		assertEquals(RunPhase.CLEARING, binding.state().phase());
		out.clear();
		bus.post(board("Hub", "Purse: 10"));
		assertEquals(List.of(), out, "it may be a half-updated sidebar");
		ticks(39);
		assertEquals(List.of(), out);
		ticks(100);
		assertEquals(1, out.size());
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertTrue(c.current().inSkyblock());
		assertEquals(RunPhase.NONE, c.current().phase());
	}

	private void ticks(int n) {
		for (int i = 0; i < n; i++) bus.post(tick.advance());
	}

	@Test
	void oneSidebarWithoutTheDungeonPublishesNothing() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 01m 00s"));
		out.clear();
		bus.post(board("Purse: 10"));
		ticks(10);
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 01m 00s"));
		ticks(100);
		assertEquals(List.of(), out);
	}

	@Test
	void aChatLineInAGapIsHeard() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 01m 00s"));
		bus.post(board("Purse: 10"));
		out.clear();
		bus.post(new ChatLineEvent("The BLOOD DOOR has been opened!"));
		assertEquals(2, out.size());
		assertTrue(binding.state().bloodOpened());
	}

	@Test
	void aWorldChangeInAGapPublishesAtOnce() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 01m 00s"));
		bus.post(board("Purse: 10"));
		out.clear();
		bus.post(WorldChangeEvent.INSTANCE);
		ticks(100);
		assertEquals(1, out.size());
		assertEquals(DungeonState.OUTSIDE, binding.state());
	}

	@Test
	void anotherFloorAfterAGapIsANewRun() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 05m 00s"));
		bus.post(new ChatLineEvent("The BLOOD DOOR has been opened!"));
		bus.post(board("Purse: 10"));
		out.clear();
		bus.post(board("The Catacombs (F6)", "Time Elapsed: 06m 00s"));
		assertEquals(1, out.size());
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertTrue(RunBoundary.newRun(c.previous(), c.current()));
		assertFalse(c.current().bloodOpened());
	}

	/** The features see a run end by the state outside, since the same floor and phase look like the same run to them. */
	@Test
	void anEarlierTimeAfterAGapEndsTheRunAndStartsAnother() {
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 05m 00s"));
		bus.post(new ChatLineEvent("The BLOOD DOOR has been opened!"));
		bus.post(board("Purse: 10"));
		out.clear();
		bus.post(board("The Catacombs (F7)", "Time Elapsed: 00m 03s"));
		assertEquals(2, out.size());
		assertFalse(assertInstanceOf(DungeonStateChanged.class, out.get(0)).current().inDungeon());
		DungeonState next = assertInstanceOf(DungeonStateChanged.class, out.get(1)).current();
		assertEquals(OptionalInt.of(3), next.elapsedSeconds());
		assertFalse(next.bloodOpened());
	}

	@Test
	void bossLineOutsideDungeonDoesNotChangeState() {
		bus.post(new ChatLineEvent("[BOSS] Some Slayer: You will not survive!"));
		assertEquals(RunPhase.NONE, binding.state().phase());
		assertTrue(out.stream().noneMatch(DungeonStateChanged.class::isInstance));
	}

	@Test
	void subtitleCrystalCountIsPostedLikeAChatEvent() {
		bus.post(SubtitleEvent.of("§a2/2 Energy Crystals are now active!"));
		assertEquals(List.of(new ChatEvent.CrystalsActive(2)), out);
	}

	@Test
	void bossBarPublishesThePhaseOnce() {
		bus.post(board("The Catacombs (M7)", "Time Elapsed: 01m 00s"));
		out.clear();
		bus.post(BossBarEvent.of("§c§lWither King"));
		bus.post(BossBarEvent.of("§c§lWither King"));
		assertEquals(1, out.size());
		DungeonStateChanged c = assertInstanceOf(DungeonStateChanged.class, out.get(0));
		assertEquals(Optional.of(BossPhase.WITHER_KING), c.current().bossPhase());
	}
}
