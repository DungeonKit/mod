package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.config.ThemeSwitch;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.command.ChatLine;
import dev.dungeonkit.ui.command.DkReplies;
import dev.dungeonkit.ui.command.Reply;
import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeProblem;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Each theme's own defaults, on a config with every real feature: offered on a switch, taken only when asked, never over the player's own. */
class ThemeDefaultsTest {
	private Config config;
	private DkReplies replies;

	@BeforeEach
	void setUp() {
		config = new Config();
		for (FeatureSpec f : SettingsWordingTest.SPECS) config.register(f);
		replies = new DkReplies(config, () -> 2);
	}

	@Test
	void everyOverrideIsARealSettingWithAValueItCanHoldAndDiffersFromCryptlight() {
		assertTrue(ThemeDefaults.keys(HudTheme.CRYPTLIGHT).isEmpty(), "Cryptlight's defaults are the registered ones");
		assertFalse(ThemeDefaults.keys(HudTheme.COMPETITIVE).isEmpty());
		for (String key : ThemeDefaults.keys(HudTheme.COMPETITIVE)) {
			Object own = ThemeDefaults.defaultOf(config, HudTheme.COMPETITIVE, key).orElseThrow(() -> new AssertionError("unknown " + key));
			Object registered = ThemeDefaults.defaultOf(config, HudTheme.CRYPTLIGHT, key).orElseThrow();
			assertNotEquals(registered, own, key);
			assertEquals(registered.getClass(), own.getClass(), key);
			int dot = key.indexOf('.');
			if (dot > 0) {
				OptionSpec<?> spec = config.feature(key.substring(0, dot)).orElseThrow().options().specOf(key.substring(dot + 1));
				assertEquals(own, spec.coerce(own), "in range: " + key);
			}
		}
	}

	@Test
	void aFreshInstallIsCryptlightAndNeedsNothingTaken() {
		assertTrue(ThemeDefaults.offer(config, HudTheme.CRYPTLIGHT).isEmpty());
		assertNull(replies.themeOffer());
		assertEquals(7, ThemeDefaults.offer(config, HudTheme.COMPETITIVE).size());
	}

	@Test
	void switchingOffersAndChangesNothingUntilAsked() {
		ThemeSwitch sw = new ThemeSwitch(config);
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		assertTrue(sw.takeSwitch());
		assertFalse(sw.takeSwitch(), "said once");
		Reply offer = replies.themeOffer();
		assertNotNull(offer);
		assertEquals("[DK] Competitive has its own defaults for 7 settings · use them", offer.plain());
		ChatLine line = offer.lines().getFirst();
		assertTrue(line.spans().stream().anyMatch(s -> DkReplies.THEME_DEFAULTS.equals(s.command())));
		assertTrue(line.spans().stream().flatMap(s -> s.hover().stream()).anyMatch(h -> h.text().contains("Terminal helper: Panes marked in order: 1")),
				"the tooltip names each change");
		for (FeatureSettings f : config.features()) assertTrue(f.isDefault(), "unchanged until asked: " + f.id());
	}

	@Test
	void takingThemAppliesEachAndNamesIt() {
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		int[] saves = {0};
		config.addListener(() -> saves[0]++);
		Reply r = replies.themeDefaults();
		assertEquals(1, saves[0], "one save");
		assertEquals(Reply.Kind.CONFIRM, r.kind());
		assertEquals(8, r.lines().size());
		assertEquals("[DK] Competitive's defaults taken", r.lines().getFirst().plain());
		assertTrue(r.plain().contains("Starred mobs: Mobs panel off (was on)"), r.plain());
		assertFalse(option("starred_mobs", "panel"));
		assertEquals(1, config.feature("terminal_helper").orElseThrow().options().integer("panes_ahead"));
		assertFalse(option("teammates", "back_toast"));
		assertFalse(option("creeper_beams", "pair_lines"));
		assertFalse(option("terminal_progress", "names"));
		assertTrue(option("starred_mobs", "minibosses"), "what Competitive doesn't name stays");
		assertNull(replies.themeOffer(), "nothing left to offer");
		assertTrue(replies.themeDefaults().plain().contains("all set"));
		for (ChatLine l : r.lines()) assertTrue(HudEditorTest.vanillaWidth(l.plain()) <= 320, l.plain());
		assertTrue(HudEditorTest.vanillaWidth("[DK] Competitive has its own defaults for 7 settings · use them") <= 320);
	}

	@Test
	void thePlayersOwnValuesAreKept() {
		config.feature("terminal_helper").orElseThrow().options().set("panes_ahead", 2);
		List<ThemeDefaults.Change> taken = ThemeDefaults.apply(config, HudTheme.COMPETITIVE);
		assertEquals(6, taken.size());
		assertEquals(2, config.feature("terminal_helper").orElseThrow().options().integer("panes_ahead"));
		assertTrue(taken.stream().noneMatch(c -> c.key().equals("terminal_helper.panes_ahead")));
	}

	@Test
	void backToCryptlightOffersItsDefaultsAgain() {
		ThemeDefaults.apply(config, HudTheme.COMPETITIVE);
		config.feature("terminal_helper").orElseThrow().options().set("panes_ahead", 2);
		List<ThemeDefaults.Change> offer = ThemeDefaults.offer(config, HudTheme.CRYPTLIGHT);
		assertEquals(6, offer.size(), "2 panes is the player's own");
		ThemeDefaults.apply(config, HudTheme.CRYPTLIGHT);
		assertTrue(config.feature("starred_mobs").orElseThrow().isDefault());
		assertEquals(2, config.feature("terminal_helper").orElseThrow().options().integer("panes_ahead"));
	}

	@Test
	void otherChangesAreNoSwitch() {
		ThemeSwitch sw = new ThemeSwitch(config);
		config.global().set(Config.COLOURBLIND, true);
		ThemeDefaults.apply(config, HudTheme.COMPETITIVE);
		assertFalse(sw.takeSwitch());
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		config.global().set(Config.THEME, HudTheme.CRYPTLIGHT);
		assertFalse(sw.takeSwitch(), "there and back before the tick: still Cryptlight, nothing to say");
	}

	private boolean option(String feature, String key) {
		return config.feature(feature).orElseThrow().options().bool(key);
	}

	// A pack's own defaults (docs/DESIGN.md "Theme packs"): checked against the registered settings, then offered like a built-in's.

	@AfterEach
	void builtInsBack() {
		ThemeRegistry.install(ThemeRegistry.BUILT_IN);
	}

	private ThemeRegistry packs(String... nameAndJson) {
		List<ThemePacks.Source> sources = new java.util.ArrayList<>();
		for (int i = 0; i < nameAndJson.length; i += 2) sources.add(new ThemePacks.Source(nameAndJson[i], nameAndJson[i + 1]));
		return ThemePacks.read(sources).withCheckedDefaults(t -> ThemeDefaults.check(config, t));
	}

	@Test
	void aPacksDefaultsAreCheckedAgainstTheSettings() {
		ThemeRegistry r = packs("Odd", """
				{"defaults": {
				  "starred_mobs.panel": false,
				  "class_tags.show": "always",
				  "terminal_helper.panes_ahead": 2,
				  "no_such_feature": true,
				  "class_tags.no_such_option": 1,
				  "class_tags.show": "sometimes",
				  "terminal_helper.panes_ahead": 9,
				  "starred_mobs": "yes",
				  "general.theme": "vigil"
				}}""");
		ThemeSpec odd = r.find("odd").orElseThrow();
		// Gson keeps the last of a key given twice: "sometimes" and 9 are what is checked.
		assertEquals(Map.of("starred_mobs.panel", false), odd.defaults());
		List<String> keys = r.problems("odd").stream().map(ThemeProblem::key).toList();
		assertTrue(keys.containsAll(List.of("defaults.no_such_feature", "defaults.class_tags.no_such_option",
				"defaults.class_tags.show", "defaults.terminal_helper.panes_ahead", "defaults.starred_mobs")), keys.toString());
		String show = r.problems("odd").stream().filter(p -> p.key().equals("defaults.class_tags.show")).findFirst()
				.orElseThrow().toString();
		assertTrue(show.contains("one of boss_only, always"), show);
	}

	@Test
	void aChoiceIsReadByItsNameAndANumberMustBeInRange() {
		ThemeSpec ok = packs("Ok", """
				{"defaults": {"class_tags.show": "ALWAYS", "terminal_helper.panes_ahead": 2}}""").find("ok").orElseThrow();
		assertEquals("ALWAYS", ((Enum<?>) ok.defaults().get("class_tags.show")).name());
		assertEquals(2, ok.defaults().get("terminal_helper.panes_ahead"));
	}

	@Test
	void builtInsAreLeftAsTheyAre() {
		for (HudTheme t : HudTheme.values()) {
			ThemeSpec spec = dev.dungeonkit.core.theme.BuiltinThemes.of(t);
			assertEquals(spec.defaults(), ThemeDefaults.check(config, spec).kept());
			assertTrue(ThemeDefaults.check(config, spec).problems().isEmpty());
		}
	}

	@Test
	void thePacksDefaultsAreOfferedAndTakenOnASwitch() throws Exception {
		String ember = java.nio.file.Files.readString(java.nio.file.Path.of("docs/example-theme/theme.json"));
		ThemeRegistry.install(packs("Ember", ember));
		assertTrue(ThemeRegistry.installed().problems("ember").isEmpty(), ThemeRegistry.installed().problems("ember").toString());
		ThemeSwitch sw = new ThemeSwitch(config);
		config.global().set(Config.THEME, "ember");
		assertTrue(sw.takeSwitch());
		Reply offer = replies.themeOffer();
		assertNotNull(offer, "Ember has its own default");
		assertEquals("[DK] Ember has its own defaults for 1 setting · use them", offer.plain());
		assertTrue(offer.lines().getFirst().spans().stream().flatMap(s -> s.hover().stream())
				.anyMatch(h -> h.text().contains("Starred mobs: Mobs panel: off")), "names the change");
		Reply taken = replies.themeDefaults();
		assertEquals(Reply.Kind.CONFIRM, taken.kind());
		assertEquals(false, config.feature("starred_mobs").orElseThrow().options().get("panel"));
		assertNull(replies.themeOffer(), "nothing left to offer");
	}

	@Test
	void aPackExtendingCompetitiveOffersCompetitivesToo() {
		ThemeRegistry.install(packs("Mine", "{\"extends\": \"competitive\"}"));
		assertEquals(7, ThemeDefaults.offer(config, ThemeRegistry.installed().find("mine").orElseThrow()).size());
	}
}
