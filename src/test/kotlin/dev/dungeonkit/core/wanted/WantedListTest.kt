package dev.dungeonkit.core.wanted

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WantedListTest {
	private fun list(vararg names: String) = WantedList(names.toList())

	@Test
	fun matchesAPartOfTheNameWhateverTheCase() {
		val l = list("Necron's Handle", "recombobulator")
		assertEquals("Necron's Handle", l.match("Necron's Handle"))
		assertEquals("Necron's Handle", l.match("Withered Necron's Handle ✪✪✪✪✪"))
		assertEquals("recombobulator", l.match("Recombobulator 3000"))
		assertNull(l.match("Necron Dye"))
		assertNull(WantedList.EMPTY.match("Necron's Handle"))
	}

	@Test
	fun ignoresColourCodesAndExtraSpacesInTheItemName() {
		val l = list("Necron's Handle")
		assertEquals("Necron's Handle", l.match("§6Necron's  Handle"))
	}

	@Test
	fun theFirstEntryInTheListWins() {
		assertEquals("Handle", list("Handle", "Necron's Handle").match("Necron's Handle"))
	}

	@Test
	fun addCleansTheName() {
		assertEquals(WantedList.Edit.Added(list("Necron's Handle"), "Necron's Handle"),
			WantedList.EMPTY.add("  \"Necron's   Handle\" "))
		assertEquals(WantedList.Edit.Added(list("Shadow Warp"), "Shadow Warp"), WantedList.EMPTY.add("'Shadow Warp'"))
	}

	@Test
	fun addKeepsTheOrderTheyWereTyped() {
		val edit = list("A b").add("C d") as WantedList.Edit.Added
		assertEquals(listOf("A b", "C d"), edit.list.entries)
	}

	@Test
	fun addingTwiceChangesNothing() {
		val l = list("Necron's Handle")
		assertEquals(WantedList.Edit.Unchanged("Necron's Handle"), l.add("necron's handle"))
	}

	@Test
	fun anEmptyOrTooLongNameIsRefused() {
		assertEquals(WantedList.Edit.NoName, WantedList.EMPTY.add(" \"\" "))
		assertEquals(WantedList.Edit.NoName, WantedList.EMPTY.add("§6"))
		val long = "x".repeat(WantedList.MAX_NAME + 1)
		assertEquals(WantedList.Edit.TooLong(WantedList.MAX_NAME), WantedList.EMPTY.add(long))
		assertTrue(WantedList.EMPTY.add("x".repeat(WantedList.MAX_NAME)) is WantedList.Edit.Added)
	}

	@Test
	fun theListHasAnEnd() {
		var l = WantedList.EMPTY
		repeat(WantedList.MAX_ENTRIES) { l = (l.add("item $it") as WantedList.Edit.Added).list }
		assertEquals(WantedList.Edit.Full(WantedList.MAX_ENTRIES), l.add("one more"))
	}

	@Test
	fun removeFindsTheEntryWhateverTheCaseAndQuotes() {
		val l = list("Necron's Handle", "Shadow Warp")
		assertEquals(WantedList.Edit.Removed(list("Shadow Warp"), "Necron's Handle"), l.remove("\"necron's handle\""))
	}

	@Test
	fun removingWhatIsNotThereChangesNothing() {
		assertEquals(WantedList.Edit.Missing("Implosion"), list("Shadow Warp").remove("Implosion"))
		assertEquals(WantedList.Edit.NoName, list("Shadow Warp").remove(" "))
	}

	@Test
	fun jsonRoundTrip() {
		val l = list("Necron's Handle", "Shadow Warp")
		assertEquals(l, WantedList.fromJson(l.toJson()))
		assertEquals("{\"items\":[\"Necron's Handle\",\"Shadow Warp\"]}", l.toJson().toString())
	}

	@Test
	fun aDamagedFileKeepsWhatCanBeRead() {
		val json = JsonParser.parseString("{\"items\":[\"Shadow Warp\", 3, null, \"\", \"shadow warp\", {\"a\":1}, \"Implosion\"]}")
			.asJsonObject
		assertEquals(list("Shadow Warp", "Implosion"), WantedList.fromJson(json))
		assertSame(WantedList.EMPTY, WantedList.fromJson(JsonObject()))
		val notAList = JsonObject().apply { addProperty("items", "Shadow Warp") }
		assertSame(WantedList.EMPTY, WantedList.fromJson(notAList))
		val tooMany = JsonObject().apply { add("items", JsonArray().apply { repeat(WantedList.MAX_ENTRIES + 5) { add("i$it") } }) }
		assertEquals(WantedList.MAX_ENTRIES, WantedList.fromJson(tooMany).entries.size)
	}
}
