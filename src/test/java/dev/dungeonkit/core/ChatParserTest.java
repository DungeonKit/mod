package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatParser;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ChatParserTest {
	@Test
	void parsesRunSampleInOrder() {
		List<Optional<ChatEvent>> events = Samples.lines("chat_run.txt").stream().map(ChatParser::parse).toList();
		assertEquals(List.of(
				Optional.of(new ChatEvent.RunStarted()),
				Optional.of(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Steve"))),
				Optional.of(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.empty())),
				Optional.of(new ChatEvent.KeyUsable(ChatEvent.KeyType.WITHER)),
				Optional.of(new ChatEvent.BloodOpened()),
				Optional.empty(), // ordinary Watcher dialogue
				Optional.of(new ChatEvent.BloodLastMobs()),
				Optional.of(new ChatEvent.BloodCleared()),
				Optional.of(new ChatEvent.MimicKilled("Steve")),
				Optional.of(new ChatEvent.PlayerDied("jeb_", "Wither Skeleton")),
				Optional.of(new ChatEvent.PlayerDied("You", "Wither Skeleton")),
				Optional.of(new ChatEvent.PlayerDied("You", "died")),
				Optional.of(new ChatEvent.BossDialogue("Maxor", "WELL! WELL! WELL! LOOK WHO'S HERE!")),
				Optional.of(new ChatEvent.BossDialogue("Storm", "Pathetic Maxor, just like expected.")),
				Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty())),
				Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty(), true)),
				Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty())),
				Optional.of(new ChatEvent.RunEnded(OptionalInt.of(301), Optional.of("S+")))), events);
	}

	@Test
	void bloodKeyForms() {
		assertEquals(Optional.of(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.BLOOD, Optional.of("Alex"))),
				ChatParser.parse("[MVP+] Alex has obtained Blood Key!"));
		assertEquals(Optional.of(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.BLOOD, Optional.empty())),
				ChatParser.parse("A Blood Key was picked up!"));
	}

	@Test
	void otherDeathForms() {
		assertEquals(Optional.of(new ChatEvent.PlayerDied("You", "Zombie Commander")),
				ChatParser.parse(" ☠ You were killed by Zombie Commander and became a ghost."));
		assertEquals(Optional.of(new ChatEvent.PlayerDied("Steve", "disconnected from the Dungeon")),
				ChatParser.parse(" ☠ Steve disconnected from the Dungeon and became a ghost."));
	}

	/** The ghost part isn't always there (other dungeon mods have it optional). */
	@Test
	void deathsWithoutTheGhostPart() {
		assertEquals(Optional.of(new ChatEvent.PlayerDied("Steve", "a Zombie")),
				ChatParser.parse(" ☠ Steve was killed by a Zombie."));
		assertEquals(Optional.of(new ChatEvent.PlayerDied("Steve", "fell into the void")),
				ChatParser.parse(" ☠ Steve fell into the void."));
	}

	@Test
	void reconnectingIsNoDeath() {
		assertTrue(ChatParser.parse(" ☠ Steve reconnected.").isEmpty());
		assertTrue(ChatParser.parse(" ☠ Steve reconnected to the Dungeon and became a ghost.").isEmpty());
	}

	@Test
	void keyLineSaysWhichDoor() {
		assertEquals(Optional.of(new ChatEvent.KeyUsable(ChatEvent.KeyType.BLOOD)), ChatParser.parse(
				"RIGHT CLICK on the BLOOD DOOR to open it. This key can only be used to open 1 door!"));
		assertTrue(ChatParser.parse("RIGHT CLICK on a chest to open it. This key can only be used to open 1 door!")
				.isEmpty(), "neither door");
		assertTrue(ChatParser.parse("Steve: RIGHT CLICK on a WITHER door to open it. This key can only be used to open 1 door!")
				.isEmpty(), "player chat");
	}

	@Test
	void floorTitleEndsTheRun() {
		Optional<ChatEvent> end = Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty()));
		for (String title : List.of("The Catacombs - Floor I", "Master Mode The Catacombs - Floor VII",
				"Master Mode Catacombs - Floor VI", "The Catacombs - Entrance")) {
			assertEquals(end, ChatParser.parse("      " + title), title);
		}
		Optional<ChatEvent> won = Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty(), true));
		for (String line : List.of("☠ Defeated Bonzo in 2m 3s", "☠ Defeated Sadan in 1h 02m 03s (NEW RECORD!)")) {
			assertEquals(won, ChatParser.parse("      " + line), line);
		}
		assertTrue(ChatParser.parse("Steve: The Catacombs - Floor VII").isEmpty());
		assertTrue(ChatParser.parse("The Catacombs - Floor VII is open").isEmpty());
	}

	@Test
	void crystalCountIsReadFromTheSubtitle() {
		assertEquals(Optional.of(new ChatEvent.CrystalsActive(1)),
				ChatParser.parseSubtitle("§a1/2 Energy Crystals are now active!"));
		assertTrue(ChatParser.parseSubtitle("The Energy Laser is charging up!").isEmpty());
		assertTrue(ChatParser.parseSubtitle("The BLOOD DOOR has been opened!").isEmpty(), "chat only");
		assertTrue(ChatParser.parseSubtitle(null).isEmpty());
	}

	@Test
	void everyKnownMimicCall() {
		for (String call : List.of("Mimic Slain", "Mimic Obliterated!", "Mimic Exorcised!", "Mimic Destroyed!",
				"Mimic Annhilated!", "Child Destroyed!", "Breefing Killed", "breefing dead")) {
			assertEquals(Optional.of(new ChatEvent.MimicKilled("Alex")), ChatParser.parse("Party > Alex: " + call), call);
		}
	}

	@Test
	void charmingTheMimicCounts() {
		assertEquals(Optional.of(new ChatEvent.MimicKilled("You")),
				ChatParser.parse("CHARM You charmed a Mimic and captured 2 Shards from it."));
		assertEquals(Optional.of(new ChatEvent.MimicKilled("You")),
				ChatParser.parse("CHARM You charmed a Mimic and captured its Shard."));
		assertTrue(ChatParser.parse("CHARM You charmed a Zombie and captured 2 Shards from it.").isEmpty());
	}

	@Test
	void mimicAnnouncementForms() {
		assertEquals(Optional.of(new ChatEvent.MimicKilled("Alex")), ChatParser.parse("Party > Alex: mimic dead"));
		assertEquals(Optional.of(new ChatEvent.MimicKilled("Alex")),
				ChatParser.parse("Party > [VIP] Alex: Mimic Dead!"));
		assertEquals(Optional.of(new ChatEvent.MimicKilled("Alex")),
				ChatParser.parse("Party > [MVP++] Alex: $SKYTILS-DUNGEON-SCORE-MIMIC$"));
	}

	@Test
	void mimicNeedsTheWholeAnnouncement() {
		assertTrue(ChatParser.parse("Party > Alex: is the mimic killed?").isEmpty());
		assertTrue(ChatParser.parse("Party > Alex: Mimic killed by Steve").isEmpty());
		assertTrue(ChatParser.parse("Alex: Mimic killed!").isEmpty(), "public chat is not party chat");
		assertTrue(ChatParser.parse("Guild > Alex: Mimic killed!").isEmpty());
	}

	@Test
	void crystalSampleInOrder() {
		List<Optional<ChatEvent>> events = Samples.lines("chat_f7_crystals.txt").stream().map(ChatParser::parse).toList();
		assertEquals(List.of(
				Optional.of(new ChatEvent.BossDialogue("Maxor", "WELL! WELL! WELL! LOOK WHO'S HERE!")),
				Optional.of(new ChatEvent.CrystalPickedUp("Steve")),
				Optional.of(new ChatEvent.CrystalPickedUp("jeb_")),
				Optional.of(new ChatEvent.CrystalPlaced("Steve")),
				Optional.of(new ChatEvent.CrystalsActive(1)),
				Optional.of(new ChatEvent.CrystalPlaced("jeb_")),
				Optional.of(new ChatEvent.CrystalsActive(2)),
				Optional.of(new ChatEvent.BossDialogue("Storm", "Pathetic Maxor, just like expected."))), events);
	}

	@Test
	void terminalSampleInOrder() {
		List<Optional<ChatEvent>> chat = Samples.lines("chat_f7_terminals.txt").stream().map(ChatParser::parse).toList();
		assertEquals(List.of(
				Optional.of(new ChatEvent.BossDialogue("Goldor", "Who dares trespass into my domain?")),
				Optional.of(new ChatEvent.SectionTask("Steve", ChatEvent.TaskKind.TERMINAL, 1, 7)),
				Optional.of(new ChatEvent.SectionTask("jeb_", ChatEvent.TaskKind.DEVICE, 2, 7)),
				Optional.of(new ChatEvent.SectionTask("Steve", ChatEvent.TaskKind.LEVER, 3, 7)),
				Optional.of(new ChatEvent.GateOpening()),
				Optional.of(new ChatEvent.GateDestroyed()),
				Optional.of(new ChatEvent.CoreOpening())), chat);
		List<Optional<ChatEvent>> subtitles = Samples.lines("chat_f7_terminals.txt").stream().map(ChatParser::parseSubtitle).toList();
		assertEquals(chat.subList(1, 7), subtitles.subList(1, 7), "the same lines as a subtitle");
		assertTrue(subtitles.getFirst().isEmpty(), "nobody speaks in a subtitle");
	}

	@Test
	void terminalLinesInPlayerChatAreIgnored() {
		for (String line : List.of("Party > [MVP+] Steve: Alex activated a terminal! (3/7)", "Steve: activated a terminal! (3/7)",
				"Steve: The gate has been destroyed!", "Steve activated a terminal! (3/7) gg", "Steve activated a terminal!",
				"Party > Steve: The Core entrance is opening!", "two words activated a lever! (1/7)")) {
			assertTrue(ChatParser.parse(line).isEmpty(), line);
			assertTrue(ChatParser.parseSubtitle(line).isEmpty(), line);
		}
	}

	@Test
	void anImpossibleTaskCountIsIgnored() {
		assertTrue(ChatParser.parse("Steve activated a terminal! (8/7)").isEmpty());
		assertTrue(ChatParser.parse("Steve activated a terminal! (0/7)").isEmpty());
		assertTrue(ChatParser.parse("Steve activated a terminal! (7/7)").isPresent());
	}

	@Test
	void crystalLinesTakeAnOptionalRank() {
		assertEquals(Optional.of(new ChatEvent.CrystalPickedUp("Alex")),
				ChatParser.parse("[MVP++] Alex picked up an Energy Crystal!"));
		assertEquals(Optional.of(new ChatEvent.CrystalPlaced("You")), ChatParser.parse("You placed an Energy Crystal!"));
	}

	@Test
	void crystalLinesInPlayerChatAreIgnored() {
		assertTrue(ChatParser.parse("Party > [MVP+] Steve: Alex picked up an Energy Crystal!").isEmpty());
		assertTrue(ChatParser.parse("Party > Steve: placed an Energy Crystal!").isEmpty());
		assertTrue(ChatParser.parse("Steve: 2/2 Energy Crystals are now active!").isEmpty());
		assertTrue(ChatParser.parse("Steve picked up an Energy Crystal! gg").isEmpty());
		assertTrue(ChatParser.parse("3/2 Energy Crystals are now active!").isEmpty(), "there are only two");
	}

	@Test
	void scoreRanks() {
		assertEquals(Optional.of(new ChatEvent.RunEnded(OptionalInt.of(250), Optional.of("A"))),
				ChatParser.parse("Team Score: 250 (A)"));
	}

	@Test
	void ignoresPlayerChatImitations() {
		assertTrue(ChatParser.parse("Party > [MVP+] Steve: The BLOOD DOOR has been opened!").isEmpty());
		assertTrue(ChatParser.parse("Steve: Team Score: 300 (S+)").isEmpty());
		assertTrue(ChatParser.parse("").isEmpty());
		assertTrue(ChatParser.parse(null).isEmpty());
	}

	@Test
	void secondLifeSampleInOrder() {
		List<Optional<ChatEvent>> events = Samples.lines("chat_second_life.txt").stream().map(ChatParser::parse).toList();
		assertEquals(List.of(
				Optional.of(new ChatEvent.LifeSaved(SecondLife.BONZO_MASK)),
				Optional.of(new ChatEvent.LifeSaved(SecondLife.BONZO_MASK)),
				Optional.of(new ChatEvent.LifeSaved(SecondLife.SPIRIT_MASK)),
				Optional.of(new ChatEvent.LifeSaved(SecondLife.PHOENIX_PET))), events);
	}

	@Test
	void secondLifeLinesAPlayerTypedAreIgnored() {
		for (String line : List.of("Party > [MVP+] Steve: Your Bonzo's Mask saved your life!",
				"Party > Steve: Second Wind Activated! Your Spirit Mask saved your life!",
				"Steve: Your Phoenix Pet saved you from certain death!", "From Steve: Your Bonzo's Mask saved your life!",
				"Your friend Steve: Your Bonzo's Mask saved your life!", "Your Bonzo's Mask saved your life! gg",
				"Your Spirit Mask saved your life!", "Popped Bonzo Mask!")) {
			assertTrue(ChatParser.parse(line).isEmpty(), line);
		}
	}
}
