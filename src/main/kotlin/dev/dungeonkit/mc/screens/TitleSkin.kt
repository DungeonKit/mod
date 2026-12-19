package dev.dungeonkit.mc.screens

import dev.dungeonkit.core.screens.BackdropMark
import dev.dungeonkit.core.screens.BackdropMarks
import dev.dungeonkit.core.screens.Corner
import dev.dungeonkit.core.screens.EngraveField
import dev.dungeonkit.core.screens.FieldMarks
import dev.dungeonkit.core.screens.ScreenFamily
import dev.dungeonkit.ui.Brand
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.DrawGeometry
import dev.dungeonkit.ui.draw.UiDraw
import dev.dungeonkit.ui.screens.Carve
import dev.dungeonkit.ui.screens.Embers
import dev.dungeonkit.ui.screens.Engrave
import dev.dungeonkit.ui.screens.ScreenLook
import dev.dungeonkit.ui.screens.Planet
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier
import net.minecraft.util.Util

/**
 * What the themed title screen and its buttons draw (docs/DESIGN.md "Themed screens"): the backdrop in place of the
 * panorama, the wordmark under the logo, and the theme's button in place of the game's sprite. Called by the mixins only
 * while [ScreenSkin] says so; nothing here allocates per frame.
 */
object TitleSkin {
	private val BRICKS: Identifier = Identifier.withDefaultNamespace("textures/block/deepslate_bricks.png")
	private val CRACKED: Identifier = Identifier.withDefaultNamespace("textures/block/cracked_deepslate_bricks.png")

	/** The bricks' texture is 16 px; drawn at 2 GUI px a texel. */
	private const val TEXEL = 16
	private const val TILE = 32

	/** One brick tile in this many, by a fixed hash of its place, is the cracked one. */
	private const val CRACKED_IN = 8

	/** The wordmark's middle line, under the logo and its edition line, over the first button. */
	const val WORDMARK_Y = 92

	/** The mark's size and the gap after it; it stands 4 px higher than the text, as on the lintel. */
	private const val MARK_GAP = 4
	private const val MARK_RISE = 4

	/** The lowest the first button may sit for the wordmark still to fit above it (the game puts it at height / 4 + 48). */
	private const val WORDMARK_ROOM = WORDMARK_Y + Theme.SIGIL - MARK_RISE + 2

	/** A fill sink over the current extractor, moved [dx] to the right. */
	private object Sink : DrawGeometry.FillSink {
		lateinit var g: GuiGraphicsExtractor
		var dx = 0

		override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, argb: Int) = g.fill(x0 + dx, y0, x1 + dx, y1, argb)

		override fun dots(x: Int, y: Int, count: Int, argb: Int) = UiDraw.dots(g, x + dx, y, count, argb)
	}

	internal fun sink(g: GuiGraphicsExtractor, dx: Int = 0): DrawGeometry.FillSink {
		Sink.g = g
		Sink.dx = dx
		return Sink
	}

	/**
	 * The theme's backdrop over the whole [w]x[h] screen. [title] on the title screen; behind the screens it leads to
	 * Orbit's sky stands still and leaves out the planet, as lists and fields run where it would be.
	 */
	@JvmStatic
	@JvmOverloads
	fun backdrop(g: GuiGraphicsExtractor, w: Int, h: Int, title: Boolean = true) = backdrop(g, w, h, title, null)

	/**
	 * The backdrop of [screen], one the title leads to: as [backdrop] without the title's planet and motion, with the theme's
	 * field of marks and the screen's featured motif cut into it, under Cryptlight's embers.
	 */
	@JvmStatic
	fun menuBackdrop(g: GuiGraphicsExtractor, screen: Screen) = backdrop(g, screen.width, screen.height, false, screen)

	private fun backdrop(g: GuiGraphicsExtractor, w: Int, h: Int, title: Boolean, screen: Screen?) {
		val look = ScreenSkin.look()
		val now = if (ScreenSkin.animated()) Util.getMillis() else 0L
		when (look.family) {
			ScreenFamily.CRYPT -> {
				for (ty in 0 until h step TILE) {
					for (tx in 0 until w step TILE) {
						val texture = if (Math.floorMod(tx / TILE * 7 + ty / TILE * 13, CRACKED_IN) == 0) CRACKED else BRICKS
						g.blit(RenderPipelines.GUI_TEXTURED, texture, tx, ty, 0f, 0f, TILE, TILE, TEXEL, TEXEL, TEXEL, TEXEL, -1)
					}
				}
				g.fill(0, 0, w, h, look.bricksDark)
				if (screen != null) engravings(g, screen, look)
				Embers.draw(w, h, now, look.menu.accent(), look.menu.accentDeep(), sink(g))
			}
			ScreenFamily.SPACE -> {
				g.fill(0, 0, w, h, look.ink)
				UiDraw.starTiles(g, w, h, if (title) now else 0L, 1f)
				if (title) Planet.draw(w, h, look.planet, sink(g))
				if (screen != null) engravings(g, screen, look)
			}
			ScreenFamily.FLAT -> {
				g.fill(0, 0, w, h, look.flat)
				if (screen != null) engravings(g, screen, look)
			}
			ScreenFamily.PANORAMA -> {}
		}
	}

	/** Room kept between a field mark and a widget, and round the featured motif. */
	internal const val WIDGET_ROOM = 2
	private const val MOTIF_ROOM = 6

	private var field: EngraveField? = null
	private var fieldFamily: ScreenFamily? = null

	/** The field for [family] on a [w]x[h] screen: made again only when the theme or the canvas changes. */
	internal fun field(family: ScreenFamily, w: Int, h: Int): EngraveField? {
		val v = FieldMarks.of(family) ?: return null
		val f = field
		if (f != null && fieldFamily == family && f.w == EngraveField.canvas(w) && f.h == EngraveField.canvas(h)) return f
		return EngraveField.scatter(w, h, FieldMarks.SEED, v).also {
			field = it
			fieldFamily = family
		}
	}

	/**
	 * The field of marks over the backdrop, then [screen]'s featured motif in its group's corner, or the mirrored one when a
	 * widget runs there (left out when both are taken or the screen is too small). Field marks keep clear of the motif and of
	 * every widget; a list's well draws its own ([wellField]). Nothing allocated: the field is cached and the widgets are
	 * walked by index.
	 */
	private fun engravings(g: GuiGraphicsExtractor, screen: Screen, look: ScreenLook) {
		var mark = BackdropMarks.of(look.family, ScreenSkin.menuGroup(screen))
		var corner = mark?.corner
		if (mark != null && !BackdropMarks.fits(mark, screen.width, screen.height)) mark = null
		if (mark != null && corner != null && !free(screen, mark, corner)) {
			corner = corner.mirrored()
			if (!free(screen, mark, corner)) mark = null
		}
		val mx = if (mark != null && corner != null) BackdropMarks.x(mark, corner, screen.width) else 0
		val my = if (mark != null && corner != null) BackdropMarks.y(mark, corner, screen.height) else 0
		lastMark = mark
		lastMx = mx
		lastMy = my
		val f = field(look.family, screen.width, screen.height)
		if (f != null) drawField(g, screen, look, f, mark, mx, my)
		if (mark != null) Engrave.draw(sink(g), mark.engraving, mx, my, look.backdropShallow, look.backdropDeep)
	}

	private fun drawField(g: GuiGraphicsExtractor, screen: Screen, look: ScreenLook, f: EngraveField, mark: BackdropMark?, mx: Int, my: Int) {
		val s = sink(g)
		for (i in 0 until f.size) {
			val e = f.marks[i]
			val x = f.xs[i]
			val y = f.ys[i]
			if (x >= screen.width || y >= screen.height || x + e.w <= 0 || y + e.h <= 0) continue
			if (mark != null && !EngraveField.apart(x, y, e.w, e.h, mx, my, mark.engraving.w, mark.engraving.h, MOTIF_ROOM)) continue
			if (nearWidget(screen, x, y, e.w, e.h, null)) continue
			Engrave.draw(s, e, x, y, look.fieldShallow, look.fieldDeep)
		}
	}

	/** Whether a [w]x[h] mark at [x] [y] runs within [WIDGET_ROOM] of one of [screen]'s widgets other than [except]. */
	internal fun nearWidget(screen: Screen, x: Int, y: Int, w: Int, h: Int, except: Any?): Boolean {
		val children = screen.children()
		for (c in children.indices) {
			val widget = children[c]
			if (widget === except || (widget is AbstractWidget && !widget.visible)) continue
			val box = widget as? LayoutElement ?: continue
			if (!EngraveField.apart(x, y, w, h, box.x, box.y, box.width, box.height, WIDGET_ROOM)) return true
		}
		return false
	}

	/**
	 * The field again inside [list]'s well ([x0]..[x1] x [y0]..[y1]), which covers the backdrop's marks: the same marks at the
	 * well's tones, cut off at its edges, and kept out of the rows' column ([rowL]..[rowR] x [rowTop]..[rowBottom], with the
	 * scrollbar) so no mark sits under a row's text or icon. Only over our backdrop (the field exists on the current screen).
	 */
	@JvmStatic
	fun wellField(g: GuiGraphicsExtractor, list: Any, x0: Int, y0: Int, x1: Int, y1: Int, rowL: Int, rowR: Int, rowTop: Int, rowBottom: Int) {
		val screen = Minecraft.getInstance().gui.screen() ?: return
		val look = ScreenSkin.look()
		val f = field(look.family, screen.width, screen.height) ?: return
		val s = sink(g)
		val bandR = rowR + SCROLLBAR_ROOM
		g.enableScissor(x0, y0, x1, y1)
		for (i in 0 until f.size) {
			val e = f.marks[i]
			val x = f.xs[i]
			val y = f.ys[i]
			if (EngraveField.apart(x, y, e.w, e.h, x0, y0, x1 - x0, y1 - y0, 0)) continue
			if (rowBottom > rowTop && !EngraveField.apart(x, y, e.w, e.h, rowL, rowTop, bandR - rowL, rowBottom - rowTop, WIDGET_ROOM)) continue
			val m = lastMark
			if (m != null && !EngraveField.apart(x, y, e.w, e.h, lastMx, lastMy, m.engraving.w, m.engraving.h, MOTIF_ROOM)) continue
			if (nearWidget(screen, x, y, e.w, e.h, list)) continue
			Engrave.draw(s, e, x, y, look.fieldInWellShallow, look.fieldInWellDeep)
		}
		g.disableScissor()
	}

	/** A list's scrollbar stands right of its rows: the game's 6 px bar and its 2 px gap, and room. */
	private const val SCROLLBAR_ROOM = 10

	/** The featured motif drawn on this frame's backdrop, for the wells drawn over it. */
	private var lastMark: BackdropMark? = null
	private var lastMx = 0
	private var lastMy = 0

	private fun free(screen: Screen, mark: BackdropMark, corner: Corner): Boolean {
		val x = BackdropMarks.x(mark, corner, screen.width)
		val y = BackdropMarks.y(mark, corner, screen.height)
		val children = screen.children()
		for (i in children.indices) {
			val c = children[i] as? LayoutElement ?: continue
			if (!BackdropMarks.clear(mark, x, y, c.x, c.y, c.width, c.height)) return false
		}
		return true
	}

	/** The mark and "Dungeon" + "Kit" centred under the logo of a [w]x[h] title screen, at [alpha]; not where it can't fit. */
	@JvmStatic
	fun wordmark(g: GuiGraphicsExtractor, font: Font, w: Int, h: Int, alpha: Float) {
		if (h / 4 + 48 < WORDMARK_ROOM || alpha <= 0f) return
		val look = ScreenSkin.look()
		val mark = look.family != ScreenFamily.PANORAMA
		// Vigil's personality is its type: the words at twice the size, as tall as the mark beside them
		val scale = if (look.family == ScreenFamily.FLAT) 2 else 1
		val dungeon = UiDraw.width(Brand.DUNGEON) * scale
		val text = dungeon + UiDraw.width(Brand.KIT) * scale
		val full = text + if (mark) Theme.SIGIL + MARK_GAP else 0
		var x = (w - full) / 2
		val y = WORDMARK_Y - 4 * scale
		if (mark) {
			UiDraw.sigil(g, Look.current(), Sigil.MARK, Sigil.Tone.BASE, x, WORDMARK_Y - 4 - MARK_RISE, alpha)
			x += Theme.SIGIL + MARK_GAP
		}
		val pose = g.pose()
		pose.pushMatrix()
		pose.translate(x.toFloat(), y.toFloat())
		pose.scale(scale.toFloat(), scale.toFloat())
		UiDraw.text(g, font, Brand.DUNGEON, 0, 0, Theme.fade(look.menu.textPrimary(), alpha))
		UiDraw.text(g, font, Brand.KIT, dungeon / scale, 0, Theme.fade(look.menu.accent(), alpha))
		pose.popMatrix()
	}

	/** The version and copyright lines: the theme's muted text, keeping the game's fade. */
	@JvmStatic
	fun footer(vanilla: Int): Int = (vanilla and 0xFF000000.toInt()) or (ScreenSkin.look().menu.textMuted() and 0xFFFFFF)

	/**
	 * A button's face in the theme, in place of the game's sprite: [hot] under the mouse, [focused] by the keyboard, faded by
	 * [alpha] as the title screen fades its widgets in; [inWindow] when it stands in one of our windows (the pause menu), where
	 * a flat look's plate replaces its black. The label is the game's, drawn after.
	 */
	@JvmStatic
	@JvmOverloads
	fun button(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, active: Boolean, hot: Boolean, focused: Boolean, alpha: Float,
		inWindow: Boolean, pressed: Boolean = false, ports: Boolean = true) {
		val look = ScreenSkin.look()
		val m = look.menu
		val s = sink(g)
		val lit = hot && active
		when (look.family) {
			// Cryptlight: cut stone, a 2 px notch carved out of each corner; under the mouse the notches catch soul fire.
			ScreenFamily.CRYPT -> {
				val border = if (lit) m.borderHover() else m.border()
				Carve.notchedSlab(s, x, y, w, h, Theme.fade(if (active) m.raised() else m.inset(), alpha), Theme.fade(border, alpha),
					Carve.BUTTON_NOTCH)
				if (lit) {
					Carve.notchedSlab(s, x, y, w, h, Theme.fade(m.hover(), alpha), 0, Carve.BUTTON_NOTCH)
					val fire = Carve.flicker(if (ScreenSkin.animated()) Util.getMillis() else 0L)
					Carve.notches(s, x, y, w, h, Carve.BUTTON_NOTCH, Theme.fade(m.accent(), alpha * fire))
				} else if (focused) {
					Carve.notches(s, x, y, w, h, Carve.BUTTON_NOTCH, Theme.fade(m.accent(), alpha))
				}
				return
			}
			// Orbit: a station's plate, a docking port at each end; pressed, the face sits 1 px deeper.
			ScreenFamily.SPACE -> {
				val border = if (lit) m.borderHover() else m.border()
				DrawGeometry.slab(s, x, y, w, h, Theme.fade(if (active) m.raised() else m.inset(), alpha), Theme.fade(border, alpha), true)
				if (lit) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.fade(m.hover(), alpha))
				if (lit && pressed) Carve.pressInset(s, x, y, w, h, Theme.fade(m.shade(), alpha))
				if (ports) Carve.ports(s, x, y, w, h, Theme.fade(if (lit) m.accent() else border, alpha))
			}
			else -> {
				g.fill(x, y, x + w, y + h, Theme.fade(if (inWindow) look.flatWindowButton else look.flatButton, alpha))
				if (lit) {
					g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.fade(look.flatHoverWash, alpha))
					DrawGeometry.slab(s, x, y, w, h, 0, Theme.fade(look.flatHoverFrame, alpha), true)
					// Vigil: its accent edge, a 2 px bar on the left. Competitive stays plain.
					if (look.family == ScreenFamily.FLAT) Carve.edge(s, x, y, h, Theme.fade(m.accent(), alpha))
				}
			}
		}
		if (focused && !hot) DrawGeometry.brackets(s, x, y, w, h, Theme.fade(m.accent(), alpha), Theme.fade(m.accent(), alpha))
	}

	/**
	 * A window's slab (pause menu, containers) in the slab looks: Cryptlight's with a 3 px notch carved out of each corner,
	 * Orbit's square. The flat looks draw their own flat window.
	 */
	internal fun windowSlab(s: DrawGeometry.FillSink, x: Int, y: Int, w: Int, h: Int, fill: Int) {
		val look = ScreenSkin.look()
		val m = look.menu
		if (look.family == ScreenFamily.CRYPT) Carve.notchedSlab(s, x, y, w, h, fill, m.border(), Carve.WINDOW_NOTCH)
		else DrawGeometry.slab(s, x, y, w, h, fill, m.border(), m.square())
	}
}
