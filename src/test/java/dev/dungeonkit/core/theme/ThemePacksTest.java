package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.theme.ThemePacks.Source;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The themes folder as the glue hands it over: names and texts, never paths (docs/DESIGN.md "Theme packs"). */
class ThemePacksTest {
	private static String ember() throws IOException {
		return Files.readString(Path.of("docs/example-theme/theme.json"), StandardCharsets.UTF_8);
	}

	@Test
	void noPacksIsTheFourBuiltIns() {
		ThemeRegistry r = ThemePacks.read(List.of());
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive"), r.ids());
		assertEquals(List.of(), r.packs());
		assertEquals(List.of(), r.allProblems());
	}

	@Test
	void theExamplePackComesAfterTheBuiltInsUnderItsFoldersId() throws IOException {
		ThemeRegistry r = ThemePacks.read(List.of(new Source("Ember", ember())));
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive", "ember"), r.ids());
		ThemeSpec s = r.byId("ember");
		assertEquals("Ember", s.name());
		assertEquals("vigil", s.parent());
		assertEquals(0xFFFF8A3D, s.colour(ColourRole.ACCENT));
		assertEquals(List.of(), r.problems("ember"));
		assertEquals(List.of(), r.allProblems());
	}

	@Test
	void aZipIsReadLikeAFolderAndTheIdIsLowerCaseWithDashes() {
		ThemeRegistry r = ThemePacks.read(List.of(new Source("My Theme.zip", "{\"extends\": \"competitive\"}")));
		assertEquals("my-theme", r.packs().getFirst().id());
		assertEquals(BuiltinThemes.COMPETITIVE.panel(), r.byId("My-Theme").panel(), "found in any case");
	}

	@Test
	void aFileProblemAndAChainProblemAreBothThePacks() {
		ThemeRegistry r = ThemePacks.read(List.of(new Source("odd", "{\"extends\": \"gone\", \"colours\": {\"accent\": \"red\"}}")));
		List<ThemeProblem> p = r.problems("odd");
		assertEquals(List.of("colours.accent", "extends"), p.stream().map(ThemeProblem::key).toList(), p.toString());
		assertTrue(r.find("odd").isPresent(), "still usable");
		assertEquals(p, r.allProblems());
	}

	@Test
	void unreadableMissingOrBadlyNamedPacksAreLeftOutWithWhy() {
		ThemeRegistry r = ThemePacks.read(List.of(
				new Source("broken", "{ \"name\": "),
				new Source("empty", null),
				new Source("Tëst!", "{}"),
				new Source("vigil", "{}"),
				new Source("fine", "{}")));
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive", "fine"), r.ids());
		assertEquals(List.of("broken", "empty", "Tëst!", "vigil"), r.leftOut().stream().map(ThemeProblem::theme).toList());
		assertTrue(r.leftOut().get(1).message().contains("missing"), r.leftOut().toString());
		assertTrue(r.leftOut().get(2).message().contains("rename"), r.leftOut().toString());
		assertTrue(r.leftOut().get(3).message().contains("built-in"), r.leftOut().toString());
		assertEquals(BuiltinThemes.VIGIL, r.byId("vigil"), "the built-in stays");
	}

	@Test
	void theFirstOfTwoWithOneIdIsUsedAndKeepsItsOwnProblems() {
		ThemeRegistry r = ThemePacks.read(List.of(
				new Source("ember", "{\"name\": \"Folder\"}"),
				new Source("Ember.zip", "{\"name\": \"Zip\", \"colours\": {\"accent\": \"nope\"}}")));
		assertEquals("Folder", r.byId("ember").name());
		assertEquals(List.of(), r.problems("ember"), "the zip's problem isn't the folder's");
		assertEquals(1, r.leftOut().size());
		assertTrue(r.leftOut().getFirst().message().contains("twice"));
	}

	@Test
	void anIdThatIsntInstalledIsDrawnAsCryptlight() {
		ThemeRegistry r = ThemePacks.read(List.of());
		assertEquals(Optional.empty(), r.find("ember"));
		assertEquals(BuiltinThemes.CRYPTLIGHT, r.byId("ember"));
		assertEquals(BuiltinThemes.CRYPTLIGHT, r.byId(null));
	}

	@Test
	void onlyThePacksOwnFilesAreTakenFromAZip() {
		assertEquals(Optional.of("theme.json"), ThemePacks.zipEntry("theme.json", ""));
		assertEquals(Optional.of("pack.png"), ThemePacks.zipEntry("pack.png", ""));
		assertEquals(Optional.of("textures/sigils/run_info.png"), ThemePacks.zipEntry("textures/sigils/run_info.png", ""));
		assertEquals(Optional.of("theme.json"), ThemePacks.zipEntry("Ember/theme.json", "Ember/"));
		for (String bad : List.of("../theme.json", "/theme.json", "a/../theme.json", "C:/theme.json", "..\\theme.json",
				"./theme.json", "textures/../theme.json", "readme.md", "textures/sigils/x.txt", "textures/other/x.png",
				"textures/sigils/sub/x.png", "Other/theme.json", "")) {
			assertEquals(Optional.empty(), ThemePacks.zipEntry(bad, bad.startsWith("Other") ? "Ember/" : ""), bad);
		}
		assertEquals(Optional.empty(), ThemePacks.zipEntry("Ember/../theme.json", "Ember/"));
	}

	@Test
	void aZipsPackIsAtItsTopOrInItsOneFolder() {
		assertEquals("", ThemePacks.zipRoot(List.of("pack.png", "theme.json")));
		assertEquals("Ember/", ThemePacks.zipRoot(List.of("Ember/", "Ember/pack.png", "Ember/theme.json")));
		assertEquals("", ThemePacks.zipRoot(List.of("A/theme.json", "B/theme.json")), "two packs in one zip: neither");
		assertEquals("", ThemePacks.zipRoot(List.of("A/theme.json", "theme.json")), "the top one wins");
		assertEquals("", ThemePacks.zipRoot(List.of("../theme.json", "a/b/theme.json")));
	}
}
