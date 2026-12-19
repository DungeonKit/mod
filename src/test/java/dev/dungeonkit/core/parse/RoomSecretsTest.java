package dev.dungeonkit.core.parse;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.event.ActionBarEvent;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class RoomSecretsTest {
	/** The way the text arrives in the game: raw, cleaned by {@link ActionBarEvent}. */
	@TestFactory
	Stream<DynamicTest> everySampleLine() {
		List<String> lines = Samples.lines("actionbar_secrets.txt");
		assertEquals(19, lines.size());
		return lines.stream().map(line -> {
			int tab = line.indexOf('\t');
			String expected = line.substring(0, tab), raw = line.substring(tab + 1);
			return DynamicTest.dynamicTest(expected + " from \"" + raw + "\"", () -> assertEquals(expected,
					RoomSecrets.parse(ActionBarEvent.of(raw).plain()).map(s -> s.found() + "/" + s.total()).orElse("none")));
		});
	}

	@Test
	void aNumberTooLongForASecretCountIsNoCount() {
		assertEquals(Optional.empty(), RoomSecrets.parse("99999999999/99999999999 Secrets"));
	}
}
