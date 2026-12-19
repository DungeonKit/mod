package dev.dungeonkit.core.puzzle.weirdos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.puzzle.weirdos.ThreeWeirdos.Weirdo;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoStatements.Kind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ThreeWeirdosTest {
	private final ThreeWeirdos solver = new ThreeWeirdos();

	private static String npc(String name, String text) {
		return "§e[NPC] §c" + name + "§f: " + text;
	}

	@Test
	void everyRewardLineIsClassifiedReward() {
		for (String line : WeirdoStatements.REWARD_LINES) {
			assertEquals(Kind.REWARD, WeirdoStatements.classify(line.replace("{name}", "Baxter")), line);
		}
	}

	@Test
	void everyOtherLineIsClassifiedWrong() {
		for (String line : WeirdoStatements.OTHER_LINES) {
			assertEquals(Kind.WRONG, WeirdoStatements.classify(line.replace("{name}", "Baxter")), line);
		}
	}

	/** From NoammAddons' solver, which leaves the end of some lines open. */
	@Test
	void referenceLinesAreKnown() {
		for (String line : List.of("At least one of them is lying, and the reward is not in Hope's chest!",
				"At least one of them is lying, and the reward is not in Hope's chest",
				"Both of them are telling the truth. Also, Hope has the reward in their chest.",
				"My chest doesn't have the reward. We are all telling the truth!",
				"The reward isn't in any of our chests!")) {
			assertEquals(Kind.REWARD, WeirdoStatements.classify(line), line);
		}
		assertEquals(Kind.WRONG,
				WeirdoStatements.classify("They are both telling the truth, the reward is in Hope's chest."));
	}

	@Test
	void noLineIsInBothSets() {
		for (String line : WeirdoStatements.REWARD_LINES) assertFalse(WeirdoStatements.OTHER_LINES.contains(line), line);
	}

	@Test
	void unrelatedTextIsUnknown() {
		assertEquals(Kind.UNKNOWN, WeirdoStatements.classify("Here, I found this map when I first entered the dungeon."));
		assertEquals(Kind.UNKNOWN, WeirdoStatements.classify("The reward is not in my chest! Really!"), "whole line only");
		assertEquals(Kind.UNKNOWN, WeirdoStatements.classify(""));
	}

	@Test
	void sampleRoomSolvesToHope() {
		List<String> lines = Samples.lines("chat_weirdos.txt");
		assertEquals(Optional.empty(), solver.onLine(lines.get(0)));
		assertEquals(Optional.of("Hope"), solver.onLine(lines.get(1)));
		assertEquals(Optional.empty(), solver.onLine(lines.get(2)));
		assertEquals(List.of(new Weirdo("Baxter", false), new Weirdo("Hope", true), new Weirdo("Ardis", false)),
				solver.weirdos());
		assertTrue(solver.active());
		solver.onLine(lines.get(3));
		assertTrue(solver.done());
		assertFalse(solver.active());
		assertEquals(Optional.of("Hope"), solver.answer(), "answer kept after the end");
	}

	@Test
	void answerFirstThenOthersAreWrong() {
		assertEquals(Optional.of("Ardis"), solver.onLine(npc("Ardis", "The reward isn't in any of our chests.")));
		solver.onLine(npc("Hope", "The reward is in my chest."));
		assertEquals(List.of(new Weirdo("Ardis", true), new Weirdo("Hope", false)), solver.weirdos());
	}

	@Test
	void namedRewardLineIsAboutTheSpeaker() {
		assertEquals(Optional.of("Baxter"),
				solver.onLine(npc("Baxter", "Both of them are telling the truth. Also, Hope has the reward in their chest!")));
	}

	@Test
	void repeatingTheAnswerLineDoesNotReannounce() {
		String line = npc("Hope", "My chest has the reward and I'm telling the truth!");
		assertEquals(Optional.of("Hope"), solver.onLine(line));
		assertEquals(Optional.empty(), solver.onLine(line));
		assertEquals(1, solver.weirdos().size());
	}

	@Test
	void aSecondRewardSpeakerDoesNotReplaceTheFirst() {
		solver.onLine(npc("Hope", "The reward is not in my chest!"));
		assertEquals(Optional.empty(), solver.onLine(npc("Baxter", "The reward is not in my chest!")));
		assertEquals(Optional.of("Hope"), solver.answer());
		assertEquals(1, solver.weirdos().size(), "the conflicting speaker isn't listed");
	}

	@Test
	void otherNpcsAndPlayerChatAreIgnored() {
		int v = solver.version();
		solver.onLine("§e[NPC] §bMort§f: Here, I found this map when I first entered the dungeon.");
		solver.onLine("Party > [MVP+] Hope: The reward is not in my chest!");
		solver.onLine("Hope: The reward is not in my chest!");
		assertEquals(v, solver.version());
		assertFalse(solver.active());
		assertEquals(Optional.empty(), solver.answer());
	}

	@Test
	void atMostThreeWeirdos() {
		solver.onLine(npc("A", "One of us is telling the truth!"));
		solver.onLine(npc("B", "We are all telling the truth!"));
		solver.onLine(npc("C", "One of the others is lying."));
		solver.onLine(npc("D", "The reward is in my chest."));
		assertEquals(3, solver.weirdos().size());
	}

	@Test
	void failLineEndsThePuzzleAndLaterLinesAreIgnored() {
		solver.onLine(npc("Baxter", "One of us is telling the truth!"));
		solver.onLine("§c§lPUZZLE FAIL! §r§bSteve §r§ewas fooled by §r§cBaxter§r§e! §r§4Y§r§ci§r§6k§r§ee§r§as§r§2!");
		assertTrue(solver.done());
		assertEquals(Optional.empty(), solver.onLine(npc("Hope", "The reward is not in my chest!")));
		assertEquals(Optional.empty(), solver.answer());
	}

	@Test
	void finishFromTabAndResetForNextRun() {
		solver.onLine(npc("Hope", "The reward is not in my chest!"));
		solver.finish();
		assertTrue(solver.done());
		int v = solver.version();
		solver.reset();
		assertTrue(solver.version() > v);
		assertFalse(solver.done());
		assertEquals(List.of(), solver.weirdos());
		assertEquals(Optional.empty(), solver.answer());
		assertEquals(Optional.of("Ardis"), solver.onLine(npc("Ardis", "The reward is not in my chest!")));
	}

	@Test
	void resetWhenEmptyDoesNotBumpVersion() {
		int v = solver.version();
		solver.reset();
		assertEquals(v, solver.version());
	}

	@Test
	void weirdosViewIsReadOnly() {
		solver.onLine(npc("Hope", "The reward is not in my chest!"));
		org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
				() -> solver.weirdos().clear());
	}
}
