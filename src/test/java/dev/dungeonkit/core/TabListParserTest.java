package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TabListParserTest {
	@Test
	void parsesF7Sample() {
		TabListParser.Info info = TabListParser.parse(Samples.lines("tab_f7_clearing.txt"));
		List<PartyMember> m = info.members();
		assertEquals(5, m.size());

		assertEquals(new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(35), false), m.get(0));
		assertEquals(new PartyMember("Alex", Optional.of(DungeonClass.HEALER), OptionalInt.of(50), false), m.get(1));
		assertEquals(new PartyMember("Notch", Optional.of(DungeonClass.BERSERK), OptionalInt.of(42), false), m.get(2));
		assertEquals(new PartyMember("jeb_", Optional.empty(), OptionalInt.empty(), true), m.get(3));
		assertEquals(new PartyMember("Dinnerbone", Optional.of(DungeonClass.TANK), OptionalInt.empty(), false), m.get(4));

		assertEquals(OptionalInt.of(42), info.secretsFound());
		assertEquals(OptionalDouble.of(35.5), info.secretsPercent());
		assertEquals(OptionalInt.of(3), info.crypts());
		assertEquals(OptionalInt.of(12), info.completedRooms(), "not the opened ones");
		assertEquals(OptionalInt.of(1), info.deaths());
		assertEquals(OptionalInt.of(3), info.puzzleCount());
		assertEquals(List.of(
				new Puzzle("Three Weirdos", Puzzle.State.SOLVED),
				new Puzzle("Quiz", Puzzle.State.FAILED),
				new Puzzle("???", Puzzle.State.PENDING)), info.puzzles());
		assertFalse(info.puzzles().get(2).revealed());
		assertTrue(info.puzzles().get(0).revealed());
	}

	@Test
	void emptySlotsAreSkippedAndDuplicatesCollapse() {
		TabListParser.Info info = TabListParser.parse(List.of(
				"[1] Steve (Mage 10)", "[1] Steve (Mage 10)", "[2] Ghost (EMPTY)"));
		assertEquals(1, info.members().size());
	}

	@Test
	void oldDeathsFormatWithParens() {
		assertEquals(OptionalInt.of(2), TabListParser.parse(List.of(" Deaths: (2)")).deaths());
	}

	@Test
	void emptyInputGivesUnknowns() {
		assertEquals(TabListParser.Info.EMPTY, TabListParser.parse(List.of()));
		assertEquals(TabListParser.Info.EMPTY, TabListParser.parse(List.of("", "§r", "Area: Hub")));
	}

	@Test
	void unknownClassKeepsMember() {
		PartyMember p = TabListParser.parse(List.of("[5] Someone (Wizard IV)")).members().get(0);
		assertEquals(Optional.empty(), p.dungeonClass());
		assertFalse(p.dead());
	}

	@Test
	void anyBracketsBeforeTheNameAreSkipped() {
		PartyMember p = TabListParser.parse(List.of("[312] [ዞ] [MVP++] Steve ☠ (Berserk L)")).members().get(0);
		assertEquals("Steve", p.name());
		assertEquals(Optional.of(DungeonClass.BERSERK), p.dungeonClass());
	}

	@Test
	void emblemBetweenLevelAndNameIsSkipped() {
		// # synthetic: SkyBlock level emblems can sit after the level bracket; wording unverified.
		PartyMember p = TabListParser.parse(List.of("§8[§9312§8] §6✿ §bSteve §f(§dMage XXXV§f)")).members().get(0);
		assertEquals("Steve", p.name());
		assertEquals(Optional.of(DungeonClass.MAGE), p.dungeonClass());
	}
}
