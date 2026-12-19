package dev.dungeonkit.mc.screens

import dev.dungeonkit.core.screens.EngraveField
import dev.dungeonkit.core.screens.Engraving
import dev.dungeonkit.core.screens.PauseLayout
import dev.dungeonkit.ui.draw.DrawGeometry
import dev.dungeonkit.ui.draw.UiDraw
import dev.dungeonkit.ui.screens.Engrave
import dev.dungeonkit.ui.screens.ScreenLook
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * The themed pause menu's window (docs/DESIGN.md "Themed screens", "Pause menu"): a slab (Cryptlight, Orbit) or flat black
 * (Vigil, Competitive) round the game's buttons, the title left in its header over the theme's rule. The buttons are the game's,
 * drawn after with the theme's face ([TitleSkin.button]); the world behind stays the game's blurred one. At the header's right
 * end, level with the title, the theme's engraved motif: the quote of its title screen; round the buttons, the theme's field
 * of marks, fainter.
 */
object PauseSkin {
	/** The window of [layout] with [title] in its header. */
	@JvmStatic
	fun window(g: GuiGraphicsExtractor, font: Font, layout: PauseLayout, title: String) {
		val look = ScreenSkin.look()
		val m = look.menu
		val b = layout.box
		val s = TitleSkin.sink(g)
		if (look.family.slabs) TitleSkin.windowSlab(s, b.x, b.y, b.w, b.h, m.raised())
		else g.fill(b.x, b.y, b.right(), b.bottom(), look.flatFrame)
		UiDraw.text(g, font, title, b.x + PauseLayout.PAD, b.y + PauseLayout.TITLE_Y, look.windowTitle)
		val motif = look.pauseMotif
		val titleW = font.width(title)
		val showMotif = motif != null && PauseLayout.motifFits(b, titleW, motif.w)
		face(g, layout, look, titleW, if (showMotif) motif else null)
		if (motif != null && showMotif) {
			Engrave.draw(s, motif, PauseLayout.motifX(b, motif.w), PauseLayout.motifY(b, motif.h), look.engraveShallow, look.engraveDeep)
		}
		DrawGeometry.rule(s, b.x + 1, b.right() - 1, b.y + PauseLayout.RULE_Y, look.rule, look.ruleDotted)
	}

	/** Kept between the field's marks and the window's edge, enough to clear Cryptlight's carved corners. */
	private const val FACE_INSET = 3

	/**
	 * The theme's field of marks on the window's face, fainter than the motif: the small marks only, cut off at the face's
	 * edge, kept off the buttons, the title, the rule and [motif]. The field is the backdrops' (one wall behind every screen).
	 */
	private fun face(g: GuiGraphicsExtractor, layout: PauseLayout, look: ScreenLook, titleW: Int, motif: Engraving?) {
		val screen = Minecraft.getInstance().gui.screen() ?: return
		val f = TitleSkin.field(look.family, screen.width, screen.height) ?: return
		val b = layout.box
		val x0 = b.x + FACE_INSET
		val y0 = b.y + FACE_INSET
		val x1 = b.right() - FACE_INSET
		val y1 = b.bottom() - FACE_INSET
		val room = TitleSkin.WIDGET_ROOM
		val titleX = b.x + PauseLayout.PAD
		val titleY = b.y + PauseLayout.TITLE_Y
		val mx = if (motif != null) PauseLayout.motifX(b, motif.w) else 0
		val my = if (motif != null) PauseLayout.motifY(b, motif.h) else 0
		val s = TitleSkin.sink(g)
		g.enableScissor(x0, y0, x1, y1)
		for (i in 0 until f.size) {
			if (f.large[i]) continue
			val e = f.marks[i]
			val x = f.xs[i]
			val y = f.ys[i]
			if (EngraveField.apart(x, y, e.w, e.h, x0, y0, x1 - x0, y1 - y0, 0)) continue
			if (!EngraveField.apart(x, y, e.w, e.h, titleX, titleY, titleW, TITLE_H, room)) continue
			if (!EngraveField.apart(x, y, e.w, e.h, b.x, b.y + PauseLayout.RULE_Y, b.w, 1, room)) continue
			if (motif != null && !EngraveField.apart(x, y, e.w, e.h, mx, my, motif.w, motif.h, room)) continue
			if (TitleSkin.nearWidget(screen, x, y, e.w, e.h, null)) continue
			Engrave.draw(s, e, x, y, look.faceShallow, look.faceDeep)
		}
		g.disableScissor()
	}

	/** The title's line, with the game's shadow. */
	private const val TITLE_H = 9
}
