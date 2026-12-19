package dev.dungeonkit.mc.screens

import dev.dungeonkit.ui.draw.DrawGeometry
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * A tooltip on a themed screen (docs/DESIGN.md "Themed screens", Pieces: Tooltip): the theme's plate where the game draws its
 * sprite, exactly as big (3 px round the text), so the game's placement still keeps it on screen. Slab looks: the raised
 * surface, opaque, in the border, corners as the theme's; flat looks: the shade, opaque, square in the border, so it parts
 * from the black frame under it. The text is the game's, in the item's own colours.
 */
object TooltipSkin {
	/** The plate reaches this far round the text box, as the game's sprite does once its transparent margin is left out. */
	private const val PAD = 3

	/** The plate for text of [w]x[h] at [x], [y]. */
	@JvmStatic
	fun background(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) {
		val look = ScreenSkin.look()
		val m = look.menu
		val fill = if (look.family.slabs) look.containerFrame else look.flat
		DrawGeometry.slab(TitleSkin.sink(g), x - PAD, y - PAD, w + 2 * PAD, h + 2 * PAD, fill, m.border(), m.square() || !look.family.slabs)
	}
}
