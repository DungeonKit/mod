package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every panel a feature makes says which sigil it has: without one it would show the mod's mark. */
class PanelSigilsTest {
	private static final Pattern PANEL = Pattern.compile("new Panel\\([^)]*\\)(\\.sigil\\(Sigil\\.\\w+\\))?");

	@Test
	void everyFeaturePanelHasItsSigil() throws IOException {
		List<Path> files;
		try (Stream<Path> walk = Files.walk(Path.of("src/main/java/dev/dungeonkit/feature"))) {
			files = walk.filter(p -> p.toString().endsWith(".java")).toList();
		}
		int panels = 0;
		for (Path file : files) {
			Matcher m = PANEL.matcher(Files.readString(file));
			while (m.find()) {
				panels++;
				assertTrue(m.group(1) != null, file + ": " + m.group());
			}
		}
		assertFalse(panels < 20, "found the panels: " + panels);
	}
}
