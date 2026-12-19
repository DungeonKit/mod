package dev.dungeonkit.core.config;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.ConfigTest;
import dev.dungeonkit.core.hud.HudAnchor;
import dev.dungeonkit.core.hud.HudPosition;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ResetCommandTest {
	Config config;
	FeatureSettings splits;
	FeatureSettings debug;
	ResetCommand reset;
	AtomicInteger saves;

	@BeforeEach
	void setUp() {
		config = new Config();
		splits = config.register(ConfigTest.splits());
		debug = config.register(FeatureSpec.of("debug_logging", "Debug logging", "Writes lines.", Category.GENERAL, false));
		reset = new ResetCommand(config);
		saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
	}

	ResetCommand.Done done(String input) {
		return assertInstanceOf(ResetCommand.Done.class, reset.run(input), input);
	}

	void changeEverything() {
		splits.setEnabled(false);
		splits.options().set("rows", 2);
		debug.setEnabled(true);
		config.global().set(Config.HUD_SCALE, 150);
		config.hud().apply(Map.of("run_splits", new HudPosition(HudAnchor.TOP_RIGHT, 4, 4, 1f)));
		config.markFirstLaunchShown();
		saves.set(0);
	}

	@Test
	void resetsOneFeatureOnly() {
		changeEverything();
		ResetCommand.Done d = done(" Run_Splits ");
		assertEquals("Run splits", d.label());
		assertTrue(d.changed());
		assertSame(splits, d.feature().orElseThrow());
		assertTrue(splits.isDefault());
		assertFalse(debug.isDefault());
		assertEquals(150, config.global().integer(Config.HUD_SCALE));
		assertEquals(1, saves.get());
	}

	@Test
	void resetsGeneralSettingsOnly() {
		changeEverything();
		ResetCommand.Done d = done("general");
		assertEquals("General settings", d.label());
		assertTrue(d.feature().isEmpty());
		assertTrue(config.global().allDefault());
		assertFalse(splits.isDefault());
		assertEquals(1, saves.get());
	}

	@Test
	void resetsEverythingButTheLayoutWithOneSave() {
		changeEverything();
		ResetCommand.Done d = done("ALL");
		assertEquals("All settings", d.label());
		assertTrue(config.global().allDefault());
		assertTrue(splits.isDefault());
		assertTrue(debug.isDefault());
		assertEquals(1, config.hud().all().size(), "HUD layout has its own reset in the editor");
		assertTrue(config.firstLaunchShown());
		assertEquals(1, saves.get());
	}

	@Test
	void undoPutsBackExactlyWhatTheResetChanged() {
		changeEverything();
		String before = config.toJson().toString();
		for (String scope : List.of("all", "general", "run_splits")) {
			done(scope);
			assertNotEquals(before, config.toJson().toString());
			saves.set(0);
			assertTrue(reset.canUndo());
			ResetCommand.Undone u = assertInstanceOf(ResetCommand.Undone.class, reset.run("undo"));
			assertEquals(before, config.toJson().toString(), scope);
			assertEquals(1, saves.get(), "one save");
			assertFalse(u.label().isEmpty());
			assertFalse(reset.canUndo(), "undo works once");
		}
	}

	@Test
	void undoKeepsWhatWasChangedAfterTheReset() {
		changeEverything();
		done("all");
		splits.options().set("rows", 9);
		reset.run("undo");
		assertEquals(9, splits.options().integer("rows"), "set after the reset");
		assertFalse(splits.enabled(), "the rest comes back");
		assertEquals(150, config.global().integer(Config.HUD_SCALE));
	}

	@Test
	void resettingDefaultsSaysSoAndKeepsTheEarlierUndo() {
		changeEverything();
		done("all");
		saves.set(0);
		assertFalse(done("all").changed());
		assertFalse(done("run_splits").changed());
		assertEquals(0, saves.get());
		assertEquals("All settings", assertInstanceOf(ResetCommand.Undone.class, reset.run("undo")).label());
		assertEquals(2, splits.options().integer("rows"));
	}

	@Test
	void problems() {
		changeEverything();
		for (String bad : List.of("", "  ", "nope", "all now", "run_splits rows", "undo")) {
			assertInstanceOf(CommandProblem.class, reset.run(bad), bad);
		}
		assertEquals("nope", ((CommandProblem) reset.run("nope")).subject());
		assertEquals(0, saves.get());
		assertFalse(splits.isDefault());
	}

	@Test
	void completesScopesAndFeatures() {
		assertEquals(List.of("all", "general", "run_splits", "debug_logging"), reset.complete(""));
		assertEquals(List.of("run_splits"), reset.complete("RUN"));
		assertEquals(List.of(), reset.complete("run_splits r"));
		splits.toggle();
		done("all");
		assertEquals(List.of("undo"), reset.complete("u"), "offered once there is something to undo");
	}
}
