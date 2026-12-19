package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Corner;
import dev.dungeonkit.core.theme.ThemeSpec.Icons;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ThemeFileTest {
	private static ThemeFile.Parsed parse(String json) {
		return ThemeFile.parse("ember", json);
	}

	private static List<String> keys(ThemeFile.Parsed p) {
		return p.problems().stream().map(ThemeProblem::key).toList();
	}

	@Test
	void everyKeyIsRead() {
		var p = parse("""
				{
				  "format": 1,
				  "name": "Ember",
				  "description": "Vigil in orange.",
				  "extends": "Vigil",
				  "panel": {"style": "lines", "corner": "square", "rule": "dotted", "edge": true, "background": "always",
				            "padX": 4, "padY": 3, "lineGap": 1, "bigNumber": 2},
				  "alert": "line",
				  "motion": "alerts",
				  "icons": "pack",
				  "colours": {"accent": "#FF8A3D", "surface": "#B0000000"},
				  "defaults": {"starred_mobs.panel": false, "terminal_helper.panes_ahead": 2, "theme_note": "x", "scale": 0.75}
				}
				""");
		assertEquals(List.of(), p.problems(), "an old pack's \"alert\" still loads (it changes nothing)");
		ThemeDraft d = p.draft();
		assertEquals("ember", d.id());
		assertEquals("Ember", d.name());
		assertEquals("Vigil in orange.", d.description());
		assertEquals("vigil", d.parent());
		assertEquals(PanelStyle.LINES, d.panel());
		assertEquals(Corner.SQUARE, d.corner());
		assertEquals(ThemeSpec.Rule.DOTTED, d.rule());
		assertEquals(true, d.edge());
		assertEquals(Background.ALWAYS, d.background());
		assertEquals(4, d.padX());
		assertEquals(3, d.padY());
		assertEquals(1, d.lineGap());
		assertEquals(2, d.bigNumber());
		assertEquals(Motion.ALERTS, d.motion());
		assertEquals(Icons.PACK, d.icons());
		assertEquals(Map.of(ColourRole.ACCENT, 0xFFFF8A3D, ColourRole.SURFACE, 0xB0000000), d.colours());
		assertEquals(List.of("starred_mobs.panel", "terminal_helper.panes_ahead", "theme_note", "scale"),
				List.copyOf(d.defaults().keySet()));
		assertEquals(false, d.defaults().get("starred_mobs.panel"));
		assertEquals(2, d.defaults().get("terminal_helper.panes_ahead"));
		assertEquals("x", d.defaults().get("theme_note"));
		assertEquals(0.75, d.defaults().get("scale"));
	}

	@Test
	void anEmptyObjectSetsNothing() {
		var p = parse("{}");
		assertEquals(List.of(), p.problems());
		assertEquals(ThemeDraft.empty("ember", null), p.draft());
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "   ", "[1, 2]", "\"text\"", "{\"name\": ", "nonsense {"})
	void aFileThatIsNoObjectIsBrokenAndSaysWhy(String json) {
		var p = parse(json);
		assertTrue(p.broken());
		assertNull(p.draft());
		assertEquals(List.of("theme.json"), keys(p));
		assertTrue(p.problems().getFirst().message().startsWith("can't be read ("), p.problems().toString());
		assertTrue(p.problems().getFirst().message().endsWith("the pack is left out"));
		assertFalse(p.problems().getFirst().message().contains("http"), "no link to Gson's pages");
	}

	@Test
	void aTrailingCommaIsAnErrorWithItsLine() {
		var p = parse("{\n \"name\": \"Ember\",\n \"colours\": {\"accent\": \"#FF8A3D\",}\n}");
		assertTrue(p.broken());
		assertTrue(p.problems().getFirst().message().contains("line 3"), p.problems().toString());
	}

	@Test
	void aNullTextIsBrokenToo() {
		assertTrue(ThemeFile.parse("ember", null).broken());
	}

	@Test
	void aByteOrderMarkAndCommentsAreFine() {
		var p = parse("\uFEFF{ // made in Notepad\n \"name\": \"Ember\", /* orange */\n \"colours\": {\"accent\": \"FF8A3D\"}\n}");
		assertEquals(List.of(), p.problems(), p.problems().toString());
		assertEquals("Ember", p.draft().name());
		assertEquals(0xFFFF8A3D, p.draft().colours().get(ColourRole.ACCENT));
	}

	@Test
	void unknownKeysAreReportedOneByOneAndTheRestIsRead() {
		var p = parse("""
				{"nmae": "Ember", "panel": {"stlye": "lines", "padX": 2}, "colours": {"acent": "#FF0000", "gold": "#FFEE00"}}
				""");
		assertEquals(List.of("nmae", "panel.stlye", "colours.acent"), keys(p));
		assertTrue(p.problems().get(0).message().contains("isn't a key this version knows"));
		assertTrue(p.problems().get(0).message().contains("name,"), "names the known keys");
		assertEquals(2, p.draft().padX());
		assertEquals(0xFFFFEE00, p.draft().colours().get(ColourRole.GOLD));
		assertNull(p.draft().name());
		assertEquals(1, p.draft().colours().size());
	}

	@Test
	void colorsIsColours() {
		var p = parse("{\"colors\": {\"accent\": \"#00FF00\"}}");
		assertEquals(List.of(), p.problems());
		assertEquals(0xFF00FF00, p.draft().colours().get(ColourRole.ACCENT));
	}

	@Test
	void bothSpellingsAreReadAndSaidOnce() {
		var p = parse("{\"colours\": {\"accent\": \"#00FF00\", \"gold\": \"#111111\"}, \"colors\": {\"accent\": \"#0000FF\"}}");
		assertEquals(List.of("colors"), keys(p));
		assertEquals(0xFF0000FF, p.draft().colours().get(ColourRole.ACCENT));
		assertEquals(0xFF111111, p.draft().colours().get(ColourRole.GOLD));
	}

	@ParameterizedTest
	@ValueSource(strings = {"\"#12345\"", "\"#GGGGGG\"", "\"-123456\"", "\"\"", "\"#1234567\"", "16711680", "true", "{}"})
	void aBadColourIsReportedAndLeftToTheParent(String value) {
		var p = parse("{\"colours\": {\"accent\": " + value + ", \"gold\": \"#AA112233\"}}");
		assertEquals(List.of("colours.accent"), keys(p));
		assertTrue(p.problems().getFirst().message().contains("the parent's is used"));
		assertFalse(p.draft().colours().containsKey(ColourRole.ACCENT));
		assertEquals(0xAA112233, p.draft().colours().get(ColourRole.GOLD));
	}

	@Test
	void everyRoleHasAKeyThatReadsBack() {
		for (ColourRole r : ColourRole.values()) {
			assertEquals(Optional.of(r), ColourRole.byKey(r.key()));
			var p = parse("{\"colours\": {\"" + r.key() + "\": \"#010203\"}}");
			assertEquals(List.of(), p.problems(), r.key());
			assertEquals(0xFF010203, p.draft().colours().get(r));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"\"padX\": 9", "\"padX\": -1", "\"padX\": 2.5", "\"padX\": \"3\"",
			"\"padY\": 7", "\"lineGap\": 5", "\"bigNumber\": 0", "\"bigNumber\": 3", "\"bigNumber\": 1.5"})
	void numbersOutsideTheirBoundsFallBack(String entry) {
		var p = parse("{\"panel\": {" + entry + ", \"edge\": true}}");
		String key = entry.substring(1, entry.indexOf('"', 1));
		assertEquals(List.of("panel." + key), keys(p));
		assertTrue(p.problems().getFirst().message().startsWith("needs a whole number from "));
		assertEquals(true, p.draft().edge(), "the rest of the panel is read");
	}

	@Test
	void numbersAtTheirBoundsAreTaken() {
		var p = parse("{\"panel\": {\"padX\": 8, \"padY\": 0, \"lineGap\": 4, \"bigNumber\": 1}}");
		assertEquals(List.of(), p.problems());
		assertEquals(8, p.draft().padX());
		assertEquals(0, p.draft().padY());
		assertEquals(4, p.draft().lineGap());
		assertEquals(1, p.draft().bigNumber());
	}

	@Test
	void choicesIgnoreCaseAndNameTheirOptionsWhenWrong() {
		var p = parse("{\"motion\": \"wobbly\", \"icons\": 3, \"panel\": {\"style\": \"Slab\", \"corner\": \"round\", \"background\": \"maybe\", \"rule\": \"dashed\"}}");
		assertEquals(PanelStyle.SLAB, p.draft().panel());
		assertEquals(List.of("motion", "icons", "panel.corner", "panel.background", "panel.rule"), keys(p));
		assertTrue(p.problems().get(4).message().contains("solid, dotted"), p.problems().get(4).message());
		assertNull(p.draft().rule(), "a wrong rule comes from the parent");
		assertTrue(p.problems().get(0).message().contains("full, alerts, none"), p.problems().get(0).message());
		assertTrue(p.problems().get(2).message().contains("cut, square"));
	}

	@Test
	void edgeNeedsABoolean() {
		var p = parse("{\"panel\": {\"edge\": \"yes\"}}");
		assertEquals(List.of("panel.edge"), keys(p));
		assertNull(p.draft().edge());
	}

	@Test
	void objectsWhereTheyBelong() {
		var p = parse("{\"panel\": \"lines\", \"colours\": [\"#FFFFFF\"], \"defaults\": true}");
		assertEquals(List.of("panel", "colours", "defaults"), keys(p));
		assertTrue(p.problems().stream().allMatch(x -> x.message().startsWith("needs { ... }")));
	}

	@Test
	void namesAreTrimmedCutAndNeverEmpty() {
		assertEquals("Ember", parse("{\"name\": \"  Ember  \"}").draft().name());
		var empty = parse("{\"name\": \"   \", \"description\": 5}");
		assertEquals(List.of("name", "description"), keys(empty));
		assertNull(empty.draft().name());
		var longName = parse("{\"name\": \"" + "x".repeat(30) + "\"}");
		assertEquals(List.of("name"), keys(longName));
		assertEquals(ThemeFile.MAX_NAME, longName.draft().name().length());
		var longDescription = parse("{\"description\": \"" + "✦".repeat(130) + "\"}");
		assertEquals(ThemeFile.MAX_DESCRIPTION, longDescription.draft().description().codePointCount(0,
				longDescription.draft().description().length()));
	}

	@Test
	void extendsIsAnIdInLowerCase() {
		assertEquals("my-theme", parse("{\"extends\": \" My-Theme \"}").draft().parent());
		var bad = parse("{\"extends\": \"../../etc\"}");
		assertEquals(List.of("extends"), keys(bad));
		assertNull(bad.draft().parent());
		assertEquals(List.of("extends"), keys(parse("{\"extends\": [\"vigil\"]}")));
	}

	@Test
	void aNewerFormatIsReadAsFarAsItGoes() {
		var p = parse("{\"format\": 2, \"name\": \"Ember\"}");
		assertEquals(List.of("format"), keys(p));
		assertTrue(p.problems().getFirst().message().contains("newer DungeonKit"));
		assertEquals("Ember", p.draft().name());
		assertEquals(List.of("format"), keys(parse("{\"format\": \"one\"}")));
		assertEquals(List.of("format"), keys(parse("{\"format\": 0}")));
	}

	@Test
	void defaultsTakeSingleValuesForWellFormedKeys() {
		var p = parse("{\"defaults\": {\"Starred Mobs\": true, \"a.b.c\": 1, \"splits\": [1], \"run_overview\": {}, \"score\": false}}");
		assertEquals(List.of("defaults.Starred Mobs", "defaults.a.b.c", "defaults.splits", "defaults.run_overview"), keys(p));
		assertEquals(Map.of("score", false), p.draft().defaults());
	}

	@Test
	void problemsNameTheirPack() {
		var p = parse("{\"x\": 1}");
		assertEquals("ember", p.problems().getFirst().theme());
		assertTrue(p.problems().getFirst().toString().startsWith("ember: x: "));
	}

	@Test
	void idsComeFromTheFolderOrZipName() {
		assertEquals(Optional.of("my-theme"), ThemeFile.idFor("My Theme"));
		assertEquals(Optional.of("ember_2"), ThemeFile.idFor("Ember_2.zip"));
		assertEquals(Optional.of("ember"), ThemeFile.idFor("ember.ZIP"));
		assertEquals(Optional.empty(), ThemeFile.idFor("Ëmber"));
		assertEquals(Optional.empty(), ThemeFile.idFor(".zip"));
		assertEquals(Optional.empty(), ThemeFile.idFor("../x"));
		assertEquals(Optional.empty(), ThemeFile.idFor("x".repeat(ThemeFile.MAX_ID + 1)));
		assertEquals(Optional.of("x".repeat(ThemeFile.MAX_ID)), ThemeFile.idFor("x".repeat(ThemeFile.MAX_ID)));
	}
}
