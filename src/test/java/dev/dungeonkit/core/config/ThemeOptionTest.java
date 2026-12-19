package dev.dungeonkit.core.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** "Theme" saves an id (docs/DESIGN.md "Theme packs"): old configs read the same, a missing pack's id is kept. */
class ThemeOptionTest {
	@AfterEach
	void builtInsAgain() {
		ThemeRegistry.install(ThemeRegistry.BUILT_IN);
	}

	private static Config read(String json) {
		Config c = new Config();
		c.read(JsonParser.parseString(json).getAsJsonObject());
		return c;
	}

	@ParameterizedTest
	@CsvSource({"CRYPTLIGHT, cryptlight", "VIGIL, vigil", "COMPETITIVE, competitive", "Competitive, competitive"})
	void anOldConfigReadsTheSameTheme(String saved, String id) {
		// A config.json as older versions wrote it: the enum's name.
		Config c = read("{\"version\": 1, \"global\": {\"theme\": \"" + saved + "\", \"panelBackground\": false}, \"features\": {}}");
		assertEquals(id, c.global().themeId(Config.THEME));
		assertEquals(id, c.toJson().getAsJsonObject("global").get("theme").getAsString(), "saved in lower case");
	}

	@Test
	void aPacksIdIsKeptWhileThePackIsMissing() {
		Config c = read("{\"version\": 1, \"global\": {\"theme\": \"ember\"}}");
		assertEquals("ember", c.global().themeId(Config.THEME));
		assertEquals("ember", c.toJson().getAsJsonObject("global").get("theme").getAsString());
		assertEquals("cryptlight", ThemeRegistry.installed().byId("ember").id(), "drawn as Cryptlight meanwhile");
	}

	@ParameterizedTest
	@CsvSource({"'not a theme!'", "''", "'../x'", "'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa'"})
	void anythingThatCantBeAnIdIsTheDefault(String saved) {
		Config c = read("{\"version\": 1, \"global\": {\"theme\": \"" + saved + "\"}}");
		assertEquals("cryptlight", c.global().themeId(Config.THEME));
	}

	@Test
	void aNumberOrNothingIsTheDefault() {
		assertEquals("cryptlight", read("{\"global\": {\"theme\": 3}}").global().themeId(Config.THEME));
		assertEquals("cryptlight", read("{\"global\": {}}").global().themeId(Config.THEME));
	}

	@Test
	void theEnumStillSetsIt() {
		Config c = new Config();
		c.global().set(Config.THEME, HudTheme.VIGIL);
		assertEquals("vigil", c.global().themeId(Config.THEME));
	}

	@Test
	void setOffersEveryInstalledThemeAndTakesOnlyThose() {
		ThemeRegistry.install(ThemePacks.read(List.of(new ThemePacks.Source("Ember", "{\"name\": \"Ember\"}"))));
		Config c = new Config();
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive", "ember"), SetCommand.complete(c, "theme ").words());
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(c, "theme Ember"));
		assertEquals("ember", c.global().themeId(Config.THEME));
		assertEquals("Ember", c.global().specOf(Config.THEME) instanceof OptionSpec.ThemeOption t ? t.format("ember") : "");
		CommandProblem p = assertInstanceOf(CommandProblem.class, SetCommand.run(c, "theme emberr"));
		assertTrue(p.toString().contains("Ember"), p.toString());
		assertEquals("ember", c.global().themeId(Config.THEME), "a typo changes nothing");
	}

	@Test
	void aPackThatGoesKeepsItsIdAndComesBack() {
		ThemeRegistry.install(ThemePacks.read(List.of(new ThemePacks.Source("Ember", "{}"))));
		Config c = new Config();
		c.global().set(Config.THEME, "ember");
		ThemeRegistry.install(ThemeRegistry.BUILT_IN);
		assertEquals("ember", c.global().themeId(Config.THEME));
		JsonObject saved = c.toJson();
		ThemeRegistry.install(ThemePacks.read(List.of(new ThemePacks.Source("Ember", "{}"))));
		Config again = new Config();
		again.read(saved);
		assertEquals("ember", ThemeRegistry.installed().byId(again.global().themeId(Config.THEME)).id());
	}

	@Test
	void aSwitchToAPackIsNoticed() {
		Config c = new Config();
		ThemeSwitch s = new ThemeSwitch(c);
		c.global().set(Config.THEME, "ember");
		assertTrue(s.takeSwitch());
		c.global().set(Config.THEME, "EMBER");
		assertEquals(false, s.takeSwitch(), "the same id in another case");
	}
}
