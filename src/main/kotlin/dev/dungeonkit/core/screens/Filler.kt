package dev.dungeonkit.core.screens

import dev.dungeonkit.core.text.Text

/**
 * Hypixel's filler panes (docs/DESIGN.md "Themed screens", "Hypixel filler"): the black or grey stained glass panes with a blank
 * name that fill a menu round its real buttons. A themed container draws neither the pane nor its cell, so the buttons stand on
 * their own; the slot still clicks as before.
 */
object Filler {
	/** The panes Hypixel fills its menus with. A pane in any other colour means something (a toggle, a page) and stays. */
	private val PANES = setOf("minecraft:black_stained_glass_pane", "minecraft:gray_stained_glass_pane")

	/** Whether [itemId] is a filler pane's item, before the name is read. */
	@JvmStatic
	fun isPane(itemId: String): Boolean = itemId in PANES

	/**
	 * Whether a stack of [itemId] named [name] is filler: one of the two panes, and a name with nothing to read once the
	 * formatting codes and spaces are gone ("", " ", "§r ", "§7").
	 */
	@JvmStatic
	fun isFiller(itemId: String, name: String): Boolean = isPane(itemId) && Text.stripFormatting(name).isBlank()
}
