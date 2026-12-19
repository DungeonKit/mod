package dev.dungeonkit.mc

import dev.dungeonkit.core.leap.LeapHead
import dev.dungeonkit.core.text.Text
import dev.dungeonkit.feature.leap.LeapClassesFeature
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.Items

/** Draws [LeapClassesFeature]'s marks over the heads of the Spirit Leap menu ([ChestMarks]). */
class LeapOverlay(private val feature: LeapClassesFeature) {
	fun register() = ChestMarks.register { screen ->
		if (feature.wants(screen.title.string)) { menu -> feature.marks(heads(menu)) } else null
	}

	private fun heads(menu: ChestMenu): List<LeapHead> = (0 until ChestMarks.size(menu)).mapNotNull { i ->
		val stack = menu.slots[i].item
		if (stack.isEmpty || !stack.`is`(Items.PLAYER_HEAD)) null
		else LeapHead(i, Text.cleanLine(stack.hoverName.string))
	}
}
