package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.PollFilter;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Simulates the glue's poll loop: sidebar first, then tab, each posted only when {@link PollFilter} says so. */
class PollFilterTest {
	private final EventBus bus = new EventBus((e, ex) -> {
		throw new AssertionError(ex);
	});
	private final TrackerBinding binding = new TrackerBinding(new DungeonTracker(), bus);
	private final PollFilter filter = new PollFilter(bus);

	private static final List<String> HUB = List.of("Hub", "Purse: 1,000");
	private static final List<String> DUNGEON = List.of("The Catacombs (F7)", "Cleared: 0% (0)");

	/** One poll, exactly as {@code MinecraftBridge} does it. Returns {posted sidebar, posted tab}. */
	private boolean[] poll(String title, List<String> sidebar, List<String> tab) {
		boolean s = filter.sidebarChanged(title, sidebar);
		if (s) bus.post(new ScoreboardEvent(title, sidebar, ScoreboardParser.parse(title, sidebar)));
		boolean t = false;
		if (PollFilter.wantsTab(binding.state())) {
			t = filter.tabChanged(tab);
			if (t) bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
		} else {
			filter.forgetTab();
		}
		return new boolean[] {s, t};
	}

	@Test
	void unchangedSnapshotsAreNotReposted() {
		assertTrue(filter.sidebarChanged("SKYBLOCK", HUB));
		assertFalse(filter.sidebarChanged("SKYBLOCK", HUB));
		assertTrue(filter.sidebarChanged("SKYBLOCK", DUNGEON));
		assertTrue(filter.tabChanged(List.of("a")));
		assertFalse(filter.tabChanged(List.of("a")));
	}

	@Test
	void titleChangeAloneCountsAsChange() {
		assertTrue(filter.sidebarChanged("SKYBLOCK", HUB));
		assertTrue(filter.sidebarChanged("SKYBLOCK CO-OP", HUB));
	}

	@Test
	void worldChangeForgetsBoth() {
		filter.sidebarChanged("SKYBLOCK", HUB);
		filter.tabChanged(List.of("a"));
		bus.post(WorldChangeEvent.INSTANCE);
		assertTrue(filter.sidebarChanged("SKYBLOCK", HUB));
		assertTrue(filter.tabChanged(List.of("a")));
	}

	/** Nothing uses it in the hub, where it is 80 names long. */
	@Test
	void tabIsOnlyWantedInADungeon() {
		assertFalse(PollFilter.wantsTab(DungeonState.OUTSIDE));
		poll("SKYBLOCK", HUB, List.of());
		assertFalse(PollFilter.wantsTab(binding.state()));
		poll("SKYBLOCK", DUNGEON, List.of());
		assertTrue(PollFilter.wantsTab(binding.state()));
		poll("SKYBLOCK", List.of("half", "updated"), List.of());
		assertTrue(PollFilter.wantsTab(binding.state()), "the run goes on until the sidebar was without it for 2 s");
	}

	/** Regression: the party list was seen before the sidebar said "Catacombs" and never reached the tracker. */
	@Test
	void tabSeenBeforeDungeonSidebarIsRepostedOnEntry() {
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		poll("SKYBLOCK", HUB, tab); // in SkyBlock, not in a dungeon: tracker ignores the tab
		assertTrue(binding.state().party().isEmpty());

		boolean[] posted = poll("SKYBLOCK", DUNGEON, tab); // same tab text, now in a dungeon
		assertTrue(posted[0]);
		assertTrue(posted[1], "tab must be reposted after entering a dungeon");
		assertEquals(5, binding.state().party().size());
	}

	@Test
	void tabNotPolledOutsideSkyblockIsPostedOnEntry() {
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		boolean[] posted = poll("SERVER", List.of("lobby"), tab);
		assertFalse(posted[1]);
		posted = poll("SKYBLOCK", DUNGEON, tab);
		assertTrue(posted[1]);
		assertEquals(5, binding.state().party().size());
	}

	/** The sidebar of the next run on the same floor, after a short one without the dungeon: the party may be the same. */
	@Test
	void theNextRunGetsTheSameTabListAgain() {
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		poll("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 03m 12s"), tab);
		poll("SKYBLOCK", HUB, tab);
		boolean[] posted = poll("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 00m 01s"), tab);
		assertTrue(posted[1]);
		assertEquals(5, binding.state().party().size());
	}

	/** Disconnect mid-run, reconnect into the same instance: the same lines must rebuild the state. */
	@Test
	void reconnectToSameInstanceRebuildsState() {
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		List<String> running = List.of("The Catacombs (F7)", "Time Elapsed: 03m 12s", "Cleared: 40% (12)");
		poll("SKYBLOCK", running, tab);
		DungeonState before = binding.state();
		assertTrue(before.inDungeon());

		bus.post(WorldChangeEvent.INSTANCE); // DISCONNECT
		assertEquals(DungeonState.OUTSIDE, binding.state());
		poll("SKYBLOCK", running, tab); // rejoin, identical text
		assertEquals(before, binding.state());
	}

	@Test
	void acceptedSnapshotIsACopySoTheGlueCanReuseItsScratchList() {
		java.util.ArrayList<String> scratch = new java.util.ArrayList<>(DUNGEON);
		assertTrue(filter.sidebarChanged("SKYBLOCK", scratch));
		List<String> accepted = filter.sidebar();
		scratch.clear();
		scratch.addAll(HUB); // next poll overwrites the scratch list in place
		assertEquals(DUNGEON, accepted);
		assertTrue(filter.sidebarChanged("SKYBLOCK", scratch), "the change is seen, not hidden by aliasing");
		scratch.clear();
		scratch.addAll(HUB);
		assertFalse(filter.sidebarChanged("SKYBLOCK", scratch));

		java.util.ArrayList<String> tab = new java.util.ArrayList<>(List.of("Party (1)", "[1] A (Mage V)"));
		assertTrue(filter.tabChanged(tab));
		tab.set(1, "[1] A (DEAD)");
		assertEquals("[1] A (Mage V)", filter.tab().get(1));
		assertTrue(filter.tabChanged(tab));
	}

	@Test
	void forgottenSnapshotsReadAsNull() {
		filter.sidebarChanged("SKYBLOCK", HUB);
		filter.tabChanged(List.of("x"));
		bus.post(WorldChangeEvent.INSTANCE);
		assertEquals(null, filter.sidebar());
		assertEquals(null, filter.tab());
	}
}
