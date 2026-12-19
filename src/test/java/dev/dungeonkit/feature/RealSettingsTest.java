package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ConfigStore;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.config.ResetCommand;
import dev.dungeonkit.core.config.SetCommand;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every shipped setting goes through save, load, {@code /dk set}, its undo, and reset. */
class RealSettingsTest {
	@TempDir Path dir;

	static Config config() {
		Config c = new Config();
		for (FeatureSpec s : SettingsWordingTest.SPECS) c.register(s);
		return c;
	}

	/** A valid value that isn't the default, as a player would type it. */
	static String other(OptionSpec<?> spec) {
		return switch (spec) {
			case OptionSpec.BoolOption b -> b.defaultValue() ? "off" : "on";
			case OptionSpec.IntOption i -> Integer.toString(i.defaultValue() == i.max() ? i.min() : i.max());
			case OptionSpec.EnumOption<?> e -> {
				Enum<?>[] all = e.type().getEnumConstants();
				yield all[(e.defaultValue().ordinal() + 1) % all.length].name();
			}
			case OptionSpec.ColourOption c -> c.defaultValue() == 0xFF123456 ? "#654321" : "#123456";
			case OptionSpec.ThemeOption t -> t.ids().get((t.ids().indexOf(t.defaultValue()) + 1) % t.ids().size());
		};
	}

	static void set(Config c, String input) {
		SetCommand.Changed changed = assertInstanceOf(SetCommand.Changed.class, SetCommand.run(c, input), input);
		assertFalse(changed.unchanged() || changed.clamped(), input);
	}

	@Test
	void everySettingCanBeSetSavedLoadedAndReset() {
		Config c = config();
		String defaults = c.toJson().toString();
		for (OptionSpec<?> o : c.global().specs()) set(c, o.key() + " " + other(o));
		for (FeatureSettings f : c.features()) {
			set(c, f.id() + (f.enabled() ? " off" : " on"));
			for (OptionSpec<?> o : f.options().specs()) set(c, f.id() + " " + o.key() + " " + other(o));
			assertNoDefaults(f.options());
		}
		assertNoDefaults(c.global());

		Path file = dir.resolve("dungeonkit.json");
		assertTrue(new ConfigStore(file, (m, e) -> fail(m, e)).save(c));
		Config loaded = config();
		new ConfigStore(file, (m, e) -> fail(m, e)).load(loaded);
		assertEquals(c.toJson(), loaded.toJson());

		String changed = c.toJson().toString();
		ResetCommand reset = new ResetCommand(c);
		reset.run("all");
		assertEquals(defaults, c.toJson().toString());
		reset.run("undo");
		assertEquals(changed, c.toJson().toString());
		for (FeatureSettings f : c.features()) {
			reset.run(f.id());
			assertTrue(f.isDefault(), f.id());
		}
	}

	private static void assertNoDefaults(OptionValues values) {
		for (OptionSpec<?> o : values.specs()) assertFalse(values.isDefault(o.key()), o.key());
	}

	@Test
	void everySetCanBeUndone() {
		Config c = config();
		String defaults = c.toJson().toString();
		for (FeatureSettings f : c.features()) {
			for (OptionSpec<?> o : f.options().specs()) {
				String input = f.id() + " " + o.key() + " " + other(o);
				SetCommand.Changed changed = assertInstanceOf(SetCommand.Changed.class, SetCommand.run(c, input), input);
				set(c, changed.undo().substring(SetCommand.COMMAND.length()));
				assertEquals(defaults, c.toJson().toString(), input);
			}
		}
	}
}
