package dev.dungeonkit.ui.command

import dev.dungeonkit.core.wanted.WantedItems
import dev.dungeonkit.core.wanted.WantedList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WantedRepliesTest {
	private val items = WantedItems(WantedList.EMPTY) {}

	private fun reply(words: String) = WantedReplies.reply(items, words)

	/** What clicking the piece that starts with [text] types into the chat box. */
	private fun click(r: Reply, text: String): String? =
		r.lines.flatMap { it.spans() }.first { it.text.trimStart().startsWith(text) }.command

	@Test
	fun anEmptyListSaysHowToAdd() {
		val r = reply("")
		assertEquals(Reply.Kind.INFO, r.kind)
		assertEquals("[DK] No wanted items yet · /dk want <item> to add one", r.plain())
		assertEquals("/dk want ", click(r, "·"))
	}

	@Test
	fun addingConfirmsWithAnUndo() {
		val r = reply("\"Necron's Handle\"")
		assertEquals(Reply.Kind.CONFIRM, r.kind)
		assertEquals("[DK] Wanted: Necron's Handle · undo", r.plain())
		assertEquals("/dk want remove Necron's Handle", click(r, "· undo"))
		assertEquals(listOf("Necron's Handle"), items.list.entries)
	}

	@Test
	fun addingTwiceSaysAlready() {
		reply("Necron's Handle")
		assertEquals("[DK] Wanted: Necron's Handle (already)", reply("necron's handle").plain())
	}

	@Test
	fun theListHasAClickToRemoveEachEntry() {
		reply("Necron's Handle")
		reply("Shadow Warp")
		val r = reply("")
		assertEquals(Reply.Kind.INFO, r.kind)
		assertEquals(listOf("[DK] Wanted items", "[DK]   Necron's Handle · remove", "[DK]   Shadow Warp · remove",
			"[DK] Marked in any chest you open · /dk want <item> to add one"), r.lines.map { it.plain() })
		assertEquals("/dk want remove Shadow Warp", click(r, "Shadow Warp"))
		assertEquals("/dk want remove Shadow Warp", r.lines[2].spans().last().command)
	}

	@Test
	fun removingConfirmsWithAnUndo() {
		reply("Shadow Warp")
		val r = reply("remove shadow warp")
		assertEquals(Reply.Kind.CONFIRM, r.kind)
		assertEquals("[DK] No longer wanted: Shadow Warp · undo", r.plain())
		assertEquals("/dk want Shadow Warp", click(r, "· undo"))
		assertEquals(WantedList.EMPTY, items.list)
	}

	@Test
	fun problemsAreErrors() {
		reply("Shadow Warp")
		val missing = reply("remove Implosion")
		assertEquals(Reply.Kind.ERROR, missing.kind)
		assertEquals("[DK] Not on the list: Implosion · /dk want to see it", missing.plain())
		assertEquals(Reply.Kind.ERROR, reply("remove").kind)
		assertEquals("[DK] Which item? · /dk want remove <item>", reply("remove").plain())
		assertEquals("[DK] Which item? · /dk want <item>", reply("\"\"").plain())
		assertEquals("[DK] Item names are at most ${WantedList.MAX_NAME} characters",
			reply("x".repeat(WantedList.MAX_NAME + 1)).plain())
	}

	@Test
	fun aFullListSaysSo() {
		repeat(WantedList.MAX_ENTRIES) { reply("item $it") }
		val r = reply("one more")
		assertEquals(Reply.Kind.ERROR, r.kind)
		assertEquals("[DK] The list is full at ${WantedList.MAX_ENTRIES} items · /dk want to remove some", r.plain())
	}

	@Test
	fun removeCompletesWithTheEntries() {
		reply("Necron's Handle")
		reply("Shadow Warp")
		assertEquals(listOf("remove"), WantedReplies.complete(items, ""))
		assertEquals(listOf("remove"), WantedReplies.complete(items, "re"))
		assertEquals(listOf("remove Necron's Handle", "remove Shadow Warp"), WantedReplies.complete(items, "remove "))
		assertEquals(listOf("remove Shadow Warp"), WantedReplies.complete(items, "remove sh"))
		assertEquals(emptyList<String>(), WantedReplies.complete(items, "Necron"))
	}
}
