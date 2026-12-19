package dev.dungeonkit.feature.wanted

import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.wanted.SlotName
import dev.dungeonkit.core.wanted.WantedItems
import dev.dungeonkit.core.wanted.WantedList
import dev.dungeonkit.ui.SlotHighlight
import dev.dungeonkit.ui.Theme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WantedItemsFeatureTest {
	private val config = Config()
	private val items = WantedItems(WantedList.EMPTY) {}
	private val played = mutableListOf<Pair<Severity, Float>>()
	private val feature = WantedItemsFeature(config, items) { s, v -> played.add(s to v) }
	private val chest = listOf(SlotName(10, "Enchanted Bone"), SlotName(11, "Withered Necron's Handle ✪"),
		SlotName(15, "Recombobulator 3000"))

	private fun gold(slot: Int) = SlotHighlight(slot, Theme.GOLD, Theme.tint(Theme.GOLD))

	@Test
	fun anEmptyListLooksAtNothing() {
		assertFalse(feature.wanted())
		assertEquals(emptyList<SlotHighlight>(), feature.menu().marks(chest))
		items.add("Necron's Handle")
		assertTrue(feature.wanted())
	}

	@Test
	fun wantedItemsGetAFilledGoldMark() {
		items.add("Necron's Handle")
		items.add("recombobulator")
		assertEquals(listOf(gold(11), gold(15)), feature.menu().marks(chest))
	}

	@Test
	fun theSoundPlaysOncePerMenu() {
		items.add("Necron's Handle")
		val menu = feature.menu()
		menu.marks(listOf(SlotName(10, "Enchanted Bone")))
		assertEquals(0, played.size, "nothing wanted in it yet")
		menu.marks(chest)
		menu.marks(chest)
		assertEquals(listOf(Severity.INFO to 0.7f), played)
		feature.menu().marks(chest)
		assertEquals(2, played.size, "a new menu plays again")
	}

	@Test
	fun offMarksNothingAndIsSilent() {
		items.add("Necron's Handle")
		config.feature("wanted_items").orElseThrow().setEnabled(false)
		assertFalse(feature.wanted())
		assertEquals(emptyList<SlotHighlight>(), feature.menu().marks(chest))
		assertEquals(0, played.size)
	}

	@Test
	fun soundOffStillMarks() {
		items.add("Necron's Handle")
		config.feature("wanted_items").orElseThrow().options().set("sound", false)
		assertEquals(listOf(gold(11)), feature.menu().marks(chest))
		assertEquals(0, played.size)
	}
}
