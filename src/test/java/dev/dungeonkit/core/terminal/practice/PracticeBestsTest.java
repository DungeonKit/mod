package dev.dungeonkit.core.terminal.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.dungeonkit.core.terminal.TerminalKind;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class PracticeBestsTest {
	@Test
	void aFasterTimeIsANewBest() {
		PracticeBests b = new PracticeBests();
		assertEquals(OptionalLong.empty(), b.best(TerminalKind.IN_ORDER));
		assertTrue(b.record(TerminalKind.IN_ORDER, 4_200), "the first one");
		assertFalse(b.record(TerminalKind.IN_ORDER, 4_200), "a tie isn't");
		assertFalse(b.record(TerminalKind.IN_ORDER, 5_000));
		assertTrue(b.record(TerminalKind.IN_ORDER, 3_900));
		assertEquals(OptionalLong.of(3_900), b.best(TerminalKind.IN_ORDER));
		assertEquals(OptionalLong.empty(), b.best(TerminalKind.PANES), "per kind");
		assertFalse(b.record(TerminalKind.PANES, 0), "no time");
	}

	@Test
	void readsBackWhatItWrites() {
		PracticeBests b = new PracticeBests();
		b.record(TerminalKind.SAME_COLOUR, 2_345);
		b.record(TerminalKind.SELECT_COLOUR, 6_789);
		assertEquals("{\"version\":1,\"bests\":{\"select\":6789,\"same\":2345}}", b.toJson().toString());
		PracticeBests back = PracticeBests.fromJson(JsonParser.parseString(b.toJson().toString()));
		assertEquals(OptionalLong.of(2_345), back.best(TerminalKind.SAME_COLOUR));
		assertEquals(OptionalLong.of(6_789), back.best(TerminalKind.SELECT_COLOUR));
	}

	@Test
	void skipsWhatItCantRead() {
		PracticeBests b = PracticeBests.fromJson(JsonParser.parseString(
				"{\"bests\":{\"order\":\"fast\",\"panes\":-5,\"melody\":100,\"starts\":1500}}"));
		assertEquals(OptionalLong.empty(), b.best(TerminalKind.IN_ORDER));
		assertEquals(OptionalLong.empty(), b.best(TerminalKind.PANES));
		assertEquals(OptionalLong.of(1_500), b.best(TerminalKind.STARTS_WITH));
		assertEquals(OptionalLong.empty(), PracticeBests.fromJson(JsonParser.parseString("[1]")).best(TerminalKind.PANES));
		assertEquals(OptionalLong.empty(), PracticeBests.fromJson(null).best(TerminalKind.PANES));
	}
}
