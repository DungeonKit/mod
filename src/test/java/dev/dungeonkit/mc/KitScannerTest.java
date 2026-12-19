package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

/** Item stacks need a running game; {@code StagedRunGameTest} gives the player some. */
class KitScannerTest {
	private static CustomData data(String key, String value) {
		CompoundTag tag = new CompoundTag();
		tag.putString(key, value);
		return CustomData.of(tag);
	}

	@Test
	void theIdIsAtTheTopOfTheCustomData() {
		assertEquals("SPIRIT_LEAP", KitScanner.id(data("id", "SPIRIT_LEAP")));
	}

	@Test
	void anItemWithoutAnIdHasAnEmptyOne() {
		assertEquals("", KitScanner.id(null));
		assertEquals("", KitScanner.id(data("uuid", "x")));
		CompoundTag number = new CompoundTag();
		number.putInt("id", 7);
		assertEquals("", KitScanner.id(CustomData.of(number)));
	}
}
