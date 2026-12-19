package dev.dungeonkit.core.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.dungeonkit.core.model.Floor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitBestsTest {
	private static final Split[] EVERY_FLOOR = {Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.END};

	/** Times of the splits every floor has, in order: blood opened, blood cleared, boss, end. */
	private static SplitTimes times(long... ms) {
		SplitTimes t = SplitTimes.NONE;
		for (int i = 0; i < ms.length; i++) t = t.with(EVERY_FLOOR[i], ms[i]);
		return t;
	}

	@Test
	void firstRunSetsEveryKnownSplit() {
		SplitBests b = new SplitBests();
		assertTrue(b.of(F7).isEmpty());
		EnumSet<Split> improved = b.record(F7, times(61_000, -1, 212_000, 400_000));
		assertEquals(EnumSet.of(Split.BLOOD_OPEN, Split.BOSS, Split.END), improved);
		assertEquals(61_000, b.of(F7).get(Split.BLOOD_OPEN));
		assertFalse(b.of(F7).known(Split.BLOOD_CLEARED));
	}

	@Test
	void onlyFasterTimesReplaceBestsPerSplit() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_000, 150_000, 212_000, 400_000));
		EnumSet<Split> improved = b.record(F7, times(60_000, 155_000, 212_000, 410_000));
		assertEquals(EnumSet.of(Split.BLOOD_OPEN), improved, "ties and slower times don't count");
		assertEquals(60_000, b.of(F7).get(Split.BLOOD_OPEN));
		assertEquals(150_000, b.of(F7).get(Split.BLOOD_CLEARED));
		assertEquals(400_000, b.of(F7).get(Split.END));
	}

	@Test
	void floorsAreSeparateAndMasterIsNotNormal() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_000));
		b.record(M3, times(30_000));
		assertEquals(61_000, b.of(F7).get(Split.BLOOD_OPEN));
		assertEquals(30_000, b.of(M3).get(Split.BLOOD_OPEN));
		assertTrue(b.of(new Floor(false, 3)).isEmpty());
		assertTrue(b.clear(M3));
		assertFalse(b.clear(M3));
	}

	@Test
	void exactTimesAreComparedToTheMillisecond() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_250, -1, -1, 400_420));
		assertEquals(EnumSet.of(Split.END), b.record(F7, times(61_260, -1, -1, 400_410)));
		assertEquals(times(61_250, -1, -1, 400_410), b.of(F7));
	}

	@Test
	void withinTheSecondOfAWholeBestAnExactTimeSharpensItWithoutBeingABest() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_000, 150_000, 212_000, 400_000));
		assertEquals(EnumSet.of(Split.BLOOD_CLEARED), b.record(F7, times(61_900, 149_999, 213_100, 400_001)));
		assertEquals(times(61_900, 149_999, 212_000, 400_001), b.of(F7));
	}

	@Test
	void aWholeTimeInTheSecondOfAnExactBestChangesNothing() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_900, 150_000, 212_000, 400_700));
		assertEquals(EnumSet.of(Split.END), b.record(F7, times(61_000, 150_000, 212_000, 399_000)));
		assertEquals(61_900, b.of(F7).get(Split.BLOOD_OPEN), "61 s may have been 61.95");
		assertEquals(399_000, b.of(F7).get(Split.END));
	}

	@Test
	void zeroAndUnknownTimesNeverBecomeBests() {
		SplitBests b = new SplitBests();
		assertTrue(b.record(F7, times(0, -1)).isEmpty());
		assertTrue(b.of(F7).isEmpty());
		assertEquals("{}", b.toJson().get("floors").toString(), "no empty floor entry left behind");
	}

	@Test
	void jsonRoundTrip() {
		SplitBests b = new SplitBests();
		b.record(F7, times(61_000, 150_000, 212_000, 400_000));
		b.record(Floor.ENTRANCE, times(-1, -1, -1, 180_000));
		SplitBests back = SplitBests.fromJson(JsonParser.parseString(b.toJson().toString()));
		assertEquals(b.of(F7), back.of(F7));
		assertEquals(180_000, back.of(Floor.ENTRANCE).get(Split.END));
		assertEquals(b.toJson(), back.toJson());
	}

	@Test
	void junkIsSkippedNotFatal() {
		String json = """
				{"version": 99, "floors": {
				  "F7": {"blood_open": 61000, "boss": "fast", "end": -5, "mystery": 1, "blood_cleared": 1.5e5},
				  "F9": {"end": 1000},
				  "m3": {"end": 90000},
				  "E": [1, 2],
				  "F1": {"end": null, "boss": {"x": 1}},
				  "F2": {"end": NaN}
				}}""";
		SplitBests b = SplitBests.fromJson(JsonParser.parseString(json));
		assertEquals(61_000, b.of(F7).get(Split.BLOOD_OPEN));
		assertEquals(150_000, b.of(F7).get(Split.BLOOD_CLEARED));
		assertFalse(b.of(F7).known(Split.BOSS));
		assertFalse(b.of(F7).known(Split.END));
		assertEquals(90_000, b.of(M3).get(Split.END), "floor codes are case-insensitive");
		assertTrue(b.of(Floor.ENTRANCE).isEmpty());
		assertTrue(b.of(new Floor(false, 1)).isEmpty());
		assertTrue(b.of(new Floor(false, 2)).isEmpty());
	}

	@Test
	void bossPhasesGetBestsUnderTheirOwnKeys() {
		SplitBests b = new SplitBests();
		SplitTimes run = times(61_000, 150_000, 212_000, 520_000).with(Split.STORM, 250_000)
				.with(Split.GOLDOR, 300_000).with(Split.NECRON, 380_000).with(Split.WITHER_KING, 430_000);
		EnumSet<Split> m7 = EnumSet.allOf(Split.class);
		m7.removeIf(s -> s.bossStep().isPresent()); // floors 1 to 6 only
		assertEquals(m7, b.record(SplitStates.M7, run));
		String json = b.toJson().toString();
		for (String key : List.of("\"storm\":250000", "\"goldor\":300000", "\"necron\":380000",
				"\"wither_king\":430000")) {
			assertTrue(json.contains(key), key);
		}
		assertEquals(run, SplitBests.fromJson(JsonParser.parseString(json)).of(SplitStates.M7));
	}

	@Test
	void fileFromBeforeBossPhasesStillLoadsAndGainsThem() {
		SplitBests b = SplitBests.fromJson(JsonParser.parseString("""
				{"version":1,"floors":{"F7":{"blood_open":61000,"blood_cleared":150000,"boss":212000,"end":400000}}}"""));
		assertEquals(times(61_000, 150_000, 212_000, 400_000), b.of(F7));
		assertEquals(EnumSet.of(Split.STORM),
				b.record(F7, times(70_000, 160_000, 220_000, 410_000).with(Split.STORM, 260_000)));
		assertEquals(400_000, b.of(F7).get(Split.END));
	}

	@Test
	void phasesOfAnotherFloorInTheFileAreSkipped() {
		SplitBests b = SplitBests.fromJson(JsonParser.parseString("""
				{"floors": {"F7": {"wither_king": 1000, "storm": 2000}, "M3": {"storm": 1000}}}"""));
		assertEquals(SplitTimes.NONE.with(Split.STORM, 2_000), b.of(F7));
		assertTrue(b.of(M3).isEmpty());
	}

	@Test
	void nonObjectRootsGiveEmptyBests() {
		for (String json : new String[] {"[]", "3", "null", "{}", "{\"floors\": 4}"}) {
			assertTrue(SplitBests.fromJson(JsonParser.parseString(json)).toJson().getAsJsonObject("floors").isEmpty(),
					json);
		}
		assertTrue(SplitBests.fromJson(null).of(F7).isEmpty());
	}

	@Test
	void storeRoundTripsAndToleratesMissingFile(@TempDir Path dir) {
		List<String> reports = new ArrayList<>();
		SplitBestsStore store = new SplitBestsStore(dir.resolve("sub/splits.json"), (m, e) -> reports.add(m));
		assertTrue(store.load().of(F7).isEmpty());
		SplitBests b = new SplitBests();
		b.record(F7, times(61_000, 150_000, 212_000, 400_000));
		assertTrue(store.save(b));
		assertEquals(b.toJson(), store.load().toJson());
		assertTrue(reports.isEmpty());
		assertFalse(Files.exists(dir.resolve("sub/splits.json.tmp")));
	}

	@Test
	void corruptFileIsBackedUpAndReported(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("splits.json");
		Files.writeString(file, "{ not json", StandardCharsets.UTF_8);
		List<String> reports = new ArrayList<>();
		SplitBestsStore store = new SplitBestsStore(file, (m, e) -> reports.add(m));
		assertTrue(store.load().of(F7).isEmpty());
		assertEquals(1, reports.size());
		assertEquals("{ not json", Files.readString(store.backupFile(), StandardCharsets.UTF_8));
	}

	@Test
	void onlyAFileThatCannotBeReadIsUnreadable(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("splits.json");
		SplitBestsStore store = new SplitBestsStore(file, (m, e) -> { });
		store.load();
		assertFalse(store.unreadable(), "missing");
		Files.writeString(file, "{ not json", StandardCharsets.UTF_8);
		store.load();
		assertTrue(store.unreadable());
		Files.writeString(file, "{}", StandardCharsets.UTF_8);
		store.load();
		assertFalse(store.unreadable());
	}

	private static SplitTimes f7(long... bossToEnd) {
		Split[] splits = {Split.BOSS, Split.STORM, Split.GOLDOR, Split.NECRON, Split.END};
		SplitTimes t = SplitTimes.NONE;
		for (int i = 0; i < splits.length; i++) if (bossToEnd[i] > 0) t = t.with(splits[i], bossToEnd[i]);
		return t;
	}

	@Test
	void theFightIsTheBestSegmentsAfterTheBossRoom() {
		SplitBests b = new SplitBests();
		assertEquals(SplitTimes.UNKNOWN, b.fight(F7));
		b.record(F7, f7(400_000, 460_000, 520_000, 600_000, 700_000));
		assertEquals(300_000, b.fight(F7));
		// Entered sooner, fought longer, but Storm's phase was quicker: 60 + 50 + 80 + 100.
		b.record(F7, f7(300_000, 400_000, 450_000, 560_000, 690_000));
		assertEquals(290_000, b.fight(F7), "not the 390 s of End minus Boss");
		assertEquals(390_000, b.of(F7).get(Split.END) - b.of(F7).get(Split.BOSS));
	}

	@Test
	void theFightIsUnknownWhileAPhaseIsMissing() {
		SplitBests b = new SplitBests();
		b.record(F7, f7(400_000, 460_000, -1, 600_000, 700_000));
		assertEquals(SplitTimes.UNKNOWN, b.fight(F7));
		b.record(M3, times(-1, -1, 300_000, 400_500));
		assertEquals(100_000, b.fight(M3), "what comes before the boss room doesn't matter; known to the second");
		assertEquals(SplitTimes.UNKNOWN, SplitBests.fromJson(JsonParser.parseString(
				"{\"version\":1,\"floors\":{\"M3\":{\"boss\":300000,\"end\":400000}}}")).fight(M3), "a file without segments");
		b.record(Floor.ENTRANCE, times(60_000, 150_000, -1, 400_000));
		assertEquals(SplitTimes.UNKNOWN, b.fight(Floor.ENTRANCE), "no boss room, no boss fight");
	}
}
