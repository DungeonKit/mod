package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

/** {@code /dk theme export}'s file ({@link ThemeFile#write}) and the built-in it extends ({@link ThemeRegistry#root}). */
class ThemeExportTest {
	static Stream<ThemeSpec> themes() throws Exception {
		List<ThemeSpec> out = new ArrayList<>(BuiltinThemes.ALL);
		out.add(ember().find("ember").orElseThrow());
		return out.stream();
	}

	static ThemeRegistry ember() throws Exception {
		return ThemePacks.read(List.of(new ThemePacks.Source("Ember", Files.readString(Path.of("docs/example-theme/theme.json")))));
	}

	@ParameterizedTest
	@MethodSource("themes")
	void theFileReadsBackCleanAndMakesTheSameTheme(ThemeSpec theme) throws Exception {
		String root = ember().root(theme).id();
		ThemeSpec mine = theme.renamed("mine", "Mine", root);
		String json = ThemeFile.write(mine, root);
		ThemeFile.Parsed p = ThemeFile.parse("mine", json);
		assertTrue(p.problems().isEmpty(), p.problems().toString());
		ThemeSpec back = ThemeResolver.over(p.draft(), BuiltinThemes.byId(root).orElseThrow());
		// A choice among the defaults reads back as its word ("box"), which the check turns into the choice again: the same file.
		assertEquals(json, ThemeFile.write(back, root));
		assertEquals(mine.colours(), back.colours());
		// Every key is written out, also where it is the parent's.
		for (ColourRole r : ColourRole.values()) assertTrue(json.contains("\"" + r.key() + "\""), r.key());
		assertTrue(json.contains("\"extends\": \"" + root + "\""));
	}

	@Test
	void aPackEndsAtItsBuiltIn() throws Exception {
		ThemeRegistry r = ThemePacks.read(List.of(new ThemePacks.Source("a", "{\"extends\": \"b\"}"),
				new ThemePacks.Source("b", "{\"extends\": \"vigil\"}"), new ThemePacks.Source("c", "{\"extends\": \"gone\"}"),
				new ThemePacks.Source("d", "{}")));
		assertSame(BuiltinThemes.VIGIL, r.root(r.find("a").orElseThrow()));
		assertSame(BuiltinThemes.COMPETITIVE, r.root(BuiltinThemes.COMPETITIVE));
		assertSame(BuiltinThemes.CRYPTLIGHT, r.root(r.find("c").orElseThrow()), "a missing parent ends at Cryptlight");
		assertSame(BuiltinThemes.CRYPTLIGHT, r.root(r.find("d").orElseThrow()));
		assertSame(BuiltinThemes.VIGIL, ember().root(ember().find("ember").orElseThrow()));
	}

	@Test
	void anEmptyDescriptionIsLeftOut() {
		ThemeSpec bare = new ThemeSpec("x", "X", "", "cryptlight", BuiltinThemes.CRYPTLIGHT.panel(), BuiltinThemes.CRYPTLIGHT.corner(),
				BuiltinThemes.CRYPTLIGHT.rule(), false, BuiltinThemes.CRYPTLIGHT.background(), 6, 4, 2, 2,
				BuiltinThemes.CRYPTLIGHT.motion(), BuiltinThemes.CRYPTLIGHT.icons(), BuiltinThemes.CRYPTLIGHT.colours(), java.util.Map.of());
		String json = ThemeFile.write(bare, "cryptlight");
		assertFalse(json.contains("description"));
		assertTrue(ThemeFile.parse("x", json).problems().isEmpty());
		assertNull(ThemeFile.parse("x", json).draft().description());
	}

	@Test
	void aBrokenFileSaysWhereWithoutJavaNames() {
		String why = ThemeFile.parse("x", "{").problems().getFirst().message();
		assertTrue(why.contains("line 1"), why);
		assertFalse(why.contains("java."), why);
		assertFalse(why.contains("Exception"), why);
	}
}
