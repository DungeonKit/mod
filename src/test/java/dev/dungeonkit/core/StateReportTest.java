package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.StateReport;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class StateReportTest {
	private static Map<String, String> map(DungeonState s) {
		return StateReport.rows(s).stream().collect(Collectors.toMap(StateReport.Row::label, StateReport.Row::value));
	}

	@Test
	void outsideShowsOnlyLocation() {
		List<StateReport.Row> rows = StateReport.rows(DungeonState.OUTSIDE);
		assertEquals(List.of(new StateReport.Row("Location", "Not in SkyBlock")), rows);
	}

	@Test
	void freshLobbyShowsUnknownsNotZeros() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (M3)")));
		Map<String, String> m = map(t.state());
		assertEquals("Dungeon M3", m.get("Location"));
		assertEquals("Waiting", m.get("Phase"), "same phase words as the Run overview");
		for (String k : List.of("Class", "Time", "Cleared", "Secrets", "Crypts", "Deaths", "Puzzles", "Boss", "Score", "Party")) {
			assertEquals(StateReport.UNKNOWN, m.get(k), k);
		}
		assertEquals("closed", m.get("Blood"));
	}

	@Test
	void liveRunFormatsValues() {
		DungeonTracker t = new DungeonTracker();
		t.setLocalPlayer("Steve");
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Cleared: 42% (3)", "Time Elapsed: 4m 07s")));
		t.onTabList(TabListParser.parse(Samples.lines("tab_f7_clearing.txt")));
		Map<String, String> m = map(t.state());
		assertEquals("Clear", m.get("Phase"));
		assertEquals("Mage", m.get("Class"));
		assertEquals("4:07", m.get("Time"));
		assertEquals("42%, 12 rooms", m.get("Cleared"));
		assertTrue(m.get("Party").contains("Steve Mage"), m.get("Party"));
	}

	@Test
	void bossRowNamesTheCurrentPhaseOnceItMovesOn() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 3m 40s")));
		t.onChatLine("[BOSS] Maxor: hello");
		assertEquals("Maxor", map(t.state()).get("Boss"));
		t.onChatLine("[BOSS] Storm: hello");
		assertEquals("Maxor, now Storm", map(t.state()).get("Boss"));
		t.onChatLine("The Catacombs - Floor VII");
		assertEquals("Maxor, now Storm, not defeated", map(t.state()).get("Boss"));
	}

	/** The score counts the blood room by this. */
	@Test
	void bloodRowSaysWhetherTheRoomIsCounted() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Cleared: 42% (3)")));
		t.onChat(new ChatEvent.BloodOpened());
		assertEquals("opened", map(t.state()).get("Blood"));
		t.onChat(new ChatEvent.BloodCleared());
		assertEquals("cleared, room not counted yet", map(t.state()).get("Blood"));
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Cleared: 45% (3)")));
		assertEquals("cleared, room counted", map(t.state()).get("Blood"));
	}

	@Test
	void timeFormatsHours() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F1)", "Time Elapsed: 1h 2m 3s")));
		assertEquals("1:02:03", map(t.state()).get("Time"));
	}
}
