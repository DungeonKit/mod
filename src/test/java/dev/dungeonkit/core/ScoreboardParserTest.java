package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ScoreboardParser;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ScoreboardParserTest {
	static ScoreboardParser.Info parseSample(String name) {
		List<String> lines = Samples.lines(name);
		return ScoreboardParser.parse(lines.get(0), lines.subList(1, lines.size()));
	}

	@Test
	void f7Clearing() {
		ScoreboardParser.Info info = parseSample("scoreboard_f7_clearing.txt");
		assertTrue(info.inSkyblock());
		assertTrue(info.inDungeon());
		assertEquals(Optional.of(new Floor(false, 7)), info.floor());
		assertEquals(OptionalInt.of(45), info.clearedPercent());
		assertEquals(OptionalInt.of(192), info.elapsedSeconds());
	}

	@Test
	void masterLobbyHasNoTimer() {
		ScoreboardParser.Info info = parseSample("scoreboard_m3_lobby.txt");
		assertTrue(info.inDungeon());
		assertEquals(Optional.of(new Floor(true, 3)), info.floor());
		assertEquals(OptionalInt.of(0), info.clearedPercent());
		assertEquals(OptionalInt.empty(), info.elapsedSeconds());
	}

	@Test
	void hubIsSkyblockButNotDungeon() {
		ScoreboardParser.Info info = parseSample("scoreboard_hub.txt");
		assertTrue(info.inSkyblock());
		assertFalse(info.inDungeon());
		assertTrue(info.floor().isEmpty());
	}

	@Test
	void entranceWithHoursAndOldClearedLabel() {
		ScoreboardParser.Info info = parseSample("scoreboard_entrance_long.txt");
		assertEquals(Optional.of(Floor.ENTRANCE), info.floor());
		assertEquals(OptionalInt.of(3600 + 125), info.elapsedSeconds());
		assertEquals(OptionalInt.of(100), info.clearedPercent());
	}

	@Test
	void notSkyblockReturnsNone() {
		assertEquals(ScoreboardParser.Info.NONE,
				ScoreboardParser.parse("BED WARS", List.of("The Catacombs (F7)")));
		assertEquals(ScoreboardParser.Info.NONE, ScoreboardParser.parse("", List.of()));
	}

	@Test
	void timerVariants() {
		assertEquals(OptionalInt.of(59), ScoreboardParser.parse("SKYBLOCK",
				List.of("The Catacombs (F1)", "Time Elapsed: 59s")).elapsedSeconds());
		assertEquals(OptionalInt.of(600), ScoreboardParser.parse("SKYBLOCK",
				List.of("The Catacombs (F1)", "Time Elapsed: 10m")).elapsedSeconds());
		assertEquals(OptionalInt.empty(), ScoreboardParser.parse("SKYBLOCK",
				List.of("The Catacombs (F1)", "Time Elapsed: ")).elapsedSeconds());
	}

	/** Waiting in the queue, the sidebar names the floor too. */
	@Test
	void queueingIsNotADungeon() {
		for (String queue : List.of("Queued: The Catacombs (F7)", "Queue: The Catacombs (F7)")) {
			ScoreboardParser.Info info = ScoreboardParser.parse("SKYBLOCK", List.of(" ⏣ Dungeon Hub", queue));
			assertFalse(info.inDungeon(), queue);
			assertTrue(info.floor().isEmpty(), queue);
		}
		assertEquals(Floor.parse("M7"), ScoreboardParser.parse("SKYBLOCK",
				List.of("The Catacombs (M7)", "Queue: The Catacombs (F7)")).floor(), "requeued from inside a run");
	}

	@Test
	void unknownFloorCodeIsNotADungeon() {
		ScoreboardParser.Info info = ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F9)"));
		assertFalse(info.inDungeon(), "F9 does not match the pattern at all");
	}
}
