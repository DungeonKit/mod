package dev.dungeonkit.core.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PartyRosterTest {
	private static PartyMember alive(String name, DungeonClass c, int level) {
		return new PartyMember(name, Optional.of(c), OptionalInt.of(level), false);
	}

	private static PartyMember dead(String name) {
		return new PartyMember(name, Optional.empty(), OptionalInt.empty(), true);
	}

	@Test
	void deadMemberKeepsClassSeenAlive() {
		PartyRoster r = new PartyRoster();
		r.update(List.of(alive("Steve", DungeonClass.MAGE, 42), alive("jeb_", DungeonClass.ARCHER, 40)));
		List<PartyMember> out = r.update(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_")));
		assertEquals(new PartyMember("jeb_", Optional.of(DungeonClass.ARCHER), OptionalInt.of(40), true), out.get(1));
		assertEquals(1, PartyRoster.alive(out));
	}

	@Test
	void deadWithoutHistoryStaysUnknown() {
		PartyRoster r = new PartyRoster();
		List<PartyMember> out = r.update(List.of(dead("jeb_")));
		assertTrue(out.get(0).dungeonClass().isEmpty());
		assertTrue(out.get(0).dead());
	}

	@Test
	void revivedMemberShowsTabValuesAgain() {
		PartyRoster r = new PartyRoster();
		r.update(List.of(alive("jeb_", DungeonClass.ARCHER, 40)));
		r.update(List.of(dead("jeb_")));
		List<PartyMember> out = r.update(List.of(alive("jeb_", DungeonClass.ARCHER, 41)));
		assertEquals(alive("jeb_", DungeonClass.ARCHER, 41), out.get(0));
	}

	@Test
	void resetForgetsClasses() {
		PartyRoster r = new PartyRoster();
		r.update(List.of(alive("jeb_", DungeonClass.ARCHER, 40)));
		r.reset();
		assertTrue(r.party().isEmpty());
		assertTrue(r.update(List.of(dead("jeb_"))).get(0).dungeonClass().isEmpty());
	}

	@Test
	void unchangedPartyReturnsSameInstance() {
		PartyRoster r = new PartyRoster();
		List<PartyMember> first = r.update(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_")));
		// An equal list from a new tab poll (different instance) doesn't rebuild.
		List<PartyMember> again = r.update(new ArrayList<>(List.of(alive("Steve", DungeonClass.MAGE, 42), dead("jeb_"))));
		assertSame(first, again);
		assertSame(first, r.party());
	}

	@Test
	void inputMutationAfterUpdateDoesNotLeak() {
		PartyRoster r = new PartyRoster();
		List<PartyMember> in = new ArrayList<>(List.of(alive("Steve", DungeonClass.MAGE, 42)));
		List<PartyMember> out = r.update(in);
		in.add(dead("jeb_"));
		assertEquals(1, r.party().size());
		// The mutated list is a real change now.
		assertEquals(2, r.update(in).size());
		assertEquals(1, out.size());
	}

	@Test
	void sampleTabDeadMemberWithoutHistory() {
		// # synthetic fixture: jeb_ is already dead when first seen.
		List<PartyMember> out = new PartyRoster()
				.update(TabListParser.parse(Samples.lines("tab_f7_clearing.txt")).members());
		assertEquals(5, out.size());
		assertEquals(4, PartyRoster.alive(out));
		assertTrue(out.get(3).dead());
		assertTrue(out.get(3).dungeonClass().isEmpty());
	}
}
