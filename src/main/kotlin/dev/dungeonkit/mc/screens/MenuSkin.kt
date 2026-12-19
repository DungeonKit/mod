package dev.dungeonkit.mc.screens

import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.DrawGeometry
import dev.dungeonkit.ui.draw.UiDraw
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

/**
 * What the screens the title leads to draw in the theme (docs/DESIGN.md "Themed screens"): lists' wells, rules,
 * hovered and selected rows, and text fields. The backdrop is [TitleSkin.backdrop]'s, buttons [TitleSkin.button]'s. Called by
 * the mixins only while [ScreenSkin.menuWidgetsNow] says so; nothing here allocates.
 */
object MenuSkin {
	/**
	 * A menu screen's title [text] in its widget's [x] [y] [w] [h] box, as a window's header: the window title's
	 * colour (Vigil's accent, the others' primary text), the game's shadow kept for the busy backdrops, and the window's rule
	 * (Orbit dotted) under it, [TITLE_RULE_OUT] px wider each side. False (nothing drawn) when the text doesn't fit the box,
	 * where the game clips it.
	 */
	@JvmStatic
	fun screenTitle(g: GuiGraphicsExtractor, font: Font, text: Component, x: Int, y: Int, w: Int, h: Int): Boolean {
		val tw = font.width(text)
		if (tw > w) return false
		val look = ScreenSkin.look()
		val ty = y + (h - font.lineHeight) / 2
		g.text(font, text, x, ty, look.windowTitle, true)
		if (look.rule != 0) {
			val x0 = x - TITLE_RULE_OUT
			rule(g, x0, tw + 2 * TITLE_RULE_OUT, ty + font.lineHeight + TITLE_RULE_GAP, look.rule, look.ruleDotted)
		}
		return true
	}

	/** How far a screen title's rule reaches past its text, and its gap under the text's shadow. */
	private const val TITLE_RULE_OUT = 6
	private const val TITLE_RULE_GAP = 2

	/** A list's well over its [x0]..[x1] x [y0]..[y1] area, in place of the game's dark list texture. */
	@JvmStatic
	fun listWell(g: GuiGraphicsExtractor, x0: Int, y0: Int, x1: Int, y1: Int) =
		g.fill(x0, y0, x1, y1, ScreenSkin.look().listWell)

	/**
	 * The rules at the top and bottom edge of a list from [x] [w] wide, at [top] (the list's first row) and [bottom] (its
	 * end): one pixel each, just outside the well, where the game's 2 px separators stand. Orbit's dotted, as its window rule.
	 */
	@JvmStatic
	fun listRules(g: GuiGraphicsExtractor, x: Int, w: Int, top: Int, bottom: Int) {
		val look = ScreenSkin.look()
		rule(g, x, w, top - 1, look.listRule, look.ruleDotted)
		rule(g, x, w, bottom, look.listRule, look.ruleDotted)
	}

	private fun rule(g: GuiGraphicsExtractor, x: Int, w: Int, y: Int, colour: Int, dotted: Boolean) {
		if (dotted) UiDraw.dots(g, x, y, (w + 1) / 2, colour) else g.fill(x, y, x + w, y + 1, colour)
	}

	/** A list row under the mouse: the one wash over it. */
	@JvmStatic
	fun rowHover(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) =
		g.fill(x, y, x + w, y + h, ScreenSkin.look().rowHover)

	/** The selected row: the accent's wash and a 1 px frame in the accent (it means chosen), in place of the game's white box. */
	@JvmStatic
	fun selected(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) {
		val look = ScreenSkin.look()
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, look.selectedWash)
		DrawGeometry.slab(TitleSkin.sink(g), x, y, w, h, 0, look.menu.accent(), true)
	}

	/**
	 * A text field's box, in place of the game's sprite: the anvil's name box (an inset in the cell colour, sunk to `cellOff`
	 * when it can't be edited) in a 1 px frame, the border's (on a backdrop, unlike the anvil's frame, the cell alone would
	 * vanish), the accent's while it has the keyboard. Text, cursor and hint are the game's.
	 */
	@JvmStatic
	fun textField(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, active: Boolean, focused: Boolean) {
		val look = ScreenSkin.look()
		val frame = if (focused && active) look.menu.accent() else look.menu.border()
		DrawGeometry.slab(TitleSkin.sink(g), x, y, w, h, if (active) look.cell else look.cellOff, frame, true)
	}

	/**
	 * A slider's track, in place of the game's stone sprite: the button's face, never hot (the handle shows the mouse), so a
	 * slider stands in a row of buttons as one of them.
	 */
	@JvmStatic
	fun sliderTrack(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, active: Boolean, focused: Boolean, alpha: Float) =
		// no Orbit ports: the handle would sit on them at the track's ends
		TitleSkin.button(g, x, y, w, h, active, false, focused, alpha, ScreenSkin.windowNow(), ports = false)

	/** A slider's handle: a plate in muted text (the scroller thumbs' colour), the accent under the mouse; sunk when off. */
	@JvmStatic
	fun sliderHandle(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, active: Boolean, hot: Boolean, alpha: Float) {
		val look = ScreenSkin.look()
		val colour = when {
			!active -> look.cellOff
			hot -> look.menu.accent()
			else -> look.menu.textMuted()
		}
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.fade(colour, alpha))
	}

	/**
	 * A list's scrollbar piece in place of the game's sprite [sprite]: its background as a track in the cell colour, the
	 * scroller as a thumb in muted text (`cellOff` while the list can't scroll), as the villager's and stonecutter's.
	 */
	@JvmStatic
	fun scrollbar(g: GuiGraphicsExtractor, sprite: String, x: Int, y: Int, w: Int, h: Int) {
		val look = ScreenSkin.look()
		val colour = when {
			sprite.endsWith("background") -> look.cell
			sprite.contains("disabled") -> look.cellOff
			else -> look.menu.textMuted()
		}
		g.fill(x, y, x + w, y + h, colour)
	}
}
