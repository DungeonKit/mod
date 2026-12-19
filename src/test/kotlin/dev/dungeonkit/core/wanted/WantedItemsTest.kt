package dev.dungeonkit.core.wanted

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WantedItemsTest {
	private val saved = mutableListOf<WantedList>()
	private val items = WantedItems(WantedList(listOf("Shadow Warp"))) { saved.add(it) }

	@Test
	fun changesAreSaved() {
		items.add("Implosion")
		items.remove("Shadow Warp")
		assertEquals(listOf("Implosion"), items.list.entries)
		assertEquals(listOf(WantedList(listOf("Shadow Warp", "Implosion")), WantedList(listOf("Implosion"))), saved)
	}

	@Test
	fun whatChangesNothingIsNotSaved() {
		items.add("shadow warp")
		items.remove("Wither Shield")
		items.add("")
		assertEquals(emptyList<WantedList>(), saved)
		assertEquals(listOf("Shadow Warp"), items.list.entries)
	}
}
