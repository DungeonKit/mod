package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ConfigStore;
import dev.dungeonkit.core.config.FeatureSettings;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigStoreTest {
	@TempDir Path dir;
	final List<String> reports = new ArrayList<>();

	ConfigStore store(Path file) {
		return new ConfigStore(file, (msg, e) -> reports.add(msg));
	}

	@Test
	void missingFileGivesDefaultsQuietly() {
		Config c = new Config();
		FeatureSettings f = c.register(ConfigTest.splits());
		store(dir.resolve("dungeonkit.json")).load(c);
		assertTrue(f.enabled());
		assertTrue(reports.isEmpty());
	}

	@Test
	void saveThenLoadRoundTrips() throws Exception {
		Path file = dir.resolve("sub/dungeonkit.json");
		Config a = new Config();
		FeatureSettings f = a.register(ConfigTest.splits());
		f.toggle();
		f.options().set("rows", 8);
		a.global().set(Config.HUD_SCALE, 75);
		assertTrue(store(file).save(a));
		assertTrue(Files.exists(file));
		assertFalse(Files.exists(file.resolveSibling("dungeonkit.json.tmp")));

		Config b = new Config();
		FeatureSettings g = b.register(ConfigTest.splits());
		store(file).load(b);
		assertEquals(a.toJson(), b.toJson());
		assertFalse(g.enabled());
		assertEquals(8, g.options().integer("rows"));
		assertTrue(reports.isEmpty());
	}

	@Test
	void saveOverwritesExistingFile() throws Exception {
		Path file = dir.resolve("dungeonkit.json");
		Files.writeString(file, "{\"global\":{\"hudScale\":50}}");
		Config c = new Config();
		c.global().set(Config.HUD_SCALE, 180);
		assertTrue(store(file).save(c));
		assertTrue(Files.readString(file).contains("180"));
	}

	@Test
	void corruptFileFallsBackAndIsBackedUp() throws Exception {
		Path file = dir.resolve("dungeonkit.json");
		String garbage = "{\"global\": {\"hudScale\": 150,,, oops";
		Files.writeString(file, garbage);
		Config c = new Config();
		FeatureSettings f = c.register(ConfigTest.splits());
		c.global().set(Config.HUD_SCALE, 130);
		store(file).load(c);
		assertEquals(100, c.global().integer(Config.HUD_SCALE));
		assertTrue(f.enabled());
		Path bak = dir.resolve("dungeonkit.json.bak");
		assertEquals(garbage, Files.readString(bak));
		assertEquals(1, reports.size());
	}

	@Test
	void nonObjectFilesAreCorruptButBlankIsJustEmpty() throws Exception {
		Path file = dir.resolve("dungeonkit.json");
		for (String content : List.of("[1,2,3]", "", "42")) {
			Files.writeString(file, content);
			store(file).load(new Config());
		}
		assertEquals(2, reports.size(), "a blank file reads as missing (no report, no backup)");
		assertTrue(Files.exists(dir.resolve("dungeonkit.json.bak")));
	}

	/** A Notepad-saved file (byte-order mark) keeps its settings instead of falling back to defaults. */
	@Test
	void byteOrderMarkFileStillLoads() throws Exception {
		Path file = dir.resolve("dungeonkit.json");
		Files.writeString(file, "\uFEFF{\"global\": {\"hudScale\": 150}}");
		Config c = new Config();
		store(file).load(c);
		assertEquals(150, c.global().integer(Config.HUD_SCALE));
		assertTrue(reports.isEmpty());
	}
}
