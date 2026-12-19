package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.Samples;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class CaptureChatTest {
	static boolean spokenBy(String raw, Predicate<String> isPlayer) {
		return CaptureChat.speakers(raw).stream().anyMatch(isPlayer);
	}

	static boolean unsure(String raw) {
		return !CaptureChat.speakers(raw).stream().allMatch(CaptureChat::isLabel);
	}

	@Test
	void everyGameLineOfTheFixturesIsKept() {
		for (String file : List.of("chat_run.txt", "chat_f7_crystals.txt", "chat_f7_terminals.txt", "chat_weirdos.txt", "chat_second_life.txt", "chat_party.txt")) {
			for (String line : Samples.lines(file)) assertTrue(CaptureChat.keep(line), line);
		}
	}

	@Test
	void blankAndSpeechlessLinesAreKept() {
		for (String line : List.of("", " ", "§a§l▬▬▬▬▬▬", "Team Score: 301 (S+)", "Deaths: 3",
				"§b[MVP§c+§b] Steve§e has obtained §8Wither Key§e!", "Party Finder > Steve joined the dungeon group! (Mage Level 35)",
				"[STATUE] Oruo the Omniscient: I am Oruo", "From now on: be careful")) {
			assertTrue(CaptureChat.keep(line), line);
		}
	}

	@Test
	void privateAndChannelChatIsLeftOut() {
		for (String line : List.of("§dFrom §b[MVP§c+§b] Alex§7: §7hi", "To Alex: hi", "From [VIP] Alex: Boop!",
				"§2Guild > §b[MVP+] Alex §e[Mod]§f: gg", "Guild > Alex joined.", "§3Officer > §aAlex§f: psst", "Friend > Alex left.",
				"§bCo-op > §fAlex: sell it", "G > Alex: hi", "O > Alex: hi")) {
			assertFalse(CaptureChat.keep(line), line);
		}
	}

	@Test
	void partyChatIsKeptOnlyWhenTheParserReadsIt() {
		assertTrue(CaptureChat.keep("§9Party §8> §b[MVP§c+§b] Steve§f: Mimic Killed!"));
		assertFalse(CaptureChat.keep("§9Party §8> §b[MVP§c+§b] Steve§f: my address is"));
		assertFalse(CaptureChat.keep("P > Steve: hello"));
	}

	@Test
	void publicChatWithARankOrLevelIsLeftOut() {
		for (String line : List.of("§b[MVP§c+§b] Alex§f: hi", "[VIP] Alex: hi", "[MVP++] Alex: hi", "[YOUTUBE] Alex: hi",
				"§8[§b312§8] §7Alex§7: hi", "[312] ✿ [MVP+] Alex ♲: hi")) {
			assertFalse(CaptureChat.keep(line), line);
		}
	}

	@Test
	void oneMessageWithAPrivateLineIsLeftOutWhole() {
		assertFalse(CaptureChat.keep("-----\nGuild > Alex: hi\n-----"));
	}

	/** Without rank and level only the name tells chat from a game line such as "Deaths: 3". */
	@Test
	void unrankedChatIsRecognisedByAKnownName() {
		Set<String> players = Set.of("Alex", "Storm", "Mort");
		assertTrue(spokenBy("§7Alex§7: hi", players::contains));
		assertTrue(spokenBy("[GHOST] Alex: hi", players::contains));
		assertTrue(spokenBy("text\nAlex: hi", players::contains));
		assertFalse(spokenBy("Deaths: 3", players::contains));
		assertFalse(spokenBy("[BOSS] Storm: Pathetic Maxor", players::contains), "a player called Storm");
		assertFalse(spokenBy("[NPC] Mort: Here", players::contains));
		assertFalse(spokenBy("Party > Alex: Mimic Killed!", players::contains), "keep() decided already");
	}

	@Test
	void namesComeFromRanksEventsAndThePartyFinder() {
		List<String> names = new ArrayList<>();
		for (String line : List.of("§b[MVP§c+§b] Steve§e has invited §a[VIP] Alex", "§6Notch §ehas obtained §8Wither Key§e!",
				" ☠ jeb_ was killed by Wither Skeleton and became a ghost.", "☠ You died and became a ghost.",
				"Party Finder > Dinner joined the dungeon group! (Mage Level 35)", "Bob picked up an Energy Crystal!",
				"Eve placed an Energy Crystal!", "Abe completed a device! (2/7)", "Party > Zoe: mimic dead", "[BOSS] Storm: hi", "[NPC] Mort: hi",
				"You picked up an Energy Crystal!")) {
			CaptureChat.names(line, names::add);
		}
		assertEquals(List.of("Steve", "Alex", "Notch", "jeb_", "Dinner", "Bob", "Eve", "Abe", "Zoe"),
				names.stream().distinct().toList());
	}

	/** Channels are left out by how the line starts, however the name after it is decorated. */
	@Test
	void decoratedNamesDoNotLetChatThrough() {
		assertFalse(CaptureChat.keep("Party > ✿ [MVP+] Alex ♲: my address is"));
		assertFalse(CaptureChat.keep("From ✿ [MVP+] Alex ♲: hi"));
		assertFalse(CaptureChat.keep("To [MVP+] Alex [GUILD]: hi"));
	}

	/** Regression: anything unexpected between the name and the colon let these through. */
	@Test
	void aRankOrLevelInFrontIsEnoughToLeaveChatOut() {
		for (String line : List.of("[MVP+] Alex the Great: hi", "[312] Alex the Great: hi", "[312] ✿ ♲ Alex: hi",
				"✿ ♲ [VIP] Alex: hi", "[VIP] Alex ⚔ [GUILD] x: hi")) {
			assertFalse(CaptureChat.keep(line), line);
		}
		assertTrue(CaptureChat.keep("[MVP+] Alex has obtained Wither Key!"));
	}

	@Test
	void oneUnknownWordAndAColonMayBeChat() {
		for (String line : List.of("§7Zed§7: hi", "✿ ♲ Zed: hi", "[GHOST] Zed: hi", "Zed:", "text\nZed: hi")) {
			assertTrue(unsure(line), line);
		}
		for (String line : List.of("Deaths: 3", "Team Score: 301 (S+)", "[NPC] Mort: Here", "[BOSS] Storm: x", "Zed joined",
				"[STATUE] Oruo: I am Oruo", "[CROWD] Fan: boo", "[SKULL] Wither: x", "Party > Zed: Mimic Killed!", "From now on: be careful", "")) {
			assertFalse(unsure(line), line);
		}
		for (String file : List.of("chat_run.txt", "chat_f7_crystals.txt", "chat_f7_terminals.txt", "chat_weirdos.txt", "chat_second_life.txt", "chat_party.txt")) {
			for (String line : Samples.lines(file)) assertFalse(unsure(line), line);
		}
	}

	/** Party and friend messages name people without a rank who may be in no list, being offline or elsewhere. Wording from memory. */
	@Test
	void namesComeFromPartyMessages() {
		List<String> names = new ArrayList<>();
		for (String line : List.of("Ann joined the party.", "Ben has left the party.", "Cat has been removed from the party.",
				"Dan has disconnected, they have 5 minutes to rejoin before they are removed from the party.",
				"Eli has invited you to join their party!", "You have joined Fay's party!",
				"The party was transferred to Gus because Hal left", "Party Leader: Ida ●", "Party Members: [VIP] Jim ● Kai ● ",
				"You'll be partying with: Lea, [MVP+] Max, Ned", "Friend request from Oli", "Pam has sent you a trade request.",
				"Qui was removed from the party because they disconnected.", "Ray has rejoined.", "Sam has promoted [VIP] Tom to Party Moderator",
				"Uma has disbanded the party!", "Party Moderators: Vic ● ", "The party was disbanded", "You have left the party.", "Party Members (5)")) {
			CaptureChat.names(line, names::add);
		}
		assertEquals(List.of("Ann", "Ben", "Cat", "Dan", "Eli", "Fay", "Gus", "Hal", "Ida", "Jim", "Kai", "Lea", "Max", "Ned",
				"Oli", "Pam", "Qui", "Ray", "Sam", "Tom", "Uma", "Vic"), names.stream().distinct().sorted().toList());
	}

	/** The other party messages of NoammAddons {@code PartyUtils.kt}: all of these let a name through before. */
	@Test
	void everyNamedPartyMessageGivesItsNamesAway() {
		List<String> names = new ArrayList<>();
		for (String line : List.of("Kicked [VIP] Ann, Ben because they were offline.", "Cat invited Dan to the party! They have 60 seconds to accept.",
				"The party invite to Eli has expired", "The party leader, Fay has disconnected, they have 5 minutes to rejoin before the party is disbanded.",
				"The party leader Gus has rejoined.", "Party Leader, Hal, summoned you to their server.",
				"You have been kicked from the party by Ida", "Jim has demoted Kai to Party Member", "Lea has promoted Max to Party Leader")) {
			CaptureChat.names(line, names::add);
		}
		assertEquals(List.of("Ann", "Ben", "Cat", "Dan", "Eli", "Fay", "Gus", "Hal", "Ida", "Jim", "Kai", "Lea", "Max"),
				names.stream().distinct().sorted().toList());
	}
}
