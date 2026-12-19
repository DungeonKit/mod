package dev.dungeonkit.core.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.party.PartyLineup.Member;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PartyLineupTest {
	private final PartyLineup lineup = new PartyLineup(() -> "Me");

	/** Whether any line of the message changed who is there. */
	private boolean say(String message) {
		boolean changed = false;
		for (PartyLine l : PartyChat.parse(message)) changed |= lineup.onLine(l);
		return changed;
	}

	private boolean group(String name, String cls, int level) {
		return say("Party Finder > " + name + " joined the dungeon group! (" + cls + " Level " + level + ")");
	}

	/** "Alex Healer 38, Notch -, jeb_ Mage 40 off". */
	private String shown() {
		List<String> out = new ArrayList<>();
		for (Member m : lineup.members()) {
			out.add(m.name() + " " + m.dungeonClass().map(c -> c.displayName() + " " + m.level().orElse(-1)).orElse("-")
					+ (m.online() ? "" : " off"));
		}
		return String.join(", ", out);
	}

	private List<DungeonClass> missing() {
		return PartyLineup.missing(lineup.members());
	}

	private static PartyMember tab(String name, DungeonClass cls, int level) {
		return new PartyMember(name, Optional.ofNullable(cls), cls == null ? OptionalInt.empty() : OptionalInt.of(level), cls == null);
	}

	@Test
	void membersStandInTheOrderTheyCame() {
		assertTrue(group("Alex", "Healer", 38));
		assertTrue(group("Notch", "Mage", 45));
		assertTrue(say("jeb_ joined the party."));
		assertEquals("Alex Healer 38, Notch Mage 45, jeb_ -", shown());
		assertEquals(2, PartyLineup.known(lineup.members()));
	}

	@Test
	void whoLeavesIsGoneAndMayComeBackAsAnotherClass() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		assertTrue(say("Alex has left the party."));
		assertEquals("Notch Mage 45", shown());
		assertFalse(say("Alex has left the party."), "not there any more");
		group("Alex", "Tank", 20);
		assertEquals("Notch Mage 45, Alex Tank 20", shown());
	}

	/** The server may say it twice, and an invited player who was here before still has their class. */
	@Test
	void aLineWithoutAClassKeepsTheOneSeen() {
		group("Alex", "Healer", 38);
		assertFalse(say("[VIP] alex joined the party."));
		assertEquals("Alex Healer 38", shown());
		say("Alex has left the party.");
		say("Alex joined the party.");
		assertEquals("Alex Healer 38", shown());
	}

	@Test
	void offlineMembersKeepTheirPlace() {
		group("Alex", "Healer", 38);
		int v = lineup.version();
		assertFalse(say("Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party."));
		assertEquals("Alex Healer 38 off", shown());
		assertNotEquals(v, lineup.version());
		say("Alex has rejoined.");
		assertEquals("Alex Healer 38", shown());
		say("Alex was removed from the party because they disconnected.");
		assertEquals("", shown());
	}

	@Test
	void aPartyThatIsGoneIsForgotten() {
		for (String end : List.of("Alex has disbanded the party!", "You left the party.", "You have been kicked from the party by Alex",
				"Me has been removed from the party.", "me has left the party.")) {
			group("Alex", "Healer", 38);
			assertTrue(say(end), end);
			say("Alex joined the party.");
			assertEquals("Alex -", shown(), "a new party, perhaps as another class: " + end);
			say("You left the party.");
		}
	}

	@Test
	void theOwnLineStartsAnotherParty() {
		group("Alex", "Healer", 38);
		group("Me", "Mage", 42);
		assertEquals("Me Mage 42", shown());
		say("You have joined Notch's party!");
		assertEquals("Notch -", shown());
	}

	@Test
	void theOwnLineForAnotherKindOfGroupDoesToo() {
		group("Alex", "Healer", 38);
		say("Party Finder > Me joined the group! (Combat Level 50)");
		assertEquals("", shown());
	}

	/** Who was there before the local player came is named by such a line first. */
	@Test
	void whoGoesOfflineWasThere() {
		say("Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
		assertEquals("Alex - off", shown());
	}

	@Test
	void theOwnClassIsNotShownAsUnknown() {
		say("Party Leader: Me ●");
		assertEquals("", shown());
		group("Me", "Mage", 42);
		assertEquals("Me Mage 42", shown());
	}

	@Test
	void thePartyListSaysExactlyWhoIsThere() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		assertFalse(say("-----\nParty Members (3)\nParty Leader: Me ●\nParty Members: [VIP] Alex ● jeb_ ● \n-----"));
		assertEquals("Alex Healer 38, jeb_ -", shown());
	}

	@Test
	void nothingIsMissingUntilFiveClassesAreKnown() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		group("jeb_", "Mage", 40);
		group("Dinnerbone", "Tank", 36);
		assertEquals(List.of(), missing(), "the local player may be anything");
		lineup.seenInRun(List.of(tab("Me", DungeonClass.MAGE, 42)));
		assertEquals(List.of(DungeonClass.BERSERK, DungeonClass.ARCHER), missing());
		assertEquals(3, PartyLineup.playing(lineup.members(), DungeonClass.MAGE));
		say("jeb_ has left the party.");
		assertEquals(List.of(), missing());
		say("Grumm joined the party.");
		assertEquals(5, lineup.members().size());
		assertEquals(List.of(), missing(), "Grumm's class isn't known");
	}

	/** A dungeon party holds five, the local player included, so somebody must have left unseen. */
	@Test
	void oneTooManyMeansALeaveWasMissed() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		group("jeb_", "Archer", 40);
		group("Dinnerbone", "Tank", 36);
		assertEquals(4, lineup.members().size());
		assertTrue(group("Grumm", "Berserk", 30));
		assertEquals("Grumm Berserk 30", shown());
	}

	@Test
	void fiveWithTheLocalPlayerAreNotTooMany() {
		group("Me", "Mage", 42);
		for (String n : List.of("Alex", "Notch", "jeb_", "Dinnerbone")) group(n, "Tank", 30);
		assertEquals(5, lineup.members().size());
	}

	// A run in between

	@Test
	void theRunTellsEverybodysClass() {
		group("Alex", "Healer", 38);
		say("Notch joined the party.");
		lineup.dungeonEntered();
		lineup.seenInRun(List.of(tab("Me", DungeonClass.MAGE, 42), tab("Alex", DungeonClass.HEALER, 39), tab("Notch", null, 0),
				tab("jeb_", DungeonClass.ARCHER, 40)));
		assertEquals("Alex Healer 39, Notch -, Me Mage 42, jeb_ Archer 40", shown());
	}

	@Test
	void whoLeftDuringTheRunStaysOutAlthoughTheTabNamesThem() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		lineup.dungeonEntered();
		List<PartyMember> tab = List.of(tab("Alex", DungeonClass.HEALER, 38), tab("Notch", DungeonClass.MAGE, 45));
		lineup.seenInRun(tab);
		say("Alex has left the party.");
		lineup.seenInRun(tab);
		assertEquals("Notch Mage 45", shown());
		lineup.dungeonEntered();
		lineup.seenInRun(tab);
		assertEquals("Notch Mage 45, Alex Healer 38", shown(), "there again in the next run");
	}

	@Test
	void whoComesBackDuringTheRunIsReadFromTheTabAgain() {
		group("Alex", "Healer", 38);
		group("Notch", "Mage", 45);
		say("Alex has left the party.");
		say("Alex joined the party.");
		lineup.seenInRun(List.of(tab("Alex", DungeonClass.HEALER, 39)));
		assertEquals("Notch Mage 45, Alex Healer 39", shown());
	}

	@Test
	void whoIsOfflineInARunStaysOffline() {
		group("Alex", "Healer", 38);
		say("Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
		lineup.seenInRun(List.of(tab("Alex", DungeonClass.HEALER, 38)));
		assertEquals("Alex Healer 38 off", shown());
	}

	@Test
	void theTabSettlesWhoIsThereWhenALeaveWasMissed() {
		group("Gone", "Archer", 10);
		for (String n : List.of("Alex", "Notch", "jeb_")) group(n, "Tank", 30);
		List<PartyMember> tab = new ArrayList<>();
		for (String n : List.of("Me", "Alex", "Notch", "jeb_", "Dinnerbone")) tab.add(tab(n, DungeonClass.TANK, 30));
		lineup.seenInRun(tab);
		assertEquals(List.of("Me", "Alex", "Notch", "jeb_", "Dinnerbone"), lineup.members().stream().map(Member::name).toList());
	}

	@Test
	void aRunWithoutAPartyMakesNone() {
		lineup.seenInRun(List.of(tab("Alex", DungeonClass.HEALER, 38)));
		assertEquals("", shown());
	}

	@Test
	void theVersionStaysWhileNothingChanges() {
		group("Alex", "Healer", 38);
		int v = lineup.version();
		group("Alex", "Healer", 38);
		lineup.seenInRun(List.of(tab("Alex", DungeonClass.HEALER, 38)));
		assertEquals(v, lineup.version());
	}
}
