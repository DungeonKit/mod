package dev.dungeonkit.core.kit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class KitTest {
	private final Kit.Tally tally = new Kit.Tally();

	private Kit kit() {
		return tally.take().orElseThrow();
	}

	@Test
	void aStackCountsWithItsSize() {
		tally.add("SPIRIT_LEAP", "§9Spirit Leap", 3);
		Kit k = kit();
		assertEquals(3, k.count(KitItem.LEAPS));
		assertTrue(k.isShort(KitItem.LEAPS, 4));
		assertFalse(k.isShort(KitItem.LEAPS, 3), "exactly enough");
		assertFalse(k.endless(KitItem.LEAPS));
	}

	@Test
	void aStackSplitOverSlotsIsAddedUp() {
		tally.add("SUPERBOOM_TNT", "§9Superboom TNT", 5);
		tally.add("ASPECT_OF_THE_VOID", "§5Aspect of the Void", 1);
		tally.add("SUPERBOOM_TNT", "§9Superboom TNT", 3);
		assertEquals(8, kit().count(KitItem.SUPERBOOM));
		assertFalse(kitOf("SUPERBOOM_TNT", 8).isShort(KitItem.SUPERBOOM, 8));
	}

	private static Kit kitOf(String id, int count) {
		Kit.Tally t = new Kit.Tally();
		t.add(id, "", count);
		return t.take().orElseThrow();
	}

	@Test
	void noneAtAllIsShort() {
		tally.add("SKYBLOCK_MENU", "§aSkyBlock Menu", 1);
		assertEquals(0, kit().count(KitItem.LEAPS));
		assertTrue(kitOf("SKYBLOCK_MENU", 1).isShort(KitItem.LEAPS, 1));
	}

	@Test
	void whatNeverRunsOutIsNeverShort() {
		assertTrue(kitOf("INFINITE_SPIRIT_LEAP", 1).endless(KitItem.LEAPS));
		assertFalse(kitOf("INFINITE_SPIRIT_LEAP", 1).isShort(KitItem.LEAPS, 16));
		assertFalse(kitOf("INFINITE_SUPERBOOM_TNT", 1).isShort(KitItem.SUPERBOOM, 64));
		tally.add("INFINITE_SPIRIT_LEAP", "Infinileap", 1);
		tally.add("SPIRIT_LEAP", "Spirit Leap", 2);
		assertTrue(kit().endless(KitItem.LEAPS), "a few beside it change nothing");
	}

	@Test
	void aMinimumOfZeroAsksForNothing() {
		assertFalse(kitOf("SKYBLOCK_MENU", 1).isShort(KitItem.LEAPS, 0));
	}

	/** While the server is still sending the inventory, every slot is empty; in SkyBlock the menu item is always there. */
	@Test
	void anEmptyInventoryIsUnknownNotShort() {
		assertEquals(Optional.empty(), tally.take());
	}

	@Test
	void theIdDecidesWhenThereIsOne() {
		tally.add("SPIRIT_LEAP", "§6Renamed", 1);
		tally.add("SOMETHING_ELSE", "§9Spirit Leap", 5);
		assertEquals(1, kit().count(KitItem.LEAPS));
	}

	@Test
	void withoutAnIdTheWholeNameDecides() {
		tally.add("", "§9Spirit Leap", 2);
		tally.add(null, "Superboom TNT", 4);
		tally.add("", "Spirit Leap Skin", 1);
		Kit k = kit();
		assertEquals(2, k.count(KitItem.LEAPS));
		assertEquals(4, k.count(KitItem.SUPERBOOM));
		tally.add("", "§5Infinileap", 1);
		assertTrue(kit().endless(KitItem.LEAPS));
	}

	@Test
	void takingItStartsTheNextCount() {
		tally.add("SPIRIT_LEAP", "", 2);
		Kit first = kit();
		tally.add("SPIRIT_LEAP", "", 2);
		assertEquals(first, kit());
		tally.add("SPIRIT_LEAP", "", 3);
		assertNotEquals(first, kit());
		assertEquals(Optional.empty(), tally.take());
	}
}
