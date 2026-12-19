package dev.dungeonkit.core.run;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitTimes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunLogTest {
	static final Floor F7 = new Floor(false, 7);
	static final Floor M7 = new Floor(true, 7);
	static final Floor E = Floor.ENTRANCE;

	static FinishedRun run(Floor floor, boolean won, Long time, Integer score) {
		return new FinishedRun(Optional.ofNullable(floor), won, time == null ? OptionalLong.empty() : OptionalLong.of(time),
				OptionalLong.empty(), score == null ? OptionalInt.empty() : OptionalInt.of(score),
				Optional.ofNullable(score == null ? null : "S+"), OptionalInt.of(48), OptionalInt.of(5), OptionalInt.of(1),
				Optional.empty(), false, true,
				time == null ? SplitTimes.NONE : SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_300).with(Split.END, time));
	}

	@Test
	void runsAreKeptPerFloorNewestFirst() {
		RunLog log = new RunLog();
		assertTrue(log.record(run(F7, true, 361_200L, 301), 1000, false));
		assertTrue(log.record(run(M7, true, 401_000L, 300), 2000, false));
		assertTrue(log.record(run(F7, false, 120_000L, 90), 3000, false));
		assertEquals(List.of(F7, M7), log.floors());
		assertEquals(List.of(3000L, 1000L), log.runs(F7).stream().map(RunLog.Entry::date).toList());
		assertEquals(1, log.runs(M7).size());
		assertTrue(log.runs(E).isEmpty());
	}

	@Test
	void theSameRunAgainReplacesItsEntryAndKeepsTheDate() {
		RunLog log = new RunLog();
		log.record(run(F7, true, 361_200L, null), 1000, false);
		assertTrue(log.record(run(F7, true, 361_200L, 305), 1500, true));
		assertFalse(log.record(run(F7, true, 361_200L, 305), 1600, true), "nothing new");
		assertEquals(1, log.runs(F7).size());
		assertEquals(1000, log.runs(F7).getFirst().date());
		assertEquals(OptionalInt.of(305), log.runs(F7).getFirst().score());
	}

	@Test
	void aRunOnAnUnknownFloorIsNotSaved() {
		RunLog log = new RunLog();
		assertFalse(log.record(run(null, true, 361_200L, 301), 1000, false));
		assertTrue(log.floors().isEmpty());
	}

	@Test
	void onlyTheLastFiftyOfAFloorAreKept() {
		RunLog log = new RunLog();
		for (int i = 1; i <= RunLog.KEEP + 7; i++) log.record(run(F7, true, 300_000L + i, 300), i, false);
		log.record(run(M7, true, 400_000L, 300), 99, false);
		assertEquals(RunLog.KEEP, log.runs(F7).size());
		assertEquals(RunLog.KEEP + 7, log.runs(F7).getFirst().date());
		assertEquals(8, log.runs(F7).getLast().date(), "the seven oldest are gone");
		assertEquals(OptionalLong.of(300_008), log.best(F7));
		assertEquals(1, log.runs(M7).size(), "another floor keeps its own");
	}

	@Test
	void bestAndMedianCountOnlyWonRunsWithATime() {
		RunLog log = new RunLog();
		assertTrue(log.best(F7).isEmpty());
		assertTrue(log.median(F7).isEmpty());
		log.record(run(F7, false, 100_000L, 90), 1, false);
		log.record(run(F7, true, null, 300), 2, false);
		assertTrue(log.median(F7).isEmpty(), "a loss and a win without a time");
		assertEquals(0, log.timedWins(F7));
		log.record(run(F7, true, 400_300L, 300), 3, false);
		log.record(run(F7, true, 360_100L, 300), 4, false);
		log.record(run(F7, true, 380_200L, 300), 5, false);
		assertEquals(3, log.timedWins(F7));
		assertEquals(OptionalLong.of(360_100), log.best(F7));
		assertEquals(OptionalLong.of(380_200), log.median(F7), "the middle one of three");
		log.record(run(F7, true, 700_500L, 300), 6, false);
		assertEquals(OptionalLong.of(390_250), log.median(F7), "the mean of the two in the middle");
	}

	@Test
	void theMedianOfTwoWholeTimesStaysWhole() {
		RunLog log = new RunLog();
		log.record(run(F7, true, 358_000L, 300), 1, false);
		log.record(run(F7, true, 361_000L, 300), 2, false);
		assertEquals(OptionalLong.of(360_000), log.median(F7), "5:59.5 can't be told in whole seconds: 6:00");
		log.record(run(F7, true, 3_600_000L, 300), 3, false);
		log.record(run(F7, true, 3_600_000L, 300), 4, false);
		assertEquals(OptionalLong.of(1_981_000), log.median(F7), "half a second up, as 5:59.5 was");
	}

	@Test
	void itGoesThroughJsonUnchanged() {
		RunLog log = new RunLog();
		log.record(run(F7, true, 361_200L, 301), 1000, false);
		log.record(run(F7, false, null, null), 2000, false);
		log.record(run(M7, true, 401_000L, 300), 3000, false);
		RunLog back = RunLog.fromJson(log.toJson());
		assertEquals(log.runs(F7), back.runs(F7));
		assertEquals(log.runs(M7), back.runs(M7));
		assertEquals(61_300, back.runs(F7).getLast().splits().get(Split.BLOOD_OPEN));
		assertTrue(back.runs(F7).getFirst().time().isEmpty(), "unknown stays unknown, not 0");
		assertTrue(back.runs(F7).getFirst().score().isEmpty());
	}

	@Test
	void whatItDoesNotKnowIsWrittenBack() {
		JsonObject root = JsonParser.parseString("""
				{"version": 2, "note": {"a": 1}, "floors": {"F7": [{"date": 5, "won": true, "time": 361200, "mood": "good"}],
				 "F99": [1, 2], "Q3": {"x": 1}}}""").getAsJsonObject();
		RunLog log = RunLog.fromJson(root);
		assertEquals(1, log.runs(F7).size());
		JsonObject out = log.toJson();
		assertEquals(root.get("note"), out.get("note"));
		assertEquals(root.getAsJsonObject("floors").get("Q3"), out.getAsJsonObject("floors").get("Q3"));
		assertEquals(root.getAsJsonObject("floors").get("F99"), out.getAsJsonObject("floors").get("F99"));
		assertEquals(RunLog.VERSION, out.get("version").getAsInt());
	}

	@Test
	void brokenEntriesAreSkippedAndTheRestRead() {
		RunLog log = RunLog.fromJson(JsonParser.parseString("""
				{"floors": {"F7": [
				  {"date": 3, "won": true, "time": -5, "score": "lots", "splits": {"end": 300000, "nope": 1, "boss": "x"}},
				  {"won": true}, {"date": 1, "won": "yes"}, "run", null, {"date": 2.5, "won": true},
				  {"date": 1, "won": false, "time": 1.5e5, "rank": " "}
				], "M7": "none"}}""").getAsJsonObject());
		List<RunLog.Entry> runs = log.runs(F7);
		assertEquals(List.of(3L, 1L), runs.stream().map(RunLog.Entry::date).toList());
		assertTrue(runs.getFirst().time().isEmpty());
		assertTrue(runs.getFirst().score().isEmpty());
		assertEquals(300_000, runs.getFirst().splits().get(Split.END));
		assertFalse(runs.getFirst().splits().known(Split.BOSS));
		assertFalse(runs.getFirst().whole(), "not said: counts may be short");
		assertEquals(OptionalLong.of(150_000), runs.getLast().time());
		assertTrue(runs.getLast().rank().isEmpty());
		assertTrue(log.runs(M7).isEmpty());
		assertTrue(RunLog.fromJson(null).floors().isEmpty());
		assertTrue(RunLog.fromJson(JsonParser.parseString("[]")).floors().isEmpty());
	}

	@Test
	void aFileWithMoreThanFiftyKeepsTheNewest() {
		JsonObject root = new RunLog().toJson();
		com.google.gson.JsonArray a = new com.google.gson.JsonArray();
		for (int i = 60; i >= 1; i--) {
			JsonObject e = new JsonObject();
			e.addProperty("date", i);
			e.addProperty("won", true);
			a.add(e);
		}
		root.getAsJsonObject("floors").add("F7", a);
		List<RunLog.Entry> runs = RunLog.fromJson(root).runs(F7);
		assertEquals(RunLog.KEEP, runs.size());
		assertEquals(60, runs.getFirst().date());
		assertEquals(11, runs.getLast().date());
	}

	@Test
	void theFileSurvivesARestartAndABrokenOneIsKept(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("dungeonkit-runs.json");
		List<String> reports = new ArrayList<>();
		RunLogStore store = new RunLogStore(file, (message, cause) -> reports.add(message));
		RunLog log = store.load();
		assertTrue(log.floors().isEmpty(), "no file yet");
		log.record(run(F7, true, 361_200L, 301), 1000, false);
		assertTrue(store.save(log));
		RunLog again = new RunLogStore(file, (message, cause) -> reports.add(message)).load();
		assertEquals(log.runs(F7), again.runs(F7));
		assertTrue(reports.isEmpty());

		Files.writeString(file, "{\"floors\": {\"F7\": [", StandardCharsets.UTF_8);
		RunLog broken = store.load();
		assertTrue(broken.floors().isEmpty());
		assertEquals(1, reports.size(), reports.toString());
		assertTrue(reports.getFirst().startsWith("Run log file unreadable"), reports.getFirst());
		assertTrue(Files.readString(store.backupFile()).startsWith("{\"floors\""), "the old file is kept");
	}
}
