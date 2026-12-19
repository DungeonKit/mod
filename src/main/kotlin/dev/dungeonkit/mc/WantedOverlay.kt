package dev.dungeonkit.mc

import dev.dungeonkit.core.text.Text
import dev.dungeonkit.core.wanted.SlotName
import dev.dungeonkit.feature.wanted.WantedItemsFeature
import net.minecraft.world.inventory.ChestMenu

/**
 * Draws [WantedItemsFeature]'s marks over the wanted items of any chest-like menu (chests, Croesus, backpacks, the ender
 * chest; [ChestMarks]), only in the slots above the player's inventory. Off or an empty list: the screen is left alone.
 */
class WantedOverlay(private val feature: WantedItemsFeature) {
	fun register() = ChestMarks.register { _ ->
		// One feature.menu() per screen: the sound plays once per menu.
		if (!feature.wanted()) null
		else feature.menu().let { open -> { menu: ChestMenu -> open.marks(names(menu)) } }
	}

	private fun names(menu: ChestMenu): List<SlotName> = (0 until ChestMarks.size(menu)).mapNotNull { i ->
		val stack = menu.slots[i].item
		if (stack.isEmpty) null else SlotName(i, Text.cleanLine(stack.hoverName.string))
	}
}
