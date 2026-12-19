package dev.dungeonkit.core.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.model.DungeonClass;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PartyChatTest {
	private static PartyLine one(String message) {
		List<PartyLine> all = PartyChat.parse(message);
		assertEquals(1, all.size(), message + " " + all);
		return all.getFirst();
	}

	private static PartyLine in(String... names) {
		return new PartyLine.InParty(List.of(names));
	}

	private static PartyLine listed(String... names) {
		return new PartyLine.Listed(List.of(names));
	}

	private static PartyLine left(String... names) {
		return new PartyLine.Left(List.of(names));
	}

	private static PartyLine group(String name, DungeonClass cls, int level) {
		return new PartyLine.JoinedGroup(name, Optional.of(cls), OptionalInt.of(level));
	}

	@Test
	void everyLineOfTheFixtureIsRead() {
		List<PartyLine> all = Samples.lines("chat_party.txt").stream().map(PartyChatTest::one).toList();
		assertEquals(List.of(group("Alex", DungeonClass.HEALER, 38), group("Notch", DungeonClass.MAGE, 45), in("jeb_"),
				new PartyLine.Connection("jeb_", false), new PartyLine.Connection("jeb_", true), left("Notch"), left("jeb_"),
				listed("Steve"), listed("Alex", "Dinnerbone"), left("Steve"), new PartyLine.Gone(), new PartyLine.Gone()), all);
	}

	@Test
	void theOtherWaysToLeave() {
		assertEquals(left("Alex"), one("Alex was removed from your party because they disconnected."));
		assertEquals(left("Alex"), one("[VIP] Alex was removed from the party because they disconnected."));
		assertEquals(left("Alex", "Notch"), one("Kicked [MVP+] Alex, Notch because they were offline."));
		for (String line : List.of("You left the party.", "You are not in a party right now.", "You are not currently in a party.",
				"You are not in a party.", "You have been kicked from the party by [MVP++] Alex")) {
			assertInstanceOf(PartyLine.Gone.class, one(line), line);
		}
	}

	@Test
	void theLeaderMayGoOfflineToo() {
		assertEquals(new PartyLine.Connection("Alex", false),
				one("The party leader, [VIP] Alex has disconnected, they have 5 minutes to rejoin before the party is disbanded."));
		assertEquals(new PartyLine.Connection("Alex", true), one("The party leader Alex has rejoined."));
	}

	@Test
	void joiningSomebodysParty() {
		assertEquals(new PartyLine.Entered("Alex"), one("You have joined [MVP+] Alex's party!"));
		assertEquals(new PartyLine.Entered("James"), one("You have joined James' party!"));
		assertEquals(in("Alex", "Notch"), one("You'll be partying with: [VIP] Alex, Notch"));
	}

	@Test
	void aGroupForSomethingElseHasNoDungeonClass() {
		assertEquals(new PartyLine.JoinedOtherGroup("Alex"), one("Party Finder > Alex joined the group! (Combat Level 50)"));
		assertEquals(new PartyLine.JoinedGroup("Alex", Optional.empty(), OptionalInt.empty()),
				one("Party Finder > Alex joined the dungeon group! (Bard Level 3)"));
	}

	/** Some messages come with a rule above and below, and the list may come in one piece. */
	@Test
	void everyLineOfAMessageCounts() {
		assertEquals(List.of(left("Alex")), PartyChat.parse("§9§m-----\n§7Alex §ehas left the party.\n§9§m-----"));
		assertEquals(List.of(new PartyLine.ListStarts(), listed("Steve"), listed("Alex")),
				PartyChat.parse("-----\nParty Members (2)\n\nParty Leader: Steve ●\nParty Members: Alex ● \n-----"));
	}

	@Test
	void whatPeopleWriteIsNotRead() {
		for (String line : List.of("", "Party > Alex: Notch has left the party.", "[VIP] Alex: You left the party.",
				"Party > [MVP+] Alex: Party Finder > Notch joined the dungeon group! (Mage Level 35)", "Guild > Alex joined.",
				"The party was transferred to Alex by Steve", "Alex has left the party. lol", "Party Leader, Alex, summoned you to their server.",
				"[NPC] Mort: Here, I found this map when I first entered the dungeon.")) {
			assertEquals(List.of(), PartyChat.parse(line), line);
		}
	}
}
