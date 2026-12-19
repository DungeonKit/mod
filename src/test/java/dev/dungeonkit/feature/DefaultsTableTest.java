package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.hud.HudTheme;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * docs/DEFAULTS.md lists what a fresh install gets. This keeps it true: every feature, option and general setting has a row,
 * the row's default is the one in the code, and no row names a setting that doesn't exist.
 */
class DefaultsTableTest {
	private static final Path TABLE = Path.of("docs/DEFAULTS.md");
	private static final Pattern ROW = Pattern.compile("^\\| `([A-Za-z0-9_.]+)` \\| ([^|]+?) \\|");

	@Test
	void everySettingHasARowWithItsDefault() throws IOException {
		Map<String, String> rows = rows();
		Map<String, Object> code = defaults();
		for (Map.Entry<String, Object> e : code.entrySet()) {
			String cell = rows.get(e.getKey());
			assertNotNull(cell, "docs/DEFAULTS.md has no row for " + e.getKey());
			assertEquals(expected(e.getValue()), normalise(cell, e.getValue()), "default of " + e.getKey());
		}
		for (String id : rows.keySet()) assertTrue(code.containsKey(id), "docs/DEFAULTS.md names an unknown setting: " + id);
	}

	@Test
	void theTableListsTheFeaturesInTheOrderOfTheirSettings() throws IOException {
		Map<String, String> rows = rows();
		// Each option follows its feature, so the table reads like the settings screen's cards.
		String feature = null;
		for (String id : rows.keySet()) {
			int dot = id.indexOf('.');
			if (dot < 0) feature = id;
			else assertEquals(feature, id.substring(0, dot), "option out of place: " + id);
		}
	}

	@Test
	void theCompetitiveColumnIsWhatTheCodeTakes() throws IOException {
		Config config = new Config();
		for (FeatureSpec f : SettingsWordingTest.SPECS) config.register(f);
		Map<String, String> cells = competitive();
		for (Map.Entry<String, String> e : cells.entrySet()) {
			String key = e.getKey(), cell = e.getValue().trim();
			boolean own = ThemeDefaults.keys(HudTheme.COMPETITIVE).contains(key);
			if (cell.isEmpty()) {
				assertFalse(own, "Competitive sets " + key + " but its cell is blank");
				continue;
			}
			assertTrue(own, "Competitive's cell for " + key + " isn't in ThemeDefaults: " + cell);
			Object value = ThemeDefaults.defaultOf(config, HudTheme.COMPETITIVE, key).orElseThrow();
			String first = cell.split(":", 2)[0];
			assertEquals(expected(value), normalise(first, value), "Competitive's " + key);
		}
		for (String key : ThemeDefaults.keys(HudTheme.COMPETITIVE)) assertTrue(cells.containsKey(key), "no row for " + key);
	}

	private static Map<String, Object> defaults() {
		Map<String, Object> out = new LinkedHashMap<>();
		for (FeatureSpec f : SettingsWordingTest.SPECS) {
			out.put(f.id(), f.enabledByDefault());
			for (OptionSpec<?> o : f.options()) out.put(f.id() + "." + o.key(), o.defaultValue());
		}
		for (OptionSpec<?> o : new Config().global().specs()) out.put(o.key(), o.defaultValue());
		return out;
	}

	private static String expected(Object value) {
		if (value instanceof Boolean b) return b ? "on" : "off";
		if (value instanceof Enum<?> e) return e.name().toLowerCase(Locale.ROOT);
		return String.valueOf(value);
	}

	/** "30%" counts as 30, "boss only" as "boss_only". */
	private static String normalise(String cell, Object value) {
		String c = cell.trim().toLowerCase(Locale.ROOT);
		if (value instanceof Integer) {
			Matcher m = Pattern.compile("^-?\\d+").matcher(c);
			return m.find() ? m.group() : c;
		}
		return c.replace(' ', '_');
	}

	/** The last column of each row, by its setting. */
	private static Map<String, String> competitive() throws IOException {
		Map<String, String> out = new LinkedHashMap<>();
		for (String line : Files.readAllLines(TABLE)) {
			Matcher m = ROW.matcher(line);
			if (!m.find()) continue;
			String[] cols = line.split("\\|", -1);
			// "| a | b | c | d |" splits into "", a, b, c, d, "".
			assertEquals(6, cols.length, "four columns: " + line);
			out.put(m.group(1), cols[4]);
		}
		return out;
	}

	private static Map<String, String> rows() throws IOException {
		Map<String, String> rows = new LinkedHashMap<>();
		for (String line : Files.readAllLines(TABLE)) {
			Matcher m = ROW.matcher(line);
			if (m.find()) assertNull(rows.put(m.group(1), m.group(2)), "two rows for " + m.group(1));
		}
		assertFalse(rows.isEmpty(), "docs/DEFAULTS.md has no table");
		return rows;
	}
}
