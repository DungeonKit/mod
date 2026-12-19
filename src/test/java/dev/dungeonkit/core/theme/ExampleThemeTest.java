package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.theme.ThemeSpec.Choice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** {@code docs/THEMES.md} and {@code docs/example-theme} say what the code reads. */
class ExampleThemeTest {
	private static final Path DOC = Path.of("docs/THEMES.md");
	private static final Path EXAMPLE = Path.of("docs/example-theme/theme.json");

	private static List<String> jsonBlocks() throws IOException {
		Matcher m = Pattern.compile("```json\\n(.*?)```", Pattern.DOTALL).matcher(Files.readString(DOC));
		List<String> out = new ArrayList<>();
		while (m.find()) out.add(m.group(1));
		return out;
	}

	@Test
	void theExamplePackReadsWithoutAProblem() throws IOException {
		var parsed = ThemeFile.parse("ember", Files.readString(EXAMPLE));
		assertEquals(List.of(), parsed.problems());
		var r = ThemeResolver.resolve(List.of(parsed.draft())).themes().get("ember");
		assertEquals(List.of(), r.problems());
		assertEquals("Ember", r.spec().name());
		assertEquals("vigil", r.spec().parent());
		assertEquals(0xFFFF8A3D, r.spec().colour(ColourRole.ACCENT));
	}

	@Test
	void theFullExampleIsTheExamplePack() throws IOException {
		assertEquals(Files.readString(EXAMPLE), jsonBlocks().get(1));
	}

	@Test
	void everyExampleOnThePageReads() throws IOException {
		for (String json : jsonBlocks()) {
			assertEquals(List.of(), ThemeFile.parse("doc", json).problems(), json);
		}
	}

	@Test
	void thePageNamesEveryColourAndChoice() throws IOException {
		String doc = Files.readString(DOC);
		for (ColourRole r : ColourRole.values()) assertTrue(doc.contains("`" + r.key() + "`"), r.key());
		for (Class<?> c : ThemeSpec.class.getDeclaredClasses()) {
			if (!c.isEnum()) continue;
			for (Object e : c.getEnumConstants()) {
				assertTrue(doc.contains("`" + ((Choice) e).key() + "`"), c.getSimpleName() + " " + e);
			}
		}
	}
}
