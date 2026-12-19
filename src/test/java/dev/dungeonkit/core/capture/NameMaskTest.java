package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class NameMaskTest {
	final NameMask mask = new NameMask();

	@Test
	void numbersFollowTheOrderNamesWereSeenIn() {
		mask.add("Steve");
		mask.add("Alex");
		mask.add("Steve");
		assertEquals("Player2 hit Player1", mask.apply("Alex hit Steve"));
	}

	@Test
	void onlyWholeWordsAreReplaced() {
		mask.add("Al");
		assertEquals("Alex Pal Al_ Player1's Player1!", mask.apply("Alex Pal Al_ Al's Al!"));
	}

	/** "§bSteve": the colour code's letter is not part of the word. */
	@Test
	void namesTouchingOrSplitByColourCodesAreFound() {
		mask.add("Steve");
		assertEquals("§bPlayer1§f: x", mask.apply("§bSteve§f: x"));
		assertEquals("§r§6Player1 ok", mask.apply("§r§6Ste§r§6ve ok"));
		assertEquals("§6Player1\uD83C\uDF82 ok", mask.apply("§6Ste\uD83C\uDF82§6ve\uD83C\uDF82 ok"));
	}

	@Test
	void aNameInsideAnotherNameKeepsItsOwnNumber() {
		mask.add("Steve");
		mask.add("Steve_2");
		assertEquals("Player2 Player1", mask.apply("Steve_2 Steve"));
		assertEquals("Player2", mask.apply("Steve§b_2"), "the longer name first");
	}

	/** A player may really be called Player2. */
	@Test
	void replacementsAreNotReplacedAgain() {
		mask.add("Player2");
		mask.add("Alex");
		assertEquals("Player1 Player2", mask.apply("Player2 Alex"));
	}

	@Test
	void sidebarNamesCutShortGetTheFullNamesNumber() {
		mask.add("Steve");
		mask.addSidebarLine("§e[M] §bLongPlay §a20,481§c❤");
		mask.add("LongPlayerName");
		mask.addSidebarLine("§e[H] §bStranger §a1§c❤");
		mask.addSidebarLine("Cleared: 45%");
		assertEquals("[M] Player2 20", mask.apply("[M] LongPlay 20"));
		assertEquals("Player2 and Player3", mask.apply("LongPlayerName and Stranger"));
		assertEquals("Cleared: 45%", mask.apply("Cleared: 45%"));
	}

	@Test
	void noNamesChangeNothing() {
		assertEquals("Steve", mask.apply("Steve"));
		mask.add("");
		mask.add("You");
		assertEquals("You died", mask.apply("You died"));
		assertFalse(mask.knows("You"));
	}

	/** Hypixel's fake tab rows ("!A-a") and NPCs (UUID version 2) are in the same list as the players. */
	@Test
	void onlyRealPlayersCount() {
		assertTrue(NameMask.isPlayer("Steve", 4));
		assertTrue(NameMask.isPlayer("Nicked_1", 1));
		assertFalse(NameMask.isPlayer("!A-a", 4));
		assertFalse(NameMask.isPlayer("Mort", 2));
		assertFalse(NameMask.isPlayer("", 4));
	}

	/** SkyBlock prints the reader's profile id on joining (from memory), which finds the player like a name does. */
	@Test
	void idsAreBlankedWithOrWithoutNames() {
		String id = "1A2b3c4d-0000-4abc-8def-0123456789ab", blank = "00000000-0000-0000-0000-000000000000";
		assertEquals("§8Profile ID: " + blank, mask.apply("§8Profile ID: " + id));
		mask.add("Steve");
		assertEquals("Player1 " + blank + "!", mask.apply("Steve " + id + "!"));
		assertEquals("id " + "0".repeat(32), mask.apply("id " + id.replace("-", "")));
		for (String longer : List.of("f" + "0a".repeat(16), "0a".repeat(16) + "f")) {
			assertEquals(longer, mask.apply(longer), "not an id");
		}
		assertEquals("12345678-1234", mask.apply("12345678-1234"));
	}

	@Test
	void sidebarNamesAreFoundBesideTheNewerHeart() {
		mask.addSidebarLine("§e[M] §bStranger §a20,481§c\uE010");
		assertEquals("[M] Player1 20,481\uE010", mask.apply("[M] Stranger 20,481\uE010"));
	}
}
