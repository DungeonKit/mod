package dev.dungeonkit.core.wanted

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import dev.dungeonkit.core.text.Text
import java.util.Locale

/**
 * The item names the player typed with `/dk want` ("Wanted items in chests"), in the order they were typed. An item in
 * an open chest is wanted when its name contains an entry, whatever the case, so "Necron's Handle" also finds "Withered
 * Necron's Handle ✪✪✪✪✪". Immutable: every edit returns an [Edit] with the new list. No Hypixel wording and no prices.
 */
data class WantedList(val entries: List<String>) {
	/** The entries in lower case, made once per list, for [match]. */
	private val keys: List<String> = entries.map { key(it) }

	/** What an edit did; the changed kinds carry the new [list]. */
	sealed interface Edit {
		data class Added(val list: WantedList, val name: String) : Edit
		data class Removed(val list: WantedList, val name: String) : Edit
		/** Already on the list, as [name] (the spelling it was typed with first). */
		data class Unchanged(val name: String) : Edit
		data class Missing(val name: String) : Edit
		data object NoName : Edit
		data class TooLong(val max: Int) : Edit
		data class Full(val max: Int) : Edit
	}

	/** The first entry the item called [itemName] contains, or null. */
	fun match(itemName: String): String? {
		if (keys.isEmpty()) return null
		val item = key(itemName)
		val i = keys.indexOfFirst { item.contains(it) }
		return if (i < 0) null else entries[i]
	}

	fun add(typed: String): Edit {
		val name = clean(typed)
		if (name.isEmpty()) return Edit.NoName
		if (name.length > MAX_NAME) return Edit.TooLong(MAX_NAME)
		find(name)?.let { return Edit.Unchanged(entries[it]) }
		if (entries.size >= MAX_ENTRIES) return Edit.Full(MAX_ENTRIES)
		return Edit.Added(WantedList(entries + name), name)
	}

	fun remove(typed: String): Edit {
		val name = clean(typed)
		if (name.isEmpty()) return Edit.NoName
		val i = find(name) ?: return Edit.Missing(name)
		return Edit.Removed(WantedList(entries.filterIndexed { j, _ -> j != i }), entries[i])
	}

	fun toJson(): JsonObject = JsonObject().apply {
		add(ITEMS, JsonArray().apply { entries.forEach { add(it) } })
	}

	private fun find(name: String): Int? = keys.indexOf(key(name)).takeIf { it >= 0 }

	companion object {
		@JvmField
		val EMPTY = WantedList(emptyList())

		/** Longer than any item name in SkyBlock, short enough for one chat line. */
		const val MAX_NAME = 48

		/** A list longer than this is a list nobody reads. */
		const val MAX_ENTRIES = 40

		private const val ITEMS = "items"
		/** Around a name, with the spaces inside them: `"Necron's Handle"`, `'Shadow Warp'`. */
		private val QUOTES = charArrayOf('"', '\'', ' ')
		private val SPACES = Regex("\\s+")

		/** A typed or saved name as it is kept: no colour codes, no quotes around it, single spaces. */
		@JvmStatic
		fun clean(typed: String): String =
			Text.cleanLine(typed).trim(*QUOTES).trim().replace(SPACES, " ")

		private fun key(name: String) = clean(name).lowercase(Locale.ROOT)

		/** The list in a file; what can't be read is left out (another type, empty, a repeat, past the end). */
		@JvmStatic
		fun fromJson(json: JsonObject): WantedList {
			val items = json.get(ITEMS)?.takeIf { it.isJsonArray }?.asJsonArray ?: return EMPTY
			var list = EMPTY
			for (e in items) {
				if (!e.isJsonPrimitive || !e.asJsonPrimitive.isString) continue
				(list.add(e.asString) as? Edit.Added)?.let { list = it.list }
			}
			return if (list.entries.isEmpty()) EMPTY else list
		}
	}
}
