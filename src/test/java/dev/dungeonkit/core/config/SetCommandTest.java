package dev.dungeonkit.core.config;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.ConfigTest;
import dev.dungeonkit.core.hud.HudTheme;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SetCommandTest {
	Config config;
	FeatureSettings splits;
	AtomicInteger saves;

	@BeforeEach
	void setUp() {
		config = new Config();
		splits = config.register(ConfigTest.splits());
		config.register(FeatureSpec.of("debug_logging", "Debug logging", "Writes lines.", Category.GENERAL, false));
		saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
	}

	SetCommand.Changed changed(String input) {
		return assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, input), input);
	}

	CommandProblem problem(String input) {
		return assertInstanceOf(CommandProblem.class, SetCommand.run(config, input), input);
	}

	@Test
	void setsAGlobalOption() {
		SetCommand.Changed c = changed("hudScale 120");
		assertEquals(120, config.global().integer(Config.HUD_SCALE));
		assertEquals("HUD scale", c.label());
		assertEquals("100", c.before());
		assertEquals("120", c.after());
		assertEquals("%", c.unit());
		assertFalse(c.clamped());
		assertEquals("/dk set hudScale 100", c.undo());
		assertEquals(1, saves.get());
	}

	@Test
	void keysAndWordsAreCaseInsensitiveAndUnitIsOptional() {
		changed("HUDSCALE 75%");
		assertEquals(75, config.global().integer(Config.HUD_SCALE));
		changed("  colourblind   ON ");
		assertTrue(config.global().bool(Config.COLOURBLIND));
		changed("RUN_SPLITS Rows 3");
		assertEquals(3, splits.options().integer("rows"));
	}

	@Test
	void setsEveryFeatureOptionType() {
		assertEquals("Run splits · Rows", changed("run_splits rows 8").label());
		assertEquals(8, splits.options().integer("rows"));
		changed("run_splits layout full width");
		assertEquals(ConfigTest.Layout.FULL_WIDTH, splits.options().choice("layout", ConfigTest.Layout.class));
		changed("run_splits layout compact");
		changed("run_splits layout FULL_WIDTH");
		assertEquals(ConfigTest.Layout.FULL_WIDTH, splits.options().choice("layout", ConfigTest.Layout.class));
		changed("run_splits bar #112233");
		assertEquals(0xFF112233, splits.options().integer("bar"));
		changed("run_splits showPb no");
		assertFalse(splits.options().bool("showPb"));
	}

	@Test
	void outOfRangeNumbersAreClampedAndSaySo() {
		SetCommand.Changed c = changed("hudScale 999");
		assertTrue(c.clamped());
		assertEquals("200", c.after());
		c = changed("hudScale -5");
		assertTrue(c.clamped());
		assertEquals("50", c.after());
	}

	@Test
	void sameValueIsUnchangedAndDoesNotSave() {
		SetCommand.Changed c = changed("hudScale 100");
		assertTrue(c.unchanged());
		assertEquals(0, saves.get());
	}

	/** Coerce would silently reset a typo to the default; the command must refuse instead. */
	@Test
	void badValuesChangeNothing() {
		config.global().set(Config.HUD_SCALE, 150);
		splits.options().set("layout", ConfigTest.Layout.FULL_WIDTH);
		saves.set(0);
		for (String bad : List.of("hudScale abc", "hudScale 1.5", "hudScale 99999999999", "hudScale %",
				"colourblind maybe", "run_splits layout wide", "run_splits bar #-12345", "run_splits bar red",
				"run_splits rows")) {
			problem(bad);
		}
		assertEquals(150, config.global().integer(Config.HUD_SCALE));
		assertEquals(ConfigTest.Layout.FULL_WIDTH, splits.options().choice("layout", ConfigTest.Layout.class));
		assertEquals(0, saves.get());
	}

	@Test
	void problemsExplainAndHintTheNextStep() {
		CommandProblem p = problem("");
		assertEquals("Set what?", p.message());
		p = problem("nope 3");
		assertEquals("No setting called", p.message());
		assertEquals("nope", p.subject());
		assertEquals("/dk list", p.hintCommand());
		p = problem("debug_logging x 1");
		assertEquals("Debug logging takes on or off, not", p.message());
		assertEquals("x 1", p.subject());
		assertEquals("/dk set debug_logging ", p.hintCommand());
		p = problem("debug_logging");
		assertEquals("Set Debug logging to what?", p.message());
		assertEquals("on or off", p.subject());
		p = problem("run_splits");
		assertEquals("Which Run splits option?", p.message());
		assertEquals("on, off, rows, layout, bar, showPb", p.subject());
		assertEquals("/dk set run_splits ", p.hintCommand());
		p = problem("run_splits colour #fff");
		assertEquals("colour", p.subject());
		p = problem("hudScale");
		assertEquals("Set HUD scale to what?", p.message());
		assertEquals("50–200 %", p.subject());
		assertEquals("/dk set hudScale ", p.hintCommand());
		p = problem("run_splits layout wide");
		assertEquals("Run splits · Layout takes Compact or Full width, not", p.message());
		assertEquals("wide", p.subject());
		assertEquals("on or off", SetCommand.accepted(config.global().specOf(Config.COLOURBLIND)));
		assertEquals("a colour like #5EEAD4", SetCommand.accepted(splits.options().specOf("bar")));
	}

	/** The undo command must parse back to the old value for every type (enum words with spaces included). */
	@Test
	void undoRestoresTheOldValueForEveryType() {
		splits.options().set("layout", ConfigTest.Layout.FULL_WIDTH);
		splits.options().set("bar", 0x80112233);
		for (String input : List.of("run_splits layout compact", "run_splits bar #445566", "run_splits showPb off",
				"run_splits rows 2", "reduceMotion on")) {
			String before = config.toJson().toString();
			SetCommand.Changed c = changed(input);
			assertFalse(c.unchanged(), input);
			changed(c.undo().substring(SetCommand.COMMAND.length()));
			assertEquals(before, config.toJson().toString(), "undo of " + input);
		}
	}

	@Test
	void completesTargetsThenOptionsThenValues() {
		SetCommand.Completion c = SetCommand.complete(config, "");
		assertEquals(0, c.start());
		assertEquals(List.of("theme", "panelBackground", "reduceMotion", "colourblind", "hudScale", "hideSidebar", "makeWay", "run_splits", "debug_logging"), c.words());
		assertEquals(List.of("hudScale"), SetCommand.complete(config, "HU").words());
		c = SetCommand.complete(config, "run_splits ");
		assertEquals(11, c.start());
		assertEquals(List.of("on", "off", "rows", "layout", "bar", "showPb"), c.words());
		assertEquals(List.of("on", "off"), SetCommand.complete(config, "debug_logging ").words());
		assertEquals(List.of(), SetCommand.complete(config, "run_splits off ").words());
		assertEquals(List.of("showPb"), SetCommand.complete(config, "run_splits sh").words());
		assertEquals(List.of("compact", "full_width"), SetCommand.complete(config, "run_splits layout ").words());
		assertEquals(List.of("on", "off"), SetCommand.complete(config, "colourblind ").words());
		assertEquals(List.of("if_covered", "never", "in_runs"), SetCommand.complete(config, "hideSidebar ").words());
		assertEquals(List.of("100", "50", "200"), SetCommand.complete(config, "hudScale ").words());
		assertEquals(List.of("#FF5EEAD4"), SetCommand.complete(config, "run_splits bar ").words());
		assertEquals(List.of(), SetCommand.complete(config, "hudScale 100 ").words());
		assertEquals(List.of(), SetCommand.complete(config, "nope ").words());
		assertEquals(List.of(), SetCommand.complete(config, "run_splits nope ").words());
	}

	@Test
	void theThemeIsAGlobalOptionLikeAnyOther() {
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive"), SetCommand.complete(config, "theme ").words());
		SetCommand.Changed c = changed("theme competitive");
		assertEquals("competitive", config.global().themeId(Config.THEME));
		assertEquals("/dk set theme Cryptlight", c.undo());
		assertTrue(config.global().bool(Config.PANEL_BACKGROUND), "on by default");
		changed("panelBackground off");
		assertFalse(config.global().bool(Config.PANEL_BACKGROUND));
	}

	@Test
	void switchesAFeatureOnAndOff() {
		SetCommand.Changed c = changed("run_splits off");
		assertFalse(splits.enabled());
		assertEquals("Run splits", c.label());
		assertTrue(c.toggle());
		assertEquals("off", c.after());
		assertEquals("/dk set run_splits on", c.undo());
		assertEquals(1, saves.get());
		assertTrue(changed("RUN_SPLITS Off").unchanged());
		assertEquals(1, saves.get(), "already off: no save");
		changed(c.undo().substring(SetCommand.COMMAND.length()));
		assertTrue(splits.enabled());
		changed("debug_logging yes");
		assertTrue(config.feature("debug_logging").orElseThrow().enabled());
	}

	@Test
	void switchingAFeatureTakesNothingAfterOnOrOff() {
		CommandProblem p = problem("run_splits off rows 3");
		assertEquals("Run splits takes on or off, not", p.message());
		assertEquals("off rows 3", p.subject());
		assertTrue(splits.enabled());
		assertEquals(0, saves.get());
	}

	@Test
	void onlyOnOffValuesAreToggles() {
		assertTrue(changed("colourblind on").toggle());
		assertFalse(changed("hudScale 120").toggle());
		assertFalse(changed("run_splits layout full_width").toggle());
	}

	/** Otherwise {@code /dk set <feature> on} would set an option, and {@code /dk reset all} one feature. */
	@Test
	void commandWordsCannotBeFeatureIdsOrOptionKeys() {
		for (String id : List.of("all", "general", "undo", "colourblind")) {
			assertThrows(IllegalArgumentException.class,
					() -> config.register(FeatureSpec.of(id, "X", "Shows x.", Category.HUD, true)), id);
		}
		for (String key : List.of("on", "Off", "true", "no")) {
			assertThrows(IllegalArgumentException.class, () -> FeatureSpec.of("x", "X", "Shows x.", Category.HUD, true,
					OptionSpec.bool(key, "X", "Shows x.", true)), key);
		}
	}
}
