package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.SelectionFrame
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Hit
import dev.dungeonkit.ui.clickgui.ClickGuiModel.Kind

/**
 * Which part of the ClickGUI has the keyboard focus, which one is next and where its brackets stand (docs/DESIGN.md
 * "ClickGUI"). A stop is the same [Hit] the mouse gets there, so a key does what a click does. [ClickGuiModel]
 * owns it and does the edits; this reads from the model what is shown (panels, folds, open modules, buttons).
 */
internal class ClickFocus(private val gui: ClickGuiModel) {
	/** The stop with the focus as last settled, or [Hit.NONE]; [current] settles it first. */
	var at: Hit = Hit.NONE
		private set

	/** What was clicked last: Tab goes on from there while nothing has the focus. */
	private var origin: Hit = Hit.NONE

	/** A key was used since the mouse last moved: the tooltip is the focus's, beside its brackets. */
	var keysLead = false

	/** Enter is down: a held key presses once, like a held mouse button. */
	var enterHeld = false

	/** Takes the focus away (a mouse press); the next Tab goes on from `origin`. */
	fun drop(origin: Hit) {
		at = Hit.NONE
		this.origin = origin
		keysLead = false
	}

	/**
	 * The stop with the focus; [Hit.NONE] for none. What the search, a fold or a closed module took away is given to what
	 * is left of it: an option's row after its reset was used, the module of a closed option row, the header of a folded
	 * panel, "Classic" when "Reset" goes; nothing when the panel went.
	 */
	fun current(): Hit {
		val s = settled(at)
		at = s
		return s
	}

	private fun settled(h: Hit): Hit {
		val p = h.panel
			?: return if (h.kind == Kind.RESET && gui.button(Kind.RESET) == null) Hit(Kind.CLASSIC, null, null, null) else h
		if (!gui.shows(p)) return Hit.NONE
		val m = h.module ?: return h
		if (p.folded || m !in p.shown) return Hit(Kind.HEADER, p, null, null)
		val r = h.row ?: return h
		if (!m.expanded) return Hit(Kind.MODULE, p, m, null)
		if (h.kind == Kind.OPTION_RESET && !m.changed(r)) return Hit(Kind.OPTION, p, m, r)
		return h
	}

	/**
	 * To the next (`dir` 1) or previous (-1) stop, round at the ends. `heads`: only headers, modules and buttons, past the
	 * option rows. Without focus or a clicked stop to go on from, the first (or, backwards, the last) stop.
	 */
	fun move(dir: Int, heads: Boolean) {
		current()
		val stops = stops()
		if (stops.isEmpty()) {
			at = Hit.NONE
			return
		}
		val from = stops.indexOf(if (at != Hit.NONE) at else origin)
		if (from < 0) {
			at = if (dir < 0) stops.last() else stops.first()
			return
		}
		var i = from
		do {
			i = Math.floorMod(i + dir, stops.size)
		} while (heads && !head(stops[i].kind) && i != from)
		at = stops[i]
	}

	/**
	 * Every stop in reading order: per shown panel (category order, the start layout's columns) its header, unless folded
	 * its shown modules, and in an open module each option row, followed by its reset while it differs from its default;
	 * then the buttons left to right. Built per key press, not per frame.
	 */
	fun stops(): List<Hit> {
		val out = ArrayList<Hit>()
		for (p in gui.panels()) {
			if (!gui.shows(p)) continue
			out += Hit(Kind.HEADER, p, null, null)
			if (p.folded) continue
			for (m in p.shown) {
				out += Hit(Kind.MODULE, p, m, null)
				if (!m.expanded) continue
				for (r in m.rows()) {
					out += Hit(Kind.OPTION, p, m, r)
					if (m.changed(r)) out += Hit(Kind.OPTION_RESET, p, m, r)
				}
			}
		}
		for (k in ClickGuiModel.BUTTONS) if (gui.button(k) != null) out += Hit(k, null, null, null)
		return out
	}

	/**
	 * What the brackets stand round, or `null` without focus: a header or a button whole, a module or option row inside
	 * the panel's edges ([INSET], so the brackets stay on the panel), an option's reset mark its column. A row may lie
	 * scrolled out of its panel's body; the screen clips to the panel.
	 */
	fun rect(): Rect? {
		val h = current()
		return when (h.kind) {
			Kind.HEADER -> h.panel?.header()?.let { Rect(it.x() + INSET, it.y() + INSET, it.w() - 2 * INSET, it.h() - 2 * INSET) }
			Kind.MODULE, Kind.OPTION -> row(h)?.let { Rect(it.x() + INSET, it.y(), it.w() - 2 * INSET, it.h()) }
			Kind.OPTION_RESET -> row(h)?.let {
				val mark = ClickGuiLayout.reset(it)
				Rect(mark.x() + INSET, mark.y(), maxOf(1, mark.w() - INSET), mark.h())
			}
			Kind.CLASSIC, Kind.HUD_EDITOR, Kind.RESET -> gui.button(h.kind)
			else -> null
		}
	}

	/** The module or option row a stop is on, or `null` (a header, a button, a row not drawn yet). */
	fun row(h: Hit): Rect? {
		val p = h.panel ?: return null
		val m = h.module ?: return null
		val r = h.row ?: return p.moduleRow(m)
		return p.optionRow(m, r)
	}

	companion object {
		/** A focused row's brackets stand this far inside the panel's edges, so they reach just to them. */
		const val INSET = SelectionFrame.OUT

		/** A stop Up and Down go to: anything but an option row and its reset. */
		fun head(k: Kind) = k != Kind.OPTION && k != Kind.OPTION_RESET
	}
}
