package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ThemeResolverTest {
	private static ThemeDraft pack(String id, String json) {
		var p = ThemeFile.parse(id, json);
		assertEquals(List.of(), p.problems(), p.problems().toString());
		return p.draft();
	}

	private static ThemeResolver.Resolved one(ThemeDraft... packs) {
		var r = ThemeResolver.resolve(List.of(packs));
		return r.themes().get(packs[0].id());
	}

	@Test
	void aPackWithoutExtendsIsCryptlightWithItsChanges() {
		var r = one(pack("ember", "{\"colours\": {\"accent\": \"#FF8A3D\"}}"));
		assertEquals(List.of(), r.problems());
		ThemeSpec s = r.spec();
		assertEquals("ember", s.id());
		assertEquals("ember", s.name(), "no name: called by its id");
		assertEquals("", s.description());
		assertEquals("cryptlight", s.parent());
		assertEquals(0xFFFF8A3D, s.colour(ColourRole.ACCENT));
		for (ColourRole c : ColourRole.values()) {
			if (c != ColourRole.ACCENT) assertEquals(BuiltinThemes.CRYPTLIGHT.colour(c), s.colour(c), c.key());
		}
		assertEquals(BuiltinThemes.CRYPTLIGHT.panel(), s.panel());
		assertEquals(BuiltinThemes.CRYPTLIGHT.padX(), s.padX());
		assertEquals(BuiltinThemes.CRYPTLIGHT.motion(), s.motion());
		assertEquals(false, s.builtIn());
	}

	@Test
	void anEmptyPackOnABuiltInIsThatThemeUnderItsOwnId() {
		for (ThemeSpec b : BuiltinThemes.ALL) {
			ThemeSpec s = one(pack("copy", "{\"extends\": \"" + b.id() + "\"}")).spec();
			ThemeSpec same = new ThemeSpec("copy", "copy", "", b.id(), b.panel(), b.corner(), b.rule(), b.edge(), b.background(), b.padX(),
					b.padY(), b.lineGap(), b.bigNumber(), b.motion(), b.icons(), b.colours(), b.defaults());
			assertEquals(same, s, b.id());
		}
	}

	@Test
	void aChainTakesEachValueFromTheNearestThatSetsIt() {
		var a = pack("a", "{\"name\": \"A\", \"extends\": \"b\", \"colours\": {\"gold\": \"#000001\"}, \"defaults\": {\"x\": 1}}");
		var b = pack("b", "{\"name\": \"B\", \"description\": \"Bee\", \"extends\": \"competitive\", \"motion\": \"full\","
				+ " \"colours\": {\"gold\": \"#000002\", \"accent\": \"#000003\"}, \"defaults\": {\"x\": 2, \"y\": 3}}");
		var r = ThemeResolver.resolve(List.of(a, b));
		ThemeSpec s = r.themes().get("a").spec();
		assertEquals("A", s.name());
		assertEquals("", s.description(), "a description belongs to its pack");
		assertEquals("b", s.parent());
		assertEquals(0xFF000001, s.colour(ColourRole.GOLD));
		assertEquals(0xFF000003, s.colour(ColourRole.ACCENT));
		assertEquals(BuiltinThemes.COMPETITIVE.colour(ColourRole.TEXT_PRIMARY), s.colour(ColourRole.TEXT_PRIMARY));
		assertEquals(Motion.FULL, s.motion());
		assertEquals(PanelStyle.LINES, s.panel());
		assertEquals(1, s.defaults().get("x"));
		assertEquals(3, s.defaults().get("y"));
		assertTrue(s.defaults().keySet().containsAll(BuiltinThemes.COMPETITIVE.defaults().keySet()));
		assertEquals("Bee", r.themes().get("b").spec().description());
		assertEquals("competitive", r.themes().get("b").spec().parent());
		assertEquals(List.of("a", "b"), List.copyOf(r.themes().keySet()));
	}

	@Test
	void anUnknownParentFallsBackToCryptlightAndSaysSo() {
		var r = one(pack("ember", "{\"extends\": \"nowhere\", \"motion\": \"none\"}"));
		assertEquals(1, r.problems().size());
		assertEquals("extends", r.problems().getFirst().key());
		assertTrue(r.problems().getFirst().message().contains("\"nowhere\", which isn't installed"));
		assertEquals("cryptlight", r.spec().parent());
		assertEquals(Motion.NONE, r.spec().motion(), "its own values stay");
		assertEquals(BuiltinThemes.CRYPTLIGHT.panel(), r.spec().panel());
	}

	@Test
	void anUnknownParentFurtherUpIsNamedWithThePackThatHasIt() {
		var r = ThemeResolver.resolve(List.of(pack("a", "{\"extends\": \"b\"}"), pack("b", "{\"extends\": \"gone\"}")));
		var a = r.themes().get("a");
		assertTrue(a.problems().getFirst().message().startsWith("b extends \"gone\""), a.problems().toString());
		assertEquals("b", a.spec().parent(), "a still takes b's values");
	}

	@Test
	void aLoopIsCutAndNamed() {
		var r = ThemeResolver.resolve(List.of(
				pack("a", "{\"extends\": \"b\", \"colours\": {\"gold\": \"#000001\"}}"),
				pack("b", "{\"extends\": \"c\", \"colours\": {\"accent\": \"#000002\"}}"),
				pack("c", "{\"extends\": \"b\"}")));
		var a = r.themes().get("a");
		assertEquals(1, a.problems().size());
		assertTrue(a.problems().getFirst().message().contains("(b → c → b)"), a.problems().toString());
		assertEquals(0xFF000001, a.spec().colour(ColourRole.GOLD));
		assertEquals(0xFF000002, a.spec().colour(ColourRole.ACCENT));
		assertEquals(BuiltinThemes.CRYPTLIGHT.panel(), a.spec().panel());
		assertTrue(r.themes().get("b").problems().getFirst().message().contains("(b → c → b)"));
		assertTrue(r.themes().get("c").problems().getFirst().message().contains("(c → b → c)"));
		assertEquals(3, r.themes().size(), "all three can still be used");
	}

	@Test
	void aPackThatExtendsItselfIsALoopOfOne() {
		var r = one(pack("self", "{\"extends\": \"self\"}"));
		assertTrue(r.problems().getFirst().message().contains("(self → self)"));
		assertEquals("cryptlight", r.spec().parent());
	}

	@Test
	void aPackCalledLikeABuiltInOrTwiceIsLeftOut() {
		var r = ThemeResolver.resolve(List.of(pack("vigil", "{}"), pack("ember", "{\"name\": \"First\"}"),
				pack("ember", "{\"name\": \"Second\"}"), pack("Cryptlight", "{}")));
		assertEquals(List.of("ember"), List.copyOf(r.themes().keySet()));
		assertEquals("First", r.themes().get("ember").spec().name());
		assertEquals(List.of("vigil", "ember", "Cryptlight"), r.leftOut().stream().map(ThemeProblem::theme).toList());
	}

	@Test
	void builtInsAreAlwaysThereAndNeverReplaced() {
		var r = ThemeResolver.resolve(List.of());
		assertEquals(Map.of(), r.themes());
		assertEquals(List.of(), r.leftOut());
	}

	@Test
	void aLongChainResolves() {
		var packs = new java.util.ArrayList<ThemeDraft>();
		for (int i = 0; i < 50; i++) {
			packs.add(pack("p" + i, i == 49 ? "{\"extends\": \"vigil\", \"panel\": {\"padX\": 5}}"
					: "{\"extends\": \"p" + (i + 1) + "\"}"));
		}
		var r = ThemeResolver.resolve(packs);
		assertEquals(5, r.themes().get("p0").spec().padX());
		assertEquals(BuiltinThemes.VIGIL.edge(), r.themes().get("p0").spec().edge());
	}
}
