package dev.dungeonkit.core.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.Samples;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TerminalTitleTest {
	@Test
	void everySampleTitleParsesToItsKind() {
		for (String line : Samples.lines("titles_terminal.txt")) {
			if (line.isBlank()) continue;
			String[] parts = line.split("\\|", 2);
			Optional<TerminalTitle> t = TerminalTitle.parse(parts[1]);
			assertTrue(t.isPresent(), line);
			assertEquals(TerminalKind.valueOf(parts[0]), t.get().kind(), line);
		}
	}

	@Test
	void startsWithKeepsTheLetterUpperCase() {
		TerminalTitle t = TerminalTitle.parse("§aWhat starts with: 'r'? ").orElseThrow();
		assertEquals(TerminalKind.STARTS_WITH, t.kind());
		assertEquals("R", t.letter());
		assertTrue(t.colour().isEmpty());
	}

	@Test
	void selectReadsOneAndTwoWordColours() {
		assertEquals(TerminalColour.RED, TerminalTitle.parse("Select all the RED items!").orElseThrow().colour().get());
		assertEquals(TerminalColour.LIGHT_BLUE,
				TerminalTitle.parse("Select all the LIGHT BLUE items!").orElseThrow().colour().get());
		assertEquals(TerminalColour.LIGHT_GRAY,
				TerminalTitle.parse("Select all the SILVER items!").orElseThrow().colour().get());
	}

	@Test
	void unknownColourOrOtherContainersAreNotTerminals() {
		assertTrue(TerminalTitle.parse("Select all the SPARKLY items!").isEmpty());
		assertTrue(TerminalTitle.parse("What starts with: ''?").isEmpty());
		assertTrue(TerminalTitle.parse("Large Chest").isEmpty());
		assertTrue(TerminalTitle.parse("Click in order").isEmpty());
		assertTrue(TerminalTitle.parse("").isEmpty());
		assertTrue(TerminalTitle.parse(null).isEmpty());
	}

	@Test
	void everyKindIsKnownToTheHelper() {
		assertTrue(TerminalKind.SAME_COLOUR.solved());
		assertTrue(TerminalKind.ON_TIME.solved());
		assertTrue(TerminalKind.IN_ORDER.solved());
	}
}
