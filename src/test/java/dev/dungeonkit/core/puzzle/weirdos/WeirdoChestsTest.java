package dev.dungeonkit.core.puzzle.weirdos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.NamedEntity;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.Spot;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * # synthetic layout: three NPCs in a row along x (two blocks apart), each with a chest one block in front (+z), name
 * tags floating two blocks over the villager. Real room geometry is unverified.
 */
class WeirdoChestsTest {
	private static final Spot BAXTER_CHEST = new Spot(10, 64, 21);
	private static final Spot HOPE_CHEST = new Spot(12, 64, 21);
	private static final Spot ARDIS_CHEST = new Spot(14, 64, 21);
	private static final List<NamedEntity> ROOM = List.of(new NamedEntity("§cBaxter", 10, 66, 20),
			new NamedEntity("§cHope", 12, 66, 20), new NamedEntity("§cArdis", 14, 66, 20),
			new NamedEntity("§e§lCLICK", 12, 65, 20), new NamedEntity("Steve", 11, 64, 18));

	private static WeirdoChests.ChestTest chests(Spot... at) {
		Set<Spot> set = Set.of(at);
		return (x, y, z) -> set.contains(new Spot(x, y, z));
	}

	private static final WeirdoChests.ChestTest ROOM_CHESTS = chests(BAXTER_CHEST, HOPE_CHEST, ARDIS_CHEST);

	@Test
	void findsTheChestInFrontOfTheNamedNpc() {
		assertEquals(Optional.of(HOPE_CHEST), WeirdoChests.find("Hope", ROOM, ROOM_CHESTS));
		assertEquals(Optional.of(ARDIS_CHEST), WeirdoChests.find("Ardis", ROOM, ROOM_CHESTS));
	}

	@Test
	void noNpcWithThatNameMeansNoChest() {
		assertEquals(Optional.empty(), WeirdoChests.find("Rose", ROOM, ROOM_CHESTS));
		assertEquals(Optional.empty(), WeirdoChests.find("", ROOM, ROOM_CHESTS));
		assertEquals(Optional.empty(), WeirdoChests.find(null, ROOM, ROOM_CHESTS));
		assertEquals(Optional.empty(), WeirdoChests.find("Hope", List.of(), ROOM_CHESTS));
	}

	@Test
	void npcWithoutAChestNextToItMeansNoChest() {
		assertEquals(Optional.empty(), WeirdoChests.find("Hope", ROOM, chests(BAXTER_CHEST, ARDIS_CHEST)));
		// Two blocks away is out of reach.
		assertEquals(Optional.empty(), WeirdoChests.find("Hope", ROOM, chests(new Spot(12, 64, 22))));
		// Too far below the name tag.
		assertEquals(Optional.empty(), WeirdoChests.find("Hope", ROOM, chests(new Spot(12, 62, 21))));
	}

	@Test
	void chestStraightUnderTheNpcDoesNotCount() {
		assertEquals(Optional.empty(), WeirdoChests.find("Hope", ROOM, chests(new Spot(12, 64, 20))));
	}

	@Test
	void twoEquallyCloseChestsAreAmbiguous() {
		assertEquals(Optional.empty(),
				WeirdoChests.find("Hope", ROOM, chests(HOPE_CHEST, new Spot(12, 64, 19))), "front and back");
		assertEquals(Optional.empty(),
				WeirdoChests.find("Hope", ROOM, chests(HOPE_CHEST, new Spot(12, 65, 21))), "stacked");
	}

	@Test
	void nameMatchIsExactAfterStrippingFormatting() {
		List<NamedEntity> odd = List.of(new NamedEntity("§c§lHope ", 12, 66, 20), new NamedEntity("Hopeful", 10, 66, 20),
				new NamedEntity("hope", 14, 66, 20));
		assertEquals(Optional.of(HOPE_CHEST), WeirdoChests.find("Hope", odd, ROOM_CHESTS));
	}

	@Test
	void nameTagAndVillagerAgreeOnOneChest() {
		List<NamedEntity> both = List.of(new NamedEntity("Hope", 12, 66, 20), new NamedEntity("Hope", 12, 64, 20));
		assertEquals(Optional.of(HOPE_CHEST), WeirdoChests.find("Hope", both, ROOM_CHESTS));
	}

	@Test
	void scanFindsWantedChestsAndWaitsBetweenScans() {
		WeirdoChests c = new WeirdoChests();
		List<String> wanted = List.of("Hope");
		assertTrue(c.due(0, wanted), "first scan is immediate");
		c.scan(0, "Hope", wanted, List.of(), ROOM_CHESTS); // NPC not loaded yet
		assertFalse(c.due(5, wanted));
		assertTrue(c.due(WeirdoChests.RESCAN_TICKS, wanted));
		int v = c.version();
		c.scan(WeirdoChests.RESCAN_TICKS, "Hope", wanted, ROOM, ROOM_CHESTS);
		assertEquals(Optional.of(HOPE_CHEST), c.spot("Hope"));
		assertTrue(c.version() > v);
		assertFalse(c.due(1_000, wanted), "found: no more scans");
		assertTrue(c.due(1_000, List.of("Hope", "Baxter")), "a newly wanted NPC re-opens scanning");
	}

	@Test
	void wrongNpcsGetTheirChestsButNeverTheAnswers() {
		WeirdoChests c = new WeirdoChests();
		// Hope's tag is the only one in reach of Hope's chest, but Baxter's tag sits close enough to claim it too.
		List<NamedEntity> crowded = List.of(new NamedEntity("Hope", 12, 66, 20), new NamedEntity("Baxter", 11, 66, 21));
		c.scan(0, null, List.of("Baxter"), crowded, chests(HOPE_CHEST));
		assertEquals(Optional.of(HOPE_CHEST), c.spot("Baxter"), "before the answer, Baxter's guess stands");
		c.scan(20, "Hope", List.of("Hope", "Baxter"), crowded, chests(HOPE_CHEST));
		assertEquals(Optional.of(HOPE_CHEST), c.spot("Hope"));
		assertEquals(Optional.empty(), c.spot("Baxter"), "the right chest is never also marked wrong");
	}

	@Test
	void clearForgetsEverythingAndScansAgainAtOnce() {
		WeirdoChests c = new WeirdoChests();
		c.scan(100, "Hope", List.of("Hope"), ROOM, ROOM_CHESTS);
		int v = c.version();
		c.clear();
		assertEquals(Optional.empty(), c.spot("Hope"));
		assertTrue(c.version() > v);
		assertTrue(c.due(101, List.of("Hope")));
		int v2 = c.version();
		c.clear();
		assertEquals(v2, c.version(), "clearing nothing changes nothing");
	}
}
