package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.ResetCommand;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

public class ConfigTest {
	public enum Layout { COMPACT, FULL_WIDTH }

	public static FeatureSpec splits() {
		return FeatureSpec.of("run_splits", "Run splits", "Times each part of the run.", Category.RUN_INFO, true,
				OptionSpec.range("rows", "Rows", "How many splits to show.", 6, 1, 10),
				OptionSpec.choice("layout", "Layout", "Panel layout.", Layout.COMPACT),
				OptionSpec.colour("bar", "Bar colour", "Accent bar.", 0xFF5EEAD4),
				OptionSpec.bool("showPb", "Show PB", "Show personal best.", true));
	}

	@Test
	void registerGivesDefaults() {
		Config c = new Config();
		FeatureSettings f = c.register(splits());
		assertTrue(f.enabled());
		assertEquals(6, f.options().integer("rows"));
		assertEquals(Layout.COMPACT, f.options().choice("layout", Layout.class));
		assertEquals(0xFF5EEAD4, f.options().integer("bar"));
		assertTrue(f.options().bool("showPb"));
		assertFalse(c.global().bool(Config.REDUCE_MOTION));
		assertEquals(100, c.global().integer(Config.HUD_SCALE));
	}

	@Test
	void duplicateRegistrationAndBadIdsRejected() {
		Config c = new Config();
		c.register(splits());
		assertThrows(IllegalArgumentException.class, () -> c.register(splits()));
		assertThrows(IllegalArgumentException.class,
				() -> FeatureSpec.of("Bad Id", "x", "x", Category.HUD, true));
		assertThrows(IllegalArgumentException.class,
				() -> OptionSpec.range("r", "r", "r", 11, 1, 10));
	}

	@Test
	void setClampsAndCoerces() {
		FeatureSettings f = new Config().register(splits());
		assertEquals(10, f.options().set("rows", 99));
		assertEquals(1, f.options().set("rows", -5));
		assertEquals(Layout.FULL_WIDTH, f.options().set("layout", "full_width"));
		assertEquals(Layout.COMPACT, f.options().set("layout", "nonsense"));
		assertEquals(0xFF112233, f.options().set("bar", "#112233"));
		assertEquals(0x80112233, f.options().set("bar", "#80112233"));
		assertEquals(0xFF5EEAD4, f.options().set("bar", "#zz"));
		// Regression: Long.parseLong took a sign, so "#-12345" became a wrapped colour instead of the default.
		assertEquals(0xFF5EEAD4, f.options().set("bar", "#-12345"));
		assertEquals(0xFF5EEAD4, f.options().set("bar", "+12345"));
		assertEquals(0xFF5EEAD4, f.options().set("bar", "#１２３４５６"));
		assertEquals(true, f.options().set("showPb", "yes")); // wrong type → default
		assertThrows(IllegalArgumentException.class, () -> f.options().set("nope", 1));
	}

	@Test
	void listenersFireOnlyOnRealChanges() {
		Config c = new Config();
		AtomicInteger n = new AtomicInteger();
		c.addListener(n::incrementAndGet);
		FeatureSettings f = c.register(splits());
		f.setEnabled(true);
		assertEquals(0, n.get());
		f.toggle();
		assertEquals(1, n.get());
		f.options().set("rows", 6);
		assertEquals(1, n.get());
		f.options().set("rows", 7);
		assertEquals(2, n.get());
		f.reset();
		assertEquals(3, n.get());
		f.reset();
		assertEquals(3, n.get());
		c.global().set(Config.COLOURBLIND, true);
		assertEquals(4, n.get());
		new ResetCommand(c).run("all");
		assertEquals(5, n.get());
		assertFalse(c.global().bool(Config.COLOURBLIND));
	}

	@Test
	void resetRestoresEverything() {
		FeatureSettings f = new Config().register(splits());
		f.toggle();
		f.options().set("rows", 2);
		f.options().set("layout", Layout.FULL_WIDTH);
		f.reset();
		assertTrue(f.enabled());
		assertEquals(6, f.options().integer("rows"));
		assertEquals(Layout.COMPACT, f.options().choice("layout", Layout.class));
	}

	@Test
	void jsonRoundTrip() {
		Config a = new Config();
		FeatureSettings f = a.register(splits());
		f.toggle();
		f.options().set("rows", 3);
		f.options().set("layout", Layout.FULL_WIDTH);
		f.options().set("bar", 0x80FF0000);
		f.options().set("showPb", false);
		a.global().set(Config.HUD_SCALE, 150);
		a.global().set(Config.REDUCE_MOTION, true);

		Config b = new Config();
		FeatureSettings g = b.register(splits());
		b.read(JsonParser.parseString(a.toJson().toString()).getAsJsonObject());
		assertEquals(a.toJson(), b.toJson());
		assertFalse(g.enabled());
		assertEquals(3, g.options().integer("rows"));
		assertEquals(Layout.FULL_WIDTH, g.options().choice("layout", Layout.class));
		assertEquals(0x80FF0000, g.options().integer("bar"));
		assertFalse(g.options().bool("showPb"));
		assertEquals(150, b.global().integer(Config.HUD_SCALE));
		assertTrue(b.global().bool(Config.REDUCE_MOTION));
	}

	@Test
	void readBeforeRegisterStillApplies() {
		Config c = new Config();
		c.read(json("{\"features\":{\"run_splits\":{\"enabled\":false,\"options\":{\"rows\":4}}}}"));
		FeatureSettings f = c.register(splits());
		assertFalse(f.enabled());
		assertEquals(4, f.options().integer("rows"));
	}

	@Test
	void unknownKeysIgnoredAndUnregisteredFeaturesKept() {
		Config c = new Config();
		c.register(splits());
		c.read(json("""
				{"version": 99, "mystery": [1,2],
				 "global": {"hudScale": 120, "sparkles": true},
				 "features": {
				   "run_splits": {"enabled": false, "extra": 1, "options": {"rows": 2, "ghost": "x"}},
				   "old_feature": {"enabled": true, "options": {"a": 1}},
				   "not_an_object": 5
				 }}"""));
		assertEquals(120, c.global().integer(Config.HUD_SCALE));
		assertEquals(2, c.feature("run_splits").orElseThrow().options().integer("rows"));
		JsonObject out = c.toJson();
		assertTrue(out.getAsJsonObject("features").has("old_feature"), "unregistered section survives a save");
		assertFalse(out.getAsJsonObject("features").has("not_an_object"));
		assertFalse(out.getAsJsonObject("global").has("sparkles"));
		assertFalse(out.getAsJsonObject("features").getAsJsonObject("run_splits")
				.getAsJsonObject("options").has("ghost"));
	}

	@Test
	void missingKeysBecomeDefaults() {
		Config c = new Config();
		FeatureSettings f = c.register(splits());
		f.toggle();
		f.options().set("rows", 9);
		c.global().set(Config.COLOURBLIND, true);
		c.read(json("{\"features\":{\"run_splits\":{\"options\":{\"layout\":\"FULL_WIDTH\"}}}}"));
		assertTrue(f.enabled());
		assertEquals(6, f.options().integer("rows"));
		assertEquals(Layout.FULL_WIDTH, f.options().choice("layout", Layout.class));
		assertFalse(c.global().bool(Config.COLOURBLIND));
	}

	@Test
	void wrongTypesAndOutOfRangeValuesFromFile() {
		Config c = new Config();
		FeatureSettings f = c.register(splits());
		c.read(json("""
				{"global": {"hudScale": 9000, "reduceMotion": "true"},
				 "features": {"run_splits": {"enabled": "no",
				   "options": {"rows": 0.4, "layout": 3, "bar": "#GGGGGG", "showPb": 1}}}}"""));
		assertEquals(200, c.global().integer(Config.HUD_SCALE));
		assertFalse(c.global().bool(Config.REDUCE_MOTION));
		assertTrue(f.enabled());
		assertEquals(1, f.options().integer("rows"));
		assertEquals(Layout.COMPACT, f.options().choice("layout", Layout.class));
		assertEquals(0xFF5EEAD4, f.options().integer("bar"));
		assertTrue(f.options().bool("showPb"));
	}

	@Test
	void readDoesNotNotifyListeners() {
		Config c = new Config();
		AtomicInteger n = new AtomicInteger();
		c.addListener(n::incrementAndGet);
		c.register(splits());
		c.read(json("{\"global\":{\"hudScale\":80}}"));
		assertEquals(0, n.get());
	}

	@Test
	void categoriesAndFormatting() {
		Config c = new Config();
		c.register(splits());
		c.register(FeatureSpec.of("debug_logging", "Debug logging", "Logs raw lines.", Category.GENERAL, false));
		assertEquals(1, c.features(Category.GENERAL).size());
		assertEquals("run_splits", c.features(Category.RUN_INFO).get(0).id());
		assertTrue(c.features(Category.BOSS).isEmpty());
		assertEquals("Run info", Category.RUN_INFO.label());
		FeatureSettings f = c.feature("run_splits").orElseThrow();
		assertEquals("Compact", f.options().format("layout"));
		f.options().set("layout", Layout.FULL_WIDTH);
		assertEquals("Full width", f.options().format("layout"));
		assertEquals("#FF5EEAD4", f.options().format("bar"));
		assertEquals("on", f.options().format("showPb"));
	}

	private static JsonObject json(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	@Test
	void intOptionUnitIsSeparateFromTheValue() {
		Config c = new Config();
		OptionSpec<?> scale = c.global().specs().stream().filter(o -> o.key().equals(Config.HUD_SCALE)).findFirst().orElseThrow();
		assertEquals("100", c.global().format(Config.HUD_SCALE));
		assertEquals("%", scale.unit());
		assertEquals("", OptionSpec.range("r", "r", "r", 1, 1, 10).unit());
		assertEquals("", OptionSpec.bool("b", "b", "b", true).unit());
	}

	@Test
	void batchHoldsNotificationsUntilTheOutermostEnd() {
		Config c = new Config();
		FeatureSettings f = c.register(splits());
		AtomicInteger calls = new AtomicInteger();
		c.addListener(calls::incrementAndGet);
		c.beginBatch();
		c.beginBatch();
		f.options().set("rows", 3);
		f.options().set("rows", 4);
		assertEquals(4, f.options().integer("rows"), "values apply instantly");
		c.endBatch();
		assertEquals(0, calls.get(), "inner end: still held");
		assertTrue(c.inBatch());
		c.endBatch();
		assertEquals(1, calls.get());
		assertFalse(c.inBatch());
		f.toggle();
		assertEquals(2, calls.get(), "back to one call per change");
	}

	@Test
	void emptyBatchAndUnmatchedEndNotifyNothing() {
		Config c = new Config();
		AtomicInteger calls = new AtomicInteger();
		c.addListener(calls::incrementAndGet);
		c.endBatch();
		c.beginBatch();
		c.endBatch();
		assertEquals(0, calls.get());
		c.beginBatch();
		c.global().set(Config.HUD_SCALE, 100); // unchanged
		c.endBatch();
		assertEquals(0, calls.get());
	}

	@Test
	void optionResetAndDefaultChecks() {
		Config c = new Config();
		FeatureSettings f = c.register(splits());
		AtomicInteger calls = new AtomicInteger();
		c.addListener(calls::incrementAndGet);
		assertTrue(f.isDefault());
		assertTrue(f.options().isDefault("rows"));
		f.options().set("rows", 2);
		f.options().set("showPb", false);
		assertFalse(f.options().isDefault("rows"));
		assertFalse(f.options().allDefault());
		assertFalse(f.isDefault());
		calls.set(0);
		f.options().reset("rows");
		assertTrue(f.options().isDefault("rows"));
		assertEquals(1, calls.get());
		f.options().reset("rows");
		assertEquals(1, calls.get(), "already default: no notification");
		f.options().reset();
		assertTrue(f.options().allDefault());
		assertEquals(2, calls.get(), "reset all: one notification");
		f.options().reset();
		assertEquals(2, calls.get());
		f.setEnabled(false);
		assertFalse(f.isDefault(), "toggle counts too");
		assertSame(f.options().specs().get(0), f.options().specOf("rows"));
	}
}
