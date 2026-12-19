package dev.dungeonkit.ui.command

import dev.dungeonkit.core.wanted.WantedItems
import dev.dungeonkit.core.wanted.WantedList.Edit
import dev.dungeonkit.ui.Theme
import java.util.Locale

/**
 * `/dk want`: lists the wanted items ("Wanted items in chests"), `/dk want <item>` adds one, `/dk want remove <item>`
 * takes one off. Every change has an undo, and each listed item a click that types its removal.
 */
object WantedReplies {
	private const val WANT = "/dk want"
	private const val ADD = "$WANT "
	private const val REMOVE_WORD = "remove"
	private const val REMOVE = "$WANT $REMOVE_WORD "

	@JvmStatic
	fun reply(items: WantedItems, words: String): Reply {
		val typed = words.trim()
		if (typed.isEmpty()) return list(items)
		val lower = typed.lowercase(Locale.ROOT)
		if (lower == REMOVE_WORD) return which(REMOVE)
		if (lower.startsWith("$REMOVE_WORD ")) return answer(items.remove(typed.substring(REMOVE_WORD.length)), REMOVE)
		return answer(items.add(typed), ADD)
	}

	/** Suggestions for what follows `/dk want `: the word "remove", then the entries. */
	@JvmStatic
	fun complete(items: WantedItems, remaining: String): List<String> {
		val lower = remaining.lowercase(Locale.ROOT)
		if (!lower.startsWith("$REMOVE_WORD ")) return if (REMOVE_WORD.startsWith(lower)) listOf(REMOVE_WORD) else emptyList()
		val part = lower.substring(REMOVE_WORD.length + 1)
		return items.list.entries.filter { it.lowercase(Locale.ROOT).startsWith(part) }.map { "$REMOVE_WORD $it" }
	}

	private fun list(items: WantedItems): Reply {
		val entries = items.list.entries
		if (entries.isEmpty()) return Reply.info(listOf(ChatLine.of("No wanted items yet").hint(addHint(), ADD)))
		val out = mutableListOf(ChatLine.heading("Wanted items"))
		for (name in entries) {
			val line = ChatLine.start()
			val from = line.size()
			line.text("  $name", Theme.TEXT_PRIMARY).text(" · remove", Theme.TEXT_MUTED)
			out.add(line.link(from, null, "Click to type $REMOVE$name", REMOVE + name))
		}
		out.add(ChatLine.start().text("Marked in any chest you open", Theme.TEXT_MUTED).hint(addHint(), ADD))
		return Reply.info(out)
	}

	private fun answer(edit: Edit, typedWith: String): Reply = when (edit) {
		is Edit.Added -> Reply.confirm(ChatLine.of("Wanted: ${edit.name}").hint("undo", REMOVE + edit.name))
		is Edit.Removed -> Reply.confirm(ChatLine.of("No longer wanted: ${edit.name}").hint("undo", ADD + edit.name))
		is Edit.Unchanged -> Reply.confirm(ChatLine.of("Wanted: ${edit.name}").text(" (already)", Theme.TEXT_MUTED))
		is Edit.Missing -> Reply.error(ChatLine.of("Not on the list: ").text(edit.name, Theme.DANGER)
			.hint("$WANT to see it", WANT))
		Edit.NoName -> which(typedWith)
		is Edit.TooLong -> Reply.error(ChatLine.of("Item names are at most ${edit.max} characters"))
		is Edit.Full -> Reply.error(ChatLine.of("The list is full at ${edit.max} items").hint("$WANT to remove some", WANT))
	}

	private fun which(command: String): Reply = Reply.error(ChatLine.of("Which item?").hint("$command<item>", command))

	private fun addHint() = "$ADD<item> to add one"
}
