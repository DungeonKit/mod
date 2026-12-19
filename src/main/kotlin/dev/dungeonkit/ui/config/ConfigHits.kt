package dev.dungeonkit.ui.config

import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit
import dev.dungeonkit.ui.config.ConfigScreenModel.Kind

/**
 * What a point of the classic settings screen is over, and the last answer: asking again for the same point with nothing changed
 * (the draw pass, then the tooltip) gives the same [Hit] without allocating. Cards only count inside the list.
 */
internal class ConfigHits(private val layout: ConfigLayout, private val sidebar: List<SidebarEntry>) {
	/** The point asked last. */
	var x = Double.NaN
		private set
	var y = Double.NaN
		private set
	private var version = -1

	/** The answer for ([x], [y]). */
	var last: Hit = Hit.NONE
		private set

	/** Whether [last] still answers (mx, my) at the model's `version`. */
	fun holds(mx: Double, my: Double, version: Int) = mx == x && my == y && version == this.version

	/** Works out what (mx, my) is over among `cards` (laid out at `version`) and keeps it as [last]. */
	fun find(mx: Double, my: Double, version: Int, searching: Boolean, cards: List<Card>): Hit {
		x = mx
		y = my
		this.version = version
		last = over(mx, my, searching, cards)
		return last
	}

	private fun over(mx: Double, my: Double, searching: Boolean, cards: List<Card>): Hit {
		if (searching && layout.searchClear.contains(mx, my)) return hit(Kind.SEARCH_CLEAR)
		if (layout.search.contains(mx, my)) return hit(Kind.SEARCH)
		if (layout.done.contains(mx, my)) return hit(Kind.DONE)
		if (layout.editHud.contains(mx, my)) return hit(Kind.EDIT_HUD)
		sidebar.firstOrNull { it.rect?.contains(mx, my) == true }?.let { return Hit(Kind.SIDEBAR, null, null, it) }
		if (!layout.list.contains(mx, my)) return Hit.NONE
		val c = cards.firstOrNull { it.box.contains(mx, my) } ?: return Hit.NONE
		if (c.toggle?.let { grow(it).contains(mx, my) } == true) return hit(Kind.TOGGLE, c)
		if (c.header.contains(mx, my)) return hit(Kind.CARD_HEADER, c)
		if (c.expandedNow && !c.clipping) {
			for (r in c.rows) {
				if (r.controlAt(mx, my)) return Hit(Kind.OPTION, c, r, null)
				if (r.reset.contains(mx, my) && !c.options.isDefault(r.spec.key())) return Hit(Kind.OPTION_RESET, c, r, null)
			}
			if (c.moveHud?.contains(mx, my) == true) return hit(Kind.MOVE_HUD, c)
			if (c.testSound?.contains(mx, my) == true) return hit(Kind.TEST_SOUND, c)
			if (c.reset?.contains(mx, my) == true && !c.isDefault()) return hit(Kind.FEATURE_RESET, c)
		}
		return hit(Kind.CARD, c)
	}

	private fun hit(kind: Kind, card: Card? = null) = Hit(kind, card, null, null)

	/** The switch's click area: the switch plus 2 px all round (it's small). */
	private fun grow(r: Rect) = Rect(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4)
}
