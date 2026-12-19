package dev.dungeonkit.core.io;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFileTest {
	@TempDir Path dir;
	final List<String> reports = new ArrayList<>();

	JsonFile file(String name) {
		return new JsonFile(dir.resolve(name), "Config", (m, e) -> reports.add(m));
	}

	static JsonObject obj(String key, int value) {
		JsonObject o = new JsonObject();
		o.addProperty(key, value);
		return o;
	}

	@Test
	void missingFileIsEmptyQuietly() {
		assertTrue(file("a.json").read().isEmpty());
		assertTrue(reports.isEmpty());
	}

	@Test
	void writeThenReadRoundTripsAndCreatesDirectories() {
		JsonFile f = new JsonFile(dir.resolve("sub/deeper/a.json"), "Config", (m, e) -> reports.add(m));
		assertTrue(f.write(obj("x", 3)));
		assertEquals(3, f.read().orElseThrow().get("x").getAsInt());
		assertFalse(Files.exists(dir.resolve("sub/deeper/a.json.tmp")), "temp file moved away");
		assertTrue(reports.isEmpty());
	}

	/** Regression: a file saved by Windows Notepad starts with a byte-order mark and still reads. */
	@Test
	void leadingByteOrderMarkIsIgnored() throws Exception {
		Files.writeString(dir.resolve("a.json"), "\uFEFF{\"x\": 5}", StandardCharsets.UTF_8);
		JsonFile f = file("a.json");
		assertEquals(5, f.read().orElseThrow().get("x").getAsInt());
		assertTrue(reports.isEmpty());
		assertFalse(Files.exists(f.backupFile()));
	}

	/** Regression: an empty file never replaces a good {@code .bak} (from an earlier broken file) with nothing. */
	@Test
	void blankFileIsEmptyQuietlyAndKeepsAnOlderBackup() throws Exception {
		JsonFile f = file("a.json");
		Files.writeString(f.backupFile(), "{ the player's old broken file");
		for (String blank : List.of("", "   \n\t", "\uFEFF")) {
			Files.writeString(f.file(), blank, StandardCharsets.UTF_8);
			assertTrue(f.read().isEmpty());
		}
		assertTrue(reports.isEmpty());
		assertEquals("{ the player's old broken file", Files.readString(f.backupFile()));
		assertTrue(f.writable());
	}

	@Test
	void brokenFileIsBackedUpAndReported() throws Exception {
		JsonFile f = file("a.json");
		for (String broken : List.of("{ nope", "[1, 2]", "42", "\"text\"", "{\"a\": 1} trailing")) {
			Files.writeString(f.file(), broken);
			assertTrue(f.read().isEmpty(), broken);
			assertEquals(broken, Files.readString(f.backupFile()));
		}
		assertEquals(5, reports.size());
		assertTrue(reports.getFirst().startsWith("Config file unreadable"));
		assertTrue(f.writable(), "backed up, so saving over it is safe");
	}

	/** Regression: if the broken file can't be backed up, the first save must not overwrite the only copy. */
	@Test
	void brokenFileThatCannotBeBackedUpBlocksWrites() throws Exception {
		JsonFile f = file("a.json");
		Files.writeString(f.file(), "{ the only copy");
		// A non-empty directory where the backup should go makes the copy fail.
		Files.createDirectories(f.backupFile());
		Files.writeString(f.backupFile().resolve("x"), "x");
		assertTrue(f.read().isEmpty());
		assertFalse(f.writable());
		assertFalse(f.write(obj("x", 1)));
		assertEquals("{ the only copy", Files.readString(f.file()));
		assertEquals(1, reports.size());
		assertTrue(reports.getFirst().contains("won't be saved"));
	}

	@Test
	void leftoverTempFileFromACrashIsOverwritten() throws Exception {
		JsonFile f = file("a.json");
		Files.writeString(dir.resolve("a.json.tmp"), "half a fi");
		assertTrue(f.write(obj("x", 2)));
		assertEquals(2, f.read().orElseThrow().get("x").getAsInt());
		assertFalse(Files.exists(dir.resolve("a.json.tmp")));
	}

	@Test
	void failedWriteIsReportedNotThrown() throws Exception {
		// The target is a non-empty directory: the move fails.
		Path target = dir.resolve("a.json");
		Files.createDirectories(target);
		Files.writeString(target.resolve("x"), "x");
		JsonFile f = file("a.json");
		assertFalse(f.write(obj("x", 1)));
		assertEquals(1, reports.size());
		assertTrue(reports.getFirst().startsWith("Could not save config"));
		assertFalse(Files.exists(dir.resolve("a.json.tmp")), "temp file cleaned up");
	}

	/** Regression: the atomic move replaced the link itself, so a config shared between instances split on the first save. */
	@Test
	void savingThroughASymbolicLinkKeepsTheLink() throws Exception {
		Path shared = Files.createDirectories(dir.resolve("shared")).resolve("real.json");
		Files.writeString(shared, "{\"x\": 1}");
		Path middle = Files.createSymbolicLink(dir.resolve("middle.json"), Path.of("shared", "real.json"));
		JsonFile f = file("a.json");
		Files.createSymbolicLink(f.file(), middle);
		assertTrue(f.write(obj("x", 2)));
		assertTrue(Files.isSymbolicLink(f.file()));
		assertTrue(Files.isSymbolicLink(middle));
		assertTrue(Files.readString(shared).contains("2"));
		assertEquals(2, f.read().orElseThrow().get("x").getAsInt());
		try (var left = Files.list(shared.getParent())) {
			assertEquals(1, left.count(), "no temp file left next to the real one");
		}
		assertTrue(reports.isEmpty());
	}

	@Test
	void danglingLinkIsMissingAndSavingCreatesItsTarget() throws Exception {
		JsonFile f = file("a.json");
		Files.createSymbolicLink(f.file(), Path.of("gone", "real.json"));
		assertTrue(f.read().isEmpty());
		assertTrue(f.write(obj("x", 3)));
		assertTrue(Files.isSymbolicLink(f.file()));
		assertEquals(3, f.read().orElseThrow().get("x").getAsInt());
	}

	@Test
	void linkLoopIsReportedNotThrown() throws Exception {
		JsonFile f = file("a.json");
		Files.createSymbolicLink(f.file(), Path.of("b.json"));
		Files.createSymbolicLink(dir.resolve("b.json"), Path.of("a.json"));
		assertFalse(f.write(obj("x", 1)));
		assertEquals(1, reports.size());
		assertTrue(reports.getFirst().startsWith("Could not save config"));
	}
}
