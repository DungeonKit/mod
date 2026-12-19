package dev.dungeonkit.ui.config

import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind

/**
 * Which control of the config screen has the keyboard focus, and which one is next (docs/DESIGN.md "Keyboard"). A stop is the
 * same [Hit] the mouse gets there, so a key does what a click does. [ConfigScreenModel] owns it and says what is shown.
 */
internal class ConfigFocus {
	/** The stop with the focus, or [Hit.NONE]. Java keeps `at()` and `set(..)`. */
	@get:JvmName("at")
	@set:JvmName("set")
	var at: Hit = Hit.NONE

	/** What was clicked last: Tab goes on from there while nothing has the focus. */
	private var origin: Hit = Hit.NONE

	/** Takes the focus away; the next Tab goes on from `origin`. */
	fun drop(origin: Hit) {
		at = Hit.NONE
		this.origin = origin
	}

	/** To the next (`dir` 1) or previous (-1) stop, round at the ends; `heads`: only from card to card. */
	fun move(dir: Int, heads: Boolean, sidebar: List<SidebarEntry>, cards: List<Card>, chosen: SidebarEntry?) {
		val stops = stops(sidebar, cards)
		val from = stops.indexOf(if (at != Hit.NONE) at else origin)
		if (from < 0) {
			at = start(dir, heads, stops, cards, chosen)
			return
		}
		var i = from
		do {
			i = Math.floorMod(i + dir, stops.size)
		} while (heads && !head(stops[i].kind()))
		at = stops[i]
	}

	/** Every stop in reading order. Built per key press, not per frame. */
	private fun stops(sidebar: List<SidebarEntry>, cards: List<Card>): List<Hit> = buildList {
		sidebar.forEach { add(entry(it)) }
		for (c in cards) {
			add(header(c))
			if (c.toggle != null) add(Hit(Kind.TOGGLE, c, null, null))
			if (!c.expandedNow) continue
			for (r in c.rows) {
				add(Hit(Kind.OPTION, c, r, null))
				if (!c.options.isDefault(r.spec.key())) add(Hit(Kind.OPTION_RESET, c, r, null))
			}
			if (c.moveHud != null) add(Hit(Kind.MOVE_HUD, c, null, null))
			val reset = Hit(Kind.FEATURE_RESET, c, null, null)
			// Just pressed, it has nothing left to do but keeps its place in the order.
			if (!c.isDefault() || at == reset || origin == reset) add(reset)
			if (c.testSound != null) add(Hit(Kind.TEST_SOUND, c, null, null))
		}
		add(Hit(Kind.EDIT_HUD, null, null, null))
		add(Hit(Kind.DONE, null, null, null))
	}

	/** After a layout: if what had the focus is gone, the nearest thing that is left of it has it now, or nothing. */
	fun settle(cards: List<Card>) {
		at = left(at, cards)
		origin = left(origin, cards)
	}

	/** What the brackets stand round, or `null` without focus. */
	fun rect(layout: ConfigLayout): Rect? {
		val c = at.card()
		return when (at.kind()) {
			Kind.SIDEBAR -> at.entry().rect.let {
				Rect(it.x() + ENTRY_INSET_X, it.y() + ENTRY_INSET_Y, it.w() - ENTRY_INSET_X * 2, it.h() - ENTRY_INSET_Y * 2)
			}
			Kind.CARD_HEADER -> c.header
			Kind.TOGGLE -> c.toggle
			Kind.OPTION -> at.row().switchRect ?: at.row().control
			Kind.OPTION_RESET -> at.row().reset
			Kind.FEATURE_RESET -> c.reset
			Kind.MOVE_HUD -> c.moveHud
			Kind.TEST_SOUND -> c.testSound
			Kind.EDIT_HUD -> layout.editHud
			Kind.DONE -> layout.done
			Kind.NONE, Kind.SEARCH, Kind.SEARCH_CLEAR, Kind.CARD, null -> null
		}
	}

	companion object {
		/** The brackets of a sidebar entry stand inside it: past its flame, before its sigil. */
		private const val ENTRY_INSET_X = 6
		private const val ENTRY_INSET_Y = 2

		@JvmStatic
		fun entry(e: SidebarEntry) = Hit(Kind.SIDEBAR, null, null, e)

		@JvmStatic
		fun header(c: Card) = Hit(Kind.CARD_HEADER, c, null, null)

		private fun head(k: Kind) = k == Kind.SIDEBAR || k == Kind.CARD_HEADER || k == Kind.EDIT_HUD || k == Kind.DONE

		private fun start(dir: Int, heads: Boolean, stops: List<Hit>, cards: List<Card>, chosen: SidebarEntry?): Hit = when {
			dir < 0 -> stops.last()
			(heads || chosen == null) && cards.isNotEmpty() -> header(cards[0])
			chosen == null -> stops[0]
			else -> entry(chosen)
		}

		/** `stop`, or what is left of it: its option, else its card, else nothing. */
		private fun left(stop: Hit, cards: List<Card>): Hit {
			val c = stop.card() ?: return stop
			if (c !in cards) return Hit.NONE
			return when (stop.kind()) {
				Kind.CARD_HEADER, Kind.TOGGLE -> stop
				Kind.CARD -> header(c)
				Kind.TEST_SOUND -> if (c.testSound == null) header(c) else stop
				Kind.OPTION_RESET -> when {
					!c.expandedNow -> header(c)
					c.options.isDefault(stop.row().spec.key()) -> Hit(Kind.OPTION, c, stop.row(), null)
					else -> stop
				}
				else -> if (c.expandedNow) stop else header(c)
			}
		}
	}
}
