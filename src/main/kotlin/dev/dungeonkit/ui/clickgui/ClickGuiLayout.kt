package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.Chevron
import dev.dungeonkit.ui.draw.CycleMarks
import java.util.function.ToIntFunction

/**
 * Where the ClickGUI puts things (docs/DESIGN.md "ClickGUI"), as pure math on the screen size in GUI pixels. Panels
 * start as columns from the left; when all of them don't fit in one row at [MIN_W] they wrap into a grid whose
 * cells split the height, so no two panels overlap at the start on any screen. The search box sits at the bottom centre.
 */
object ClickGuiLayout {
	/** Space between the screen edge and a panel or the search box. */
	const val MARGIN = 6
	/** Space between two panels. */
	const val GAP = 6
	const val HEADER_H = 20
	const val MODULE_H = 16
	const val OPTION_H = 14
	/** A slider's row: its label and value on one line, the track under them. */
	const val SLIDER_H = 23
	/**
	 * Where an option's label starts in its row; left of it is the reset mark's column ([reset]), as wide as the
	 * classic screen's (`ResetMark.COLUMN`), so the mark stands 2 px from the panel's edge and 3 px from the label.
	 */
	const val INDENT = 13
	/** Space at the right of an option row and of a module row. */
	const val PAD = 4
	const val SWITCH_W = 20
	const val SWITCH_H = 10
	/** A slider's track height (groove and knob). */
	const val TRACK_H = 9
	/** Width of a panel when there is room (wider if a name needs it: [need]). */
	const val PREF_W = 120
	/** Narrowest a panel is made before the columns wrap (wider if a name needs it: [need]). */
	const val MIN_W = 96
	/** A colour option's swatch, at the right of its row. */
	const val SWATCH = 8
	/** Space between a switch or swatch and the label left of it. */
	const val CONTROL_GAP = 3
	/** Where a header's or module's name starts in its row. */
	const val NAME_X = 6
	/** Space right of a header's name. */
	const val NAME_PAD = 4
	/** A module's chevron's column ([Chevron], drawn in whole pixels like the classic screen's). */
	const val CHEVRON_W = Chevron.WIDTH
	/** Space between a module's name and its chevron. */
	const val CHEVRON_GAP = 3
	const val SEARCH_W = 150
	const val SEARCH_H = 18
	/** A button beside the search box ("Classic", "HUD editor", "Reset"). */
	const val BUTTON_W = 64
	/**
	 * The ‹ › round a choice's value ([CycleMarks]), each with its gap to the value; the left gap is a pixel wider, as
	 * a text's width counts the blank column after its last letter, so both gaps look the same.
	 */
	const val CYCLE_LEFT = CycleMarks.WIDTH + CycleMarks.GAP + 1
	const val CYCLE = CYCLE_LEFT + CycleMarks.GAP + CycleMarks.WIDTH
	/** Space between an option's label and its value. */
	const val LABEL_GAP = 4

	/** The search box: bottom centre, as wide as [SEARCH_W] or the screen allows. */
	@JvmStatic
	fun search(screenW: Int, screenH: Int): Rect {
		val w = minOf(SEARCH_W, screenW - 2 * MARGIN).coerceAtLeast(0)
		return Rect((screenW - w) / 2, screenH - MARGIN - SEARCH_H, w, SEARCH_H)
	}

	/**
	 * A button on the search box's line: [slot] -1 is just left of the search, -2 left of that, 1 just right of
	 * it. `null` where it doesn't fit on the screen (the command still does what it does).
	 */
	@JvmStatic
	fun button(slot: Int, screenW: Int, screenH: Int): Rect? {
		val s = search(screenW, screenH)
		val x = if (slot < 0) s.x() + slot * (BUTTON_W + GAP) else s.right() + GAP + (slot - 1) * (BUTTON_W + GAP)
		if (x < MARGIN || x + BUTTON_W > screenW - MARGIN) return null
		return Rect(x, s.y(), BUTTON_W, SEARCH_H)
	}

	/** Lowest a panel may reach: just above the search box. */
	@JvmStatic
	fun roomBottom(screenH: Int): Int = maxOf(MARGIN + HEADER_H, screenH - 2 * MARGIN - SEARCH_H)

	/**
	 * Top of the "No settings match" line: in the middle of the room the panels would have, so it stands where the answer
	 * would, never on the game's hotbar or health just above the search box.
	 */
	@JvmStatic
	fun noMatchY(screenH: Int, lineH: Int): Int = (MARGIN + roomBottom(screenH) - lineH) / 2

	/**
	 * The plate under the "No settings match" line of [textW] pixels, whose top is [noMatchY]: the theme's plate for text
	 * that stands on the world (muted text straight on a daytime sky read at 1.8:1). [Theme.PAD_X] at the
	 * sides, five rows above the letters and four under their baseline.
	 */
	@JvmStatic
	fun noMatchPlate(screenW: Int, screenH: Int, textW: Int): Rect {
		val w = textW + 2 * Theme.PAD_X
		return Rect((screenW - w) / 2, noMatchY(screenH, Theme.LINE_HEIGHT) - NO_MATCH_ABOVE, w, NO_MATCH_PLATE_H)
	}

	/** Rows of the plate above the letters, and its height (a 7 px glyph, its descender row, three rows under). */
	const val NO_MATCH_ABOVE = 5
	const val NO_MATCH_PLATE_H = 17

	/**
	 * Columns the start layout uses for [count] panels that must each be at least [need] wide (0: no name needs more
	 * than [MIN_W]).
	 */
	@JvmStatic
	@JvmOverloads
	fun columns(count: Int, screenW: Int, need: Int = 0): Int {
		if (count <= 0) return 1
		val min = maxOf(MIN_W, need)
		val room = screenW - 2 * MARGIN
		if (count * min + (count - 1) * GAP <= room) return count
		return ((room + GAP) / (min + GAP)).coerceIn(1, count)
	}

	/**
	 * Start cells of [count] panels in order: x, y, width and the height each may grow to (`h` is the panel's
	 * [ClickPanel.maxHeight]). Row by row, left to right. Each at least [need] wide so no name is cut ([need]): the
	 * columns wrap sooner instead. Never wider than the screen.
	 */
	@JvmStatic
	@JvmOverloads
	fun start(count: Int, screenW: Int, screenH: Int, need: Int = 0): List<Rect> {
		val cols = columns(count, screenW, need)
		val rows = maxOf(1, (count + cols - 1) / cols)
		val room = screenW - 2 * MARGIN
		val w = minOf(maxOf(PREF_W, need), (room - (cols - 1) * GAP) / cols).coerceAtLeast(1)
		val top = MARGIN
		val height = roomBottom(screenH) - top
		val cell = maxOf(HEADER_H, (height - (rows - 1) * GAP) / rows)
		return List(count) { i -> Rect(MARGIN + i % cols * (w + GAP), top + i / cols * (cell + GAP), w, cell) }
	}

	/**
	 * Room for a choice's value in a row of [room] pixels after the label's start: its own width, up to what the
	 * label leaves, but never cut below 60 % of the row while it needs that; the label takes the rest and is cut if it
	 * must (half and half would cut both "Hide sidebar" and "If covered" at width 120).
	 */
	@JvmStatic
	fun valueRoom(labelW: Int, valueW: Int, room: Int): Int =
		minOf(valueW, maxOf(room * 3 / 5, room - LABEL_GAP - labelW)).coerceAtLeast(0)

	/**
	 * Narrowest panel that shows every name of [modules] whole, and every value of a choice or slider beside its
	 * label ([width]: text width in GUI pixels). Header: name at [NAME_X], [NAME_PAD] after it.
	 * Module: name, [CHEVRON_GAP], chevron, [NAME_PAD]. Option: [INDENT], label, the control, [PAD].
	 */
	/**
	 * The end of [text] that fits in [room] pixels, cut from the left a whole character at a time (never half a surrogate
	 * pair); at least the last character, even if that alone is wider. The search box shows a long query this way.
	 */
	@JvmStatic
	fun tail(text: String, room: Int, width: ToIntFunction<String>): String {
		var from = 0
		while (from < text.length) {
			val rest = text.substring(from)
			val next = from + Character.charCount(text.codePointAt(from))
			if (width.applyAsInt(rest) <= room || next >= text.length) return rest
			from = next
		}
		return text
	}

	@JvmStatic
	fun need(title: String, modules: List<ClickModule>, width: ToIntFunction<String>): Int {
		var need = NAME_X + width.applyAsInt(title) + NAME_PAD
		for (m in modules) {
			val after = if (m.rows().isEmpty()) NAME_PAD else CHEVRON_GAP + CHEVRON_W + NAME_PAD
			need = maxOf(need, NAME_X + width.applyAsInt(m.title()) + after)
			for (r in m.rows()) {
				need = maxOf(need, INDENT + width.applyAsInt(r.spec().name()) + control(r.spec(), r.valueText(), width) + PAD)
			}
		}
		return need
	}

	/** Room an option's control takes right of its label, the gap included; [current]: its value's text now. */
	@JvmStatic
	internal fun control(spec: OptionSpec<*>, current: String, width: ToIntFunction<String>): Int = when (spec) {
		is OptionSpec.BoolOption -> CONTROL_GAP + SWITCH_W
		is OptionSpec.ColourOption -> CONTROL_GAP + SWATCH
		is OptionSpec.IntOption -> LABEL_GAP + width.applyAsInt(spec.unit()) +
			maxOf(width.applyAsInt(spec.format(spec.min())), width.applyAsInt(spec.format(spec.max())))
		else -> LABEL_GAP + CYCLE + choiceWidth(spec, current, width)
	}

	/**
	 * The slot a choice's value is centred in between its ‹ ›: the widest of its values, so the marks stay put as it turns
	 * over (a theme: the current name, as packs bring their own). [current]: its value's text now.
	 */
	@JvmStatic
	fun choiceWidth(spec: OptionSpec<*>, current: String, width: ToIntFunction<String>): Int =
		if (spec is OptionSpec.EnumOption<*>) widest(spec, width) else width.applyAsInt(current)

	private fun widest(e: OptionSpec.EnumOption<*>, width: ToIntFunction<String>): Int {
		// Every constant of the option's own enum is one of its values, so formatting it through OptionSpec<Any> is safe.
		@Suppress("UNCHECKED_CAST")
		val any = e as OptionSpec<Any>
		return e.type().enumConstants.maxOfOrNull { width.applyAsInt(any.format(it)) } ?: 0
	}

	/** Height of an option's row: a slider takes two lines, everything else one. */
	@JvmStatic
	fun rowHeight(spec: OptionSpec<*>): Int = if (spec is OptionSpec.IntOption) SLIDER_H else OPTION_H

	/** The reset mark's column, left of the label (only there while the option differs from its default). */
	@JvmStatic
	fun reset(row: Rect): Rect = Rect(row.x() + 1, row.y(), INDENT - 1, OPTION_H)

	/** A switch's box: at the right of the first line. */
	@JvmStatic
	fun switchBox(row: Rect): Rect = Rect(row.right() - PAD - SWITCH_W, row.y() + (OPTION_H - SWITCH_H) / 2, SWITCH_W, SWITCH_H)

	/** A slider's track: the second line, from the label's left edge to the row's right pad. */
	@JvmStatic
	fun track(row: Rect): Rect = Rect(row.x() + INDENT, row.y() + OPTION_H - 1, maxOf(1, row.w() - INDENT - PAD), TRACK_H)

	/** Left edge kept so the whole panel is on the screen. */
	@JvmStatic
	fun clampX(x: Int, w: Int, screenW: Int): Int = x.coerceIn(0, maxOf(0, screenW - w))

	/** Top edge kept so the header stays above the search box and on the screen. */
	@JvmStatic
	fun clampY(y: Int, screenH: Int): Int = y.coerceIn(0, maxOf(0, roomBottom(screenH) - HEADER_H))

	/** A panel's position as a [PanelPlace]. */
	@JvmStatic
	fun place(x: Int, y: Int, w: Int, screenW: Int, screenH: Int): PanelPlace {
		val roomX = screenW - w
		val roomY = roomBottom(screenH) - HEADER_H
		return PanelPlace(
			if (roomX <= 0) 0.0 else clampX(x, w, screenW).toDouble() / roomX,
			if (roomY <= 0) 0.0 else clampY(y, screenH).toDouble() / roomY,
		)
	}

	/** Left edge of a [PanelPlace] on this screen. */
	@JvmStatic
	fun x(place: PanelPlace, w: Int, screenW: Int): Int =
		clampX(Math.round(place.fx() * maxOf(0, screenW - w)).toInt(), w, screenW)

	/** Top edge of a [PanelPlace] on this screen. */
	@JvmStatic
	fun y(place: PanelPlace, screenH: Int): Int =
		clampY(Math.round(place.fy() * maxOf(0, roomBottom(screenH) - HEADER_H)).toInt(), screenH)
}
