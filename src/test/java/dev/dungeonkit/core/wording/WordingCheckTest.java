package dev.dungeonkit.core.wording;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.BossBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.SubtitleEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Whole runs through the real parsers and tracker, some with a line left out. */
class WordingCheckTest {
	static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
	static final String BLOOD_KEY = "RIGHT CLICK on the BLOOD DOOR to open it. This key can only be used to open 1 door!";
	static final String BLOOD_OPEN = "The BLOOD DOOR has been opened!";
	static final String WATCHER_LAST = "[BOSS] The Watcher: That will be enough for now.";
	static final String WATCHER = "[BOSS] The Watcher: You have proven yourself. You may pass.";
	static final String DEFEATED = "☠ Defeated Necron in 06m 12s";
	static final String TEAM_SCORE = "Team Score: 301 (S+)";
	static final String ROOM = "1,234/1,234❤     6/10 Secrets     567/890✎ Mana";

	final EventBus bus = new EventBus((e, ex) -> {
		throw new AssertionError(ex);
	});
	final WordingCheck check = new WordingCheck();

	WordingCheckTest() {
		new TrackerBinding(new DungeonTracker(), bus);
		check.subscribe(bus);
	}

	void side(String... lines) {
		bus.post(new ScoreboardEvent("SKYBLOCK", List.of(lines), ScoreboardParser.parse("SKYBLOCK", List.of(lines))));
	}

	void clock(String floor, String time) {
		side("The Catacombs (" + floor + ")", "Time Elapsed: " + time, "Cleared: 45% (123)");
	}

	void tab(List<String> lines) {
		bus.post(new TabListEvent(lines, TabListParser.parse(lines)));
	}

	void say(String... lines) {
		for (String l : lines) bus.post(new ChatLineEvent(l));
	}

	void lobby(String floor) {
		side("The Catacombs (" + floor + ")", "Time Elapsed: 0s", "Cleared: 0% (0)");
	}

	/** From the lobby to the way to the boss, with all the text there is. */
	void clear(String floor) {
		lobby(floor);
		say(MORT);
		clock(floor, "03m 12s");
		tab(Samples.lines("tab_f7_clearing.txt"));
		bus.post(ActionBarEvent.of(ROOM));
		say("☠ jeb_ was killed by Wither Skeleton and became a ghost.", BLOOD_KEY, BLOOD_OPEN, WATCHER_LAST, WATCHER);
	}

	void maxor() {
		say("[BOSS] Maxor: WELL!", "Steve picked up an Energy Crystal!", "Steve placed an Energy Crystal!");
		bus.post(new SubtitleEvent("1/2 Energy Crystals are now active!"));
		say("[BOSS] Storm: Pathetic Maxor.");
	}

	void goldor() {
		say("[BOSS] Goldor: Who dares?", "Steve activated a terminal! (1/7)", "The gate has been destroyed!",
				"The Core entrance is opening!", "[BOSS] Necron: Finally.");
	}

	void end() {
		say("The Catacombs - Floor VII", DEFEATED, TEAM_SCORE);
	}

	/** What is missing, by feature. */
	Map<String, List<String>> missing() {
		Map<String, List<String>> out = new TreeMap<>();
		for (WordingCheck.Row r : check.rows()) if (!r.missing().isEmpty()) out.put(r.feature(), r.missing());
		return out;
	}

	WordingCheck.Row row(String feature) {
		return check.rows().stream().filter(r -> r.feature().equals(feature)).findFirst().orElse(null);
	}

	@Test
	void nothingIsMissingInAWholeRunWithAllItsText() {
		assertFalse(check.seenRun());
		clear("F7");
		maxor();
		goldor();
		end();
		assertTrue(check.seenRun());
		assertTrue(check.running());
		assertTrue(check.whole());
		assertEquals(Map.of(), missing());
		assertEquals(new WordingCheck.Row("Run splits", 8, 8, List.of()), row("Run splits"));
		assertEquals(new WordingCheck.Row("Maxor crystals", 3, 3, List.of()), row("Maxor crystals"));
		assertEquals(new WordingCheck.Row("Terminal progress", 3, 3, List.of()), row("Terminal progress"));
		assertNull(row("Second-life timer"), "nothing saved us, which is no fault");
	}

	@Test
	void theCrystalsAreMissingOnceMaxorsPhaseIsOver() {
		clear("F7");
		say("[BOSS] Maxor: WELL!");
		assertNull(row("Maxor crystals"), "there is still time");
		say("[BOSS] Storm: Pathetic Maxor.");
		assertEquals(Map.of("Maxor crystals", List.of("pickup", "placing", "count")), missing());
	}

	@Test
	void aRowWithSomethingMissingComesFirstAndCountsTheRest() {
		clear("F7");
		say("[BOSS] Maxor: WELL!", "Steve picked up an Energy Crystal!", "[BOSS] Storm: Pathetic Maxor.");
		assertEquals(new WordingCheck.Row("Maxor crystals", 1, 3, List.of("placing", "count")),
				check.rows().getFirst());
	}

	@Test
	void theSectionsAreMissingOnceNecronSpeaks() {
		clear("M7");
		maxor();
		say("[BOSS] Goldor: Who dares?");
		assertNull(row("Terminal progress"));
		say("The gate will open in 5 seconds!", "[BOSS] Necron: Finally.");
		assertEquals(Map.of("Terminal progress", List.of("terminals", "core opening")), missing());
	}

	/** A boss who wasn't heard shows by the next one. What belongs to his phase isn't asked for then. */
	@Test
	void aBossPhaseThatWasSkippedIsMissing() {
		clear("F7");
		say("[BOSS] Storm: Pathetic Maxor.", "[BOSS] Necron: Finally.");
		assertEquals(Map.of("Run splits", List.of("Maxor", "Goldor")), missing());
	}

	@Test
	void theWitherKingIsOnlyAskedForOnM7() {
		clear("M7");
		maxor();
		goldor();
		assertEquals(Map.of(), missing());
		end();
		assertEquals(Map.of("Run splits", List.of("Wither King")), missing());
		bus.post(WorldChangeEvent.INSTANCE);
		clear("M7");
		maxor();
		goldor();
		bus.post(new BossBarEvent("Wither King"));
		end();
		assertEquals(Map.of(), missing());
	}

	@Test
	void aRunOnF3SaysNothingAboutFloor7() {
		clear("F3");
		say("[BOSS] The Professor: I was burdened with terrible news recently...", "The Catacombs - Floor III",
				"☠ Defeated The Professor in 04m 02s", TEAM_SCORE);
		assertEquals(Map.of(), missing());
		assertNull(row("Maxor crystals"));
		assertNull(row("Terminal progress"));
		assertEquals(5, row("Run splits").checked(), "start, blood twice, the boss, the end");
	}

	@Test
	void aWonRunWithoutABossLineMissesIt() {
		clear("F3");
		say("The Catacombs - Floor III");
		assertNull(missing().get("Run splits"), "a run can end before the boss");
		say("☠ Defeated The Professor in 04m 02s");
		assertEquals(List.of("boss entry"), missing().get("Run splits"));
		assertEquals(List.of("team score"), missing().get("Score estimate"));
	}

	/** Whether the Watcher says it there is open, and there is no other boss. */
	@Test
	void theEntranceHasNoBossAndNoWordOfTheWatcher() {
		lobby("E");
		say(MORT);
		clock("E", "03m 12s");
		say(BLOOD_KEY, BLOOD_OPEN, "The Catacombs - Entrance", "☠ Defeated The Watcher in 04m 02s", TEAM_SCORE);
		assertNull(missing().get("Run splits"));
	}

	/** Everything of the clear is due when the blood door opens, not a moment before. */
	@Test
	void aClearWithoutItsTextMissesAllOfIt() {
		side("The Catacombs (F7)");
		say(MORT);
		assertEquals(Map.of(), missing());
		say(BLOOD_OPEN);
		assertEquals(Map.of("Run overview", List.of("cleared", "run time"),
				"Score estimate", List.of("secrets", "crypts", "completed rooms", "deaths"),
				"Teammates", List.of("party"), "Puzzle status", List.of("puzzle count"),
				"Run alerts", List.of("blood key"), "Room secrets", List.of("action bar")), missing());
	}

	@Test
	void mortsLineAndTheBloodLinesAreMissing() {
		lobby("F7");
		clock("F7", "1s");
		clock("F7", "03m 12s");
		say("[BOSS] Maxor: WELL!");
		assertTrue(check.whole());
		assertEquals(List.of("run start", "blood opened", "blood cleared"), missing().get("Run splits"));
	}

	/** The tab list counts a death that no line told of. */
	@Test
	void aDeathWithoutALineIsMissing() {
		lobby("F7");
		say(MORT);
		tab(Samples.lines("tab_f7_clearing.txt"));
		assertEquals(Map.of("Teammates", List.of("death line")), missing());
		say("☠ jeb_ was killed by Wither Skeleton and became a ghost.");
		assertEquals(Map.of(), missing());
	}

	@Test
	void nothingIsMissingInARunJoinedPartWay() {
		lobby("F7");
		clock("F7", "03m 12s");
		say("[BOSS] Maxor: WELL!", "[BOSS] Storm: Pathetic Maxor.", "Your Phoenix Pet saved you from certain death!");
		end();
		assertFalse(check.whole());
		assertEquals(Map.of(), missing());
		assertEquals(2, row("Run overview").came());
		assertEquals(new WordingCheck.Row("Second-life timer", 1, 1, List.of()), row("Second-life timer"));
	}

	@Test
	void aRejoinKeepsWhatCameAndAsksForNothingMore() {
		clear("F7");
		bus.post(WorldChangeEvent.INSTANCE);
		assertFalse(check.running());
		lobby("F7");
		clock("F7", "05m 00s");
		assertTrue(check.running());
		assertFalse(check.whole());
		say("[BOSS] Goldor: Who dares?", "[BOSS] Necron: Finally.");
		assertEquals(Map.of(), missing());
		assertEquals(5, row("Run splits").came(), "three from before");
	}

	@Test
	void theResultOutlivesTheRunAndTheNextLobby() {
		clear("F7");
		say("[BOSS] Maxor: WELL!", "[BOSS] Storm: Pathetic Maxor.");
		List<WordingCheck.Row> rows = check.rows();
		bus.post(WorldChangeEvent.INSTANCE);
		say(TEAM_SCORE);
		side("Village");
		lobby("F3");
		assertEquals(rows, check.rows());
		assertEquals("F7", check.floor().orElseThrow().code());
		assertFalse(check.running());
		say(MORT);
		assertEquals("F3", check.floor().orElseThrow().code());
		assertEquals(Map.of(), missing());
		assertNull(row("Maxor crystals"));
	}

	/** The run left behind had neither; the next lobby's must not be counted for it. */
	@Test
	void theNextLobbyAddsNothingToTheLastRun() {
		lobby("F7");
		say(MORT, BLOOD_OPEN);
		bus.post(WorldChangeEvent.INSTANCE);
		List<WordingCheck.Row> rows = check.rows();
		lobby("F7");
		tab(Samples.lines("tab_f7_clearing.txt"));
		bus.post(ActionBarEvent.of(ROOM));
		assertEquals(rows, check.rows());
		assertEquals(List.of("action bar"), missing().get("Room secrets"));
	}

	@Test
	void whatCameInOneRunDoesNotCountForTheNext() {
		clear("F7");
		maxor();
		bus.post(WorldChangeEvent.INSTANCE);
		clear("F7");
		say("[BOSS] Maxor: WELL!", "[BOSS] Storm: Pathetic Maxor.");
		assertEquals(Map.of("Maxor crystals", List.of("pickup", "placing", "count")), missing());
	}

	/** Our own count of the death lines doesn't stand in for the tab list's. */
	@Test
	void aTabListWithoutDeathsMissesThem() {
		lobby("F7");
		say(MORT, "☠ jeb_ was killed by Wither Skeleton and became a ghost.");
		tab(Samples.lines("tab_f7_clearing.txt").stream().filter(l -> !l.contains("Team Deaths")).toList());
		say(BLOOD_OPEN);
		assertEquals(List.of("deaths"), missing().get("Score estimate"));
	}

	/** A lost run has a score screen too, so this is no text that has to come. */
	@Test
	void aLostRunDoesNotMissTheDefeatedLine() {
		clear("F7");
		say("[BOSS] Maxor: WELL!", "The Catacombs - Floor VII", TEAM_SCORE);
		assertEquals(Map.of(), missing());
		assertEquals(4, row("Run splits").came());
	}
}
