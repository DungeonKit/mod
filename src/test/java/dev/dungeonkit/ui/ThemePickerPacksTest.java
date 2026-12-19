package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.ThemePicker;
import dev.dungeonkit.ui.config.ThemePicker.Sample;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Theme packs in the picker (docs/DESIGN.md "Theme packs"): after the built-ins, problems marked, left-out ones greyed and not pickable. */
class ThemePickerPacksTest {
	private static final int W = 480, H = 1000;
	private Config config;
	private ConfigScreenModel model;

	@BeforeEach
	void setUp() throws Exception {
		ThemeRegistry.install(ThemePacks.read(List.of(
				new ThemePacks.Source("Ember", Files.readString(Path.of("docs/example-theme/theme.json"))),
				new ThemePacks.Source("Odd", "{\"name\": \"Odd\", \"extends\": \"competitive\", \"colours\": {\"accent\": \"red\"}}"),
				new ThemePacks.Source("Broken", "{"))));
		config = new Config();
		Look.follow(config);
		model = new ConfigScreenModel(config, Map.of(), HudEditorTest::vanillaWidth, UiPrefs.fixed(true, false));
		model.layout(W, H);
	}

	@AfterEach
	void builtInsAgain() {
		ThemeRegistry.install(ThemeRegistry.BUILT_IN);
		Look.use(Look.CRYPTLIGHT);
	}

	private OptionRow row() {
		return model.cards().getFirst().rows().getLast();
	}

	private Sample sample(String id) {
		return row().picker().samples().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
	}

	private void click(String id) {
		Rect r = sample(id).box();
		model.press(r.x() + r.w() / 2.0, r.y() + 5, false);
		model.layout(W, H);
	}

	@Test
	void packsComeAfterTheBuiltInsAndTheLeftOutLast() {
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive", "ember", "odd", "broken"),
				row().picker().samples().stream().map(Sample::id).toList());
		assertEquals("Ember", sample("ember").name());
		assertNull(sample("ember").note(), "a clean pack has no note");
		assertEquals("1 problem", sample("odd").note());
		assertEquals("left out", sample("broken").note());
		assertFalse(sample("broken").usable());
		assertFalse(sample("broken").reasonLines().isEmpty(), "the reason stands on its plate");
		assertTrue(sample("broken").reasonLines().getFirst().startsWith("can't be read"), sample("broken").reasonLines().toString());
		for (Sample s : row().picker().samples()) assertNotNull(s.box(), s.id());
	}

	@Test
	void aPacksSampleIsDrawnInItsOwnLookTheSameObjectEveryLayout() {
		Look ember = sample("ember").look(), odd = sample("odd").look();
		assertSame(ThemeRegistry.installed().find("ember").orElseThrow(), ember.spec());
		assertNotSame(ember, odd);
		model.layout(W + 2, H);
		model.layout(W, H);
		assertSame(ember, sample("ember").look(), "two packs don't push each other's look out");
		assertSame(odd, sample("odd").look());
	}

	@Test
	void aClickPicksAPackAndNotALeftOutOne() {
		click("ember");
		assertEquals("ember", config.global().themeId(Config.THEME));
		assertTrue(row().picker().isChosen(sample("ember")));
		assertSame(ThemeRegistry.installed().find("ember").orElseThrow(), Look.current().spec(), "the HUD follows");
		click("broken");
		assertEquals("ember", config.global().themeId(Config.THEME), "a left-out pack can't be picked");
		assertFalse(row().picker().isChosen(sample("broken")));
	}

	@Test
	void theTooltipListsAPacksProblems() {
		Rect b = sample("odd").box();
		List<String> tip = model.tooltip(b.x() + 5, b.y() + 5);
		String all = String.join(" ", tip);
		assertTrue(all.startsWith("Click to use Odd. 1 problem: colours.accent"), all);
		Rect e = sample("ember").box();
		assertEquals(List.of("Click to use Ember"), model.tooltip(e.x() + 5, e.y() + 5));
		Rect x = sample("broken").box();
		assertFalse(String.join(" ", model.tooltip(x.x() + 5, x.y() + 5)).contains("Click to use"));
	}

	@Test
	void theArrowsSkipTheLeftOutPack() {
		click("odd");
		for (int i = 0; i < 50 && !(model.focus().kind() == Kind.OPTION && model.focus().row() == row()); i++) {
			model.focusNext(1);
			model.layout(W, H);
		}
		assertEquals(sample("odd").box(), model.focusRect());
		assertTrue(model.adjust(1, false));
		model.layout(W, H);
		assertEquals("odd", config.global().themeId(Config.THEME), "nothing pickable is right of the last pack");
		assertTrue(model.adjust(-1, false));
		model.layout(W, H);
		assertEquals("ember", config.global().themeId(Config.THEME));
	}

	@Test
	void theSamplesFollowAReload() {
		ThemeRegistry.install(ThemeRegistry.BUILT_IN);
		model.layout(W, H);
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive"), row().picker().samples().stream().map(Sample::id).toList());
	}

	@Test
	void aPackWithAnIconHasItLeftOfItsNameAndTheNameLineMakesRoomForIt() {
		int plainName = sample("ember").plate().y() - sample("ember").box().y();
		assertEquals(sample("ember").plate().x(), sample("ember").textX(), "no icon: the name flush with its plate (no box round both)");
		ThemeRegistry.install(ThemePacks.read(List.of(new ThemePacks.Source("Ember", "{\"name\": \"Ember\"}", null,
				Map.of("pack.png", dev.dungeonkit.core.theme.Png.of(32, 32))))));
		model.layout(W, H);
		Sample ember = sample("ember"), crypt = sample("cryptlight");
		assertTrue(ember.icon());
		assertFalse(crypt.icon(), "built-ins have no pack.png");
		assertEquals(ember.plate().x(), ember.iconX());
		assertEquals(ember.iconX() + ThemePicker.ICON + 2, ember.textX(), "the name moves right by 18 px");
		assertEquals(crypt.plate().x(), crypt.textX());
		assertTrue(ember.iconY() + ThemePicker.ICON <= ember.plate().y(), "the icon clears the plate");
		assertTrue(ember.plate().y() - ember.box().y() > plainName - 10, "the name line is taller with an icon, without the notes");
		assertTrue(ember.nameY() > ember.iconY() && ember.nameY() + 8 < ember.iconY() + ThemePicker.ICON, "the name beside the icon");
	}

	@Test
	void aLongNameIsCutAtThePlatesEdge() {
		ThemeRegistry.install(ThemePacks.read(List.of(new ThemePacks.Source("Long", "{\"name\": \"WWWWWWWWWWWWWWWWWWWWWWWW\"}", null,
				Map.of("pack.png", dev.dungeonkit.core.theme.Png.of(16, 16))))));
		model.layout(W, H);
		Sample s = sample("long");
		assertTrue(s.shownName().endsWith("…") || s.shownName().equals("WWWWWWWWWWWWWWWWWWWWWWWW"), s.shownName());
		assertTrue(s.textX() + HudEditorTest.vanillaWidth(s.shownName()) <= s.plate().right());
	}
}
