package dev.dungeonkit.core.wanted

import java.util.function.Consumer

/**
 * The player's [WantedList] as it is now. Edits that change it go to [save] (the `mc` layer writes the file); the rest
 * only report what they found.
 */
class WantedItems(initial: WantedList, private val save: Consumer<WantedList>) {
	var list: WantedList = initial
		private set

	fun add(typed: String): WantedList.Edit = keep(list.add(typed))

	fun remove(typed: String): WantedList.Edit = keep(list.remove(typed))

	private fun keep(edit: WantedList.Edit): WantedList.Edit {
		val changed = when (edit) {
			is WantedList.Edit.Added -> edit.list
			is WantedList.Edit.Removed -> edit.list
			else -> null
		}
		changed?.let {
			list = it
			save.accept(it)
		}
		return edit
	}
}
