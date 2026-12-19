package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.dungeonkit.core.event.PollSelect;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The sidebar/tab selection step of the glue's polls, over a stand-in for vanilla's score entry. */
class PollSelectTest {
	private record Score(String owner, int value, boolean hidden) {}

	private static final Comparator<Score> ORDER = PollSelect.sidebarOrder(Score::value, Score::owner);

	private static List<String> owners(List<Score> scores) {
		return scores.stream().map(Score::owner).toList();
	}

	@Test
	void sidebarIsScoreDescendingThenOwnerIgnoringCase() {
		List<Score> all = List.of(new Score("b", 5, false), new Score("C", 9, false), new Score("a", 5, false),
				new Score("B2", 5, false), new Score("z", -1, false));
		List<Score> out = PollSelect.top(all, Score::hidden, ORDER, 15, new ArrayList<>());
		assertEquals(List.of("C", "a", "b", "B2", "z"), owners(out));
	}

	@Test
	void hiddenEntriesAreLeftOutBeforeTrimming() {
		List<Score> all = new ArrayList<>();
		for (int i = 0; i < 20; i++) all.add(new Score("l" + i, 100 - i, i % 2 == 0));
		List<Score> out = PollSelect.top(all, Score::hidden, ORDER, PollSelect.SIDEBAR_MAX_LINES, new ArrayList<>());
		assertEquals(10, out.size(), "only 10 visible entries exist");
		assertEquals("l1", out.get(0).owner());
		assertEquals("l19", out.get(9).owner());
	}

	@Test
	void trimsToTheVanillaMaximumKeepingTheHighestScores() {
		List<Score> all = new ArrayList<>();
		for (int i = 0; i < 18; i++) all.add(new Score("l" + i, i, false));
		List<Score> out = PollSelect.top(all, Score::hidden, ORDER, PollSelect.SIDEBAR_MAX_LINES, new ArrayList<>());
		assertEquals(15, out.size());
		assertEquals("l17", out.get(0).owner());
		assertEquals("l3", out.get(14).owner());
	}

	@Test
	void fullTiesKeepInsertionOrder() {
		List<Score> all = List.of(new Score("Same", 1, false), new Score("same", 1, false));
		List<Score> out = PollSelect.top(all, Score::hidden, ORDER, 15, new ArrayList<>());
		assertSame(all.get(0), out.get(0));
		assertSame(all.get(1), out.get(1));
	}

	@Test
	void scratchListIsClearedAndReturned() {
		List<Score> scratch = new ArrayList<>(List.of(new Score("stale", 999, false)));
		List<Score> out = PollSelect.top(List.of(new Score("x", 1, false)), Score::hidden, ORDER, 15, scratch);
		assertSame(scratch, out);
		assertEquals(List.of("x"), owners(out));
		assertEquals(List.of(), PollSelect.top(List.of(), Score::hidden, ORDER, 15, scratch), "empty sidebar");
	}

	private record Tab(String name, int order, boolean spectator, String team) {}

	/** Each entry loses to the one before it by one rule, and would win by every later one. */
	@Test
	void tabIsServerOrderThenSpectatorsLastThenTeamThenNameIgnoringCase() {
		List<Tab> wanted = List.of(new Tab("z", 5, true, "z"), new Tab("y", 0, false, "a"), new Tab("B", 0, false, "b"),
				new Tab("c", 0, false, "b"), new Tab("D", 0, false, "b"), new Tab("a", 0, true, ""), new Tab("a", -1, false, ""));
		List<Tab> all = new ArrayList<>(wanted).reversed();
		assertEquals(wanted, PollSelect.top(all, t -> false, PollSelect.tabOrder(Tab::order, Tab::spectator, Tab::team, Tab::name),
				80, new ArrayList<>()));
	}

	@Test
	void tabOrderIsCallerSuppliedAndTrimmedToEighty() {
		List<Integer> all = new ArrayList<>();
		for (int i = 0; i < 100; i++) all.add(i);
		List<Integer> out = PollSelect.top(all, i -> false, Comparator.reverseOrder(), PollSelect.TAB_MAX_ENTRIES,
				new ArrayList<>());
		assertEquals(80, out.size());
		assertEquals(99, out.get(0));
		assertEquals(20, out.get(79));
	}
}
