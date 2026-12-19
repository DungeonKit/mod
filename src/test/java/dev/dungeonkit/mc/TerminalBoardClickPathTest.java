package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The hard limit, checked in the sources: the mod sends a container click in one place only, the terminal board's
 * {@code SlotClicks}, and that is only called from {@code BoardClicks.press}.
 */
class TerminalBoardClickPathTest {
	private static final Path MAIN = Path.of("src/main/java/dev/dungeonkit");

	private static List<String> calls(Pattern call) throws IOException {
		List<String> out = new ArrayList<>();
		try (Stream<Path> files = Files.walk(MAIN)) {
			for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
				Matcher m = call.matcher(Files.readString(f));
				while (m.find()) out.add(MAIN.relativize(f).toString().replace('\\', '/'));
			}
		}
		return out;
	}

	@Test
	void theOnlyContainerClickIsTheBoardsOne() throws IOException {
		assertEquals(List.of(), calls(Pattern.compile("handleContainerInput|ServerboundContainerClickPacket")));
		assertEquals(List.of("mc/TerminalBoardScreen.java"), calls(Pattern.compile("\\bslotClicked\\(")));
	}

	@Test
	void slotClicksAreSentByBoardClicksAlone() throws IOException {
		assertEquals(List.of("core/terminal/board/BoardClicks.java"), calls(Pattern.compile("\\bout\\.click\\(")));
		assertEquals(List.of("feature/terminal/TerminalBoardSession.java"), calls(Pattern.compile("\\bclicks\\.press\\(")));
	}

	/**
	 * Practice clicks a local container only: its screen is a plain screen, not a container one, never touches the player's
	 * open menu or the connection, and gets its board through the same session (so the same {@code BoardClicks.press}).
	 */
	@Test
	void practiceNeverReachesAContainer() throws IOException {
		String screen = Files.readString(MAIN.resolve("mc/TerminalPracticeScreen.java"));
		for (String banned : List.of("containerMenu", "slotClicked", "getConnection", "connection.", "ContainerScreen",
				"gameMode")) {
			assertEquals(-1, screen.indexOf(banned), banned);
		}
		assertEquals(1, screen.split("session\\.press\\(", -1).length - 1);
	}
}
