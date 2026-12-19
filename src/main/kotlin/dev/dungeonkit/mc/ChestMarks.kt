package dev.dungeonkit.mc

import dev.dungeonkit.core.terminal.ChestLayout
import dev.dungeonkit.ui.SlotHighlight
import dev.dungeonkit.ui.draw.UiDraw
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.inventory.ChestMenu

/**
 * Slot marks over a chest-like menu (docs/DESIGN.md "Slot highlight"), drawn after the items and before tooltips, as
 * [TerminalOverlay] does for terminals. Each frame costs an identity hash of the menu's items; the marks are worked out
 * again only when an item changes (Hypixel fills menus in after they open). Reads and draws; handles no input.
 */
internal object ChestMarks {
	/**
	 * For every chest-like screen that opens, [marksFor] gives what works out its marks from the menu, or null to leave
	 * that screen alone.
	 */
	fun register(marksFor: (ContainerScreen) -> ((ChestMenu) -> List<SlotHighlight>)?) {
		ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
			if (screen !is ContainerScreen || screen is TerminalBoardScreen) return@register
			val read = marksFor(screen) ?: return@register
			val menu = screen.menu
			val marks = Marks(menu, read)
			ScreenEvents.afterForeground(screen).register { s, g, _, _, _ -> draw(s, g, menu, marks.now()) }
		}
	}

	/** The slots above the player's inventory. */
	fun size(menu: ChestMenu): Int = minOf(menu.rowCount * 9, menu.slots.size)

	private class Marks(private val menu: ChestMenu, private val read: (ChestMenu) -> List<SlotHighlight>) {
		private var builtFrom = 0
		private var built = false
		private var marks: List<SlotHighlight> = emptyList()

		fun now(): List<SlotHighlight> {
			val sig = signature()
			if (!built || sig != builtFrom) {
				builtFrom = sig
				built = true
				marks = read(menu)
			}
			return marks
		}

		/** Which item objects sit in the menu; no allocation, so it can run every frame. */
		private fun signature(): Int {
			var h = 1
			for (i in 0 until size(menu)) h = 31 * h + System.identityHashCode(menu.slots[i].item)
			return h
		}
	}

	private fun draw(screen: Screen, g: GuiGraphicsExtractor, menu: ChestMenu, marks: List<SlotHighlight>) {
		if (marks.isEmpty()) return
		val left = ChestLayout.left(screen.width)
		val top = ChestLayout.top(screen.height, menu.rowCount)
		// Indexed: this runs every frame and an iterator would allocate.
		for (i in marks.indices) {
			val h = marks[i]
			val s = menu.slots[h.slot()]
			UiDraw.slotHighlight(g, screen.font, h, left + s.x, top + s.y)
		}
	}
}
