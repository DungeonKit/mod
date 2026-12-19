package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.theme.Png;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The themes folder on disk: folders and zips are read, nothing else, and nothing outside a pack. */
class ThemePackFolderTest {
	@TempDir
	Path dir;

	private void zip(String name, String... entriesAndTexts) throws IOException {
		try (OutputStream out = Files.newOutputStream(dir.resolve(name)); ZipOutputStream z = new ZipOutputStream(out)) {
			for (int i = 0; i < entriesAndTexts.length; i += 2) {
				z.putNextEntry(new ZipEntry(entriesAndTexts[i]));
				z.write(entriesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
				z.closeEntry();
			}
		}
	}

	@Test
	void foldersThenZipsInNameOrderAndNothingElse() throws IOException {
		Files.createDirectories(dir.resolve("Ember"));
		Files.writeString(dir.resolve("Ember/theme.json"), "{\"name\": \"Ember\"}");
		Files.createDirectories(dir.resolve("Empty"));
		Files.createDirectories(dir.resolve(".hidden"));
		Files.writeString(dir.resolve("notes.txt"), "not a pack");
		zip("Ash.zip", "Ash/theme.json", "{\"name\": \"Ash\"}", "Ash/pack.png", "x");
		zip("Top.zip", "theme.json", "{\"name\": \"Top\"}");
		List<ThemePacks.Source> s = ThemePackFolder.sources(dir);
		assertEquals(List.of("Ember", "Empty", "Ash.zip", "Top.zip"), s.stream().map(ThemePacks.Source::fileName).toList());
		assertNull(s.get(1).themeJson());
		ThemeRegistry r = ThemePacks.read(s);
		assertEquals(List.of("cryptlight", "orbit", "vigil", "competitive", "ember", "ash", "top"), r.ids());
		assertEquals("Ash", r.byId("ash").name());
		assertEquals(1, r.leftOut().size(), r.leftOut().toString());
	}

	@Test
	void aZipEntryThatClimbsOutIsNeverRead() throws IOException {
		zip("Evil.zip", "../theme.json", "{\"name\": \"Evil\"}");
		ThemePacks.Source s = ThemePackFolder.sources(dir).getFirst();
		assertNull(s.themeJson());
		assertNull(s.error());
	}

	@Test
	void aBrokenZipOrAHugeFileIsLeftOutWithWhy() throws IOException {
		Files.writeString(dir.resolve("Bad.zip"), "this is no zip");
		Files.createDirectories(dir.resolve("Huge"));
		Files.writeString(dir.resolve("Huge/theme.json"), "{" + " ".repeat((int) ThemePackFolder.MAX_THEME_BYTES) + "}");
		List<ThemePacks.Source> s = ThemePackFolder.sources(dir);
		assertTrue(s.get(0).error().contains("too big"), s.toString());
		assertTrue(s.get(1).error() != null, s.toString());
		assertEquals(2, ThemePacks.read(s).leftOut().size());
	}

	@Test
	void aMissingFolderIsMadeAndEmpty() {
		Path themes = dir.resolve("dungeonkit/themes");
		assertEquals(List.of(), ThemePackFolder.sources(themes));
		assertTrue(Files.isDirectory(themes));
	}

	@Test
	void aFoldersIconAndSigilsAreReadAndNothingElse() throws IOException {
		Path ember = dir.resolve("Ember");
		Files.createDirectories(ember.resolve("textures/sigils"));
		Files.writeString(ember.resolve("theme.json"), "{\"name\": \"Ember\", \"icons\": \"pack\"}");
		Files.write(ember.resolve("pack.png"), Png.of(32, 32));
		Files.write(ember.resolve("textures/sigils/key.png"), Png.of(16, 16));
		Files.write(ember.resolve("textures/sigils/Not A Sigil.png"), Png.of(16, 16));
		Files.writeString(ember.resolve("textures/sigils/readme.txt"), "no");
		ThemePacks.Source s = ThemePackFolder.sources(dir).getFirst();
		assertEquals(java.util.Set.of("pack.png", "textures/sigils/key.png"), s.images().keySet());
		ThemeRegistry r = ThemePacks.read(List.of(s));
		assertTrue(r.hasIcon("ember"));
		assertEquals(List.of(), r.problems("ember"));
	}

	@Test
	void aZipsIconIsReadUnderItsFolder() throws IOException {
		try (OutputStream out = Files.newOutputStream(dir.resolve("Ash.zip")); ZipOutputStream z = new ZipOutputStream(out)) {
			z.putNextEntry(new ZipEntry("Ash/theme.json"));
			z.write("{\"name\": \"Ash\"}".getBytes(StandardCharsets.UTF_8));
			z.putNextEntry(new ZipEntry("Ash/pack.png"));
			z.write(Png.of(16, 16));
			z.putNextEntry(new ZipEntry("Ash/textures/sigils/door.png"));
			z.write(Png.of(20, 20));
			z.putNextEntry(new ZipEntry("pack.png"));
			z.write(Png.of(64, 64));
			z.closeEntry();
		}
		ThemeRegistry r = ThemePacks.read(ThemePackFolder.sources(dir));
		assertTrue(r.hasIcon("ash"));
		assertEquals(java.util.Set.of("pack.png"), r.images("ash"));
		assertEquals(1, r.problems("ash").size(), "the 20 px sigil: " + r.problems("ash"));
	}
}
