package dev.dungeonkit.feature.classtags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.deaths.RunStates;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.core.party.SeenTeammates.Teammate;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.WorldLabel;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ClassTagsFeatureTest {
	private static final double NAME = 70 + 1.8 + WorldLabel.NAME_GAP;

	private final Config config = new Config();
	private final ClassTagsFeature tags = new ClassTagsFeature(config, () -> "Alex");

	private static PartyMember member(String name, DungeonClass c) {
		return new PartyMember(name, Optional.of(c), OptionalInt.of(30), false);
	}

	private static Teammate standing(int id, DungeonClass c, double x) {
		return new Teammate(id, c, x, 70, 0, 1.8, x, 70, 0);
	}

	private void phase(RunPhase phase) {
		tags.onState(RunStates.state(7, phase, 100, member("Steve", DungeonClass.MAGE), member("Alex", DungeonClass.HEALER)));
	}

	private OptionValues options() {
		return config.feature("class_tags").orElseThrow().options();
	}

	@Test
	void livingTeammatesOfTheTabListAreTagged() {
		tags.onState(RunStates.state(7, RunPhase.BOSS, 100,
				TabListParser.parse(Samples.lines("tab_f7_clearing.txt")).members().toArray(PartyMember[]::new)));
		assertEquals(DungeonClass.MAGE, tags.classOf("Steve"));
		assertEquals(DungeonClass.BERSERK, tags.classOf("Notch"));
		assertEquals(DungeonClass.TANK, tags.classOf("Dinnerbone"));
		assertNull(tags.classOf("Alex"), "yourself");
		assertNull(tags.classOf("jeb_"), "dead");
		assertNull(tags.classOf("Mort"), "not in the party");
	}

	@Test
	void aDeathTakesTheTagAndAReviveBringsItBack() {
		phase(RunPhase.BOSS);
		assertTrue(tags.active());
		tags.onState(RunStates.state(7, RunPhase.BOSS, 110, RunStates.dead("Steve")));
		assertNull(tags.classOf("Steve"));
		assertFalse(tags.active(), "nobody left to tag");
		// Dead, but the tab list still has the class.
		tags.onState(RunStates.state(7, RunPhase.BOSS, 111,
				new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(30), true)));
		assertNull(tags.classOf("Steve"));
		phase(RunPhase.BOSS);
		assertEquals(DungeonClass.MAGE, tags.classOf("Steve"));
	}

	@Test
	void noTagWithoutAKnownClass() {
		tags.onState(RunStates.state(7, RunPhase.BOSS, 100, RunStates.unreadable("Steve")));
		assertNull(tags.classOf("Steve"));
		assertFalse(tags.active());
	}

	@Test
	void onlyInTheBossFightUnlessAlways() {
		for (RunPhase p : List.of(RunPhase.LOBBY, RunPhase.CLEARING, RunPhase.BOSS, RunPhase.END)) {
			phase(p);
			tags.onTeammates(List.of(standing(1, DungeonClass.MAGE, 0)), false);
			options().set("show", "boss_only");
			assertEquals(p == RunPhase.BOSS, tags.active(), p.toString());
			assertEquals(p == RunPhase.BOSS ? 1 : 0, tags.labels().size(), p.toString());
			options().set("show", "always");
			assertTrue(tags.active(), p.toString());
			assertEquals(1, tags.labels().size(), p.toString());
		}
		tags.onState(DungeonState.OUTSIDE);
		assertFalse(tags.active(), "outside");
		assertEquals(List.of(), tags.labels());
	}

	@Test
	void offMeansOff() {
		phase(RunPhase.BOSS);
		tags.onTeammates(List.of(standing(1, DungeonClass.MAGE, 0)), false);
		assertEquals(1, tags.labels().size(), "on by default");
		config.feature("class_tags").orElseThrow().setEnabled(false);
		assertFalse(tags.active());
		assertEquals(List.of(), tags.labels());
	}

	@Test
	void letterOrWordInTheClassColour() {
		phase(RunPhase.BOSS);
		tags.onTeammates(List.of(standing(1, DungeonClass.HEALER, 1), standing(2, DungeonClass.MAGE, 2), standing(3, DungeonClass.BERSERK, 3),
				standing(4, DungeonClass.ARCHER, 4), standing(5, DungeonClass.TANK, 5)), false);
		assertEquals(List.of(new WorldLabel("H", 1, NAME, 0, Theme.CLASS_HEALER), new WorldLabel("M", 2, NAME, 0, Theme.CLASS_MAGE),
				new WorldLabel("B", 3, NAME, 0, Theme.CLASS_BERSERK), new WorldLabel("A", 4, NAME, 0, Theme.CLASS_ARCHER),
				new WorldLabel("T", 5, NAME, 0, Theme.CLASS_TANK)), tags.labels());
		options().set("full_name", true);
		assertEquals(List.of("Healer", "Mage", "Berserk", "Archer", "Tank"), tags.labels().stream().map(WorldLabel::text).toList());
	}

	@Test
	void aScoreUnderTheNamesMovesTheTagsUp() {
		phase(RunPhase.BOSS);
		List<Teammate> seen = List.of(standing(1, DungeonClass.MAGE, 0));
		tags.onTeammates(seen, false);
		assertEquals(NAME, tags.labels().getFirst().y(), 1e-9);
		tags.onTeammates(seen, true);
		assertEquals(NAME + WorldLabel.SCORE_LINE, tags.labels().getFirst().y(), 1e-9);
	}

	@Test
	void theSameListWhileNothingChanges() {
		phase(RunPhase.BOSS);
		List<Teammate> seen = List.of(standing(1, DungeonClass.MAGE, 0));
		tags.onTeammates(seen, false);
		List<WorldLabel> first = tags.labels();
		assertSame(first, tags.labels());
		tags.onTeammates(seen, false);
		phase(RunPhase.BOSS);
		assertSame(first, tags.labels(), "the next tick and state say the same");
		tags.onTeammates(List.of(standing(1, DungeonClass.MAGE, 1)), false);
		assertNotSame(first, tags.labels());
	}

	@Test
	void aTagGlidesWithItsTeammate() {
		phase(RunPhase.BOSS);
		tags.onTeammates(List.of(new Teammate(1, DungeonClass.MAGE, 5, 71, 3, 1.8, 4.5, 70, 3.25)), false);
		WorldLabel l = tags.labels().getFirst();
		assertEquals(5, l.x());
		assertEquals(0.5, l.dx());
		assertEquals(1, l.dy());
		assertEquals(-0.25, l.dz());
	}
}
