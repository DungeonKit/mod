package dev.dungeonkit.ui.config

import dev.dungeonkit.core.hud.Rect

/**
 * Keeps the card at the top of the list where it was when the window changes size or font: a narrower window gives the theme
 * samples more rows and wraps the descriptions again, and without this every card below would slide away under a scrolled
 * list. With the keys leading the list follows the focus instead ([ConfigScreenModel] reveals it).
 */
internal class ScrollAnchor {
	private var card: Card? = null
	/** From the list's top to the card's top; negative when part of the card is scrolled away. */
	private var offset = 0

	/**
	 * Before the relayout: the first of `cards` whose top is in sight at `scroll`, else (one card fills the list) the one
	 * across the list's top; a card with only its last pixels left above would be no anchor. Their boxes were laid out at
	 * `laidAt`, which is not `scroll` when the wheel moved since.
	 */
	fun take(cards: List<Card>, list: Rect, laidAt: Int, scroll: Int) {
		val top = { c: Card -> c.box.y() - list.y() + laidAt }
		val laid = cards.filter { it.box != null }
		card = laid.firstOrNull { top(it) >= scroll && top(it) < scroll + list.h() }
			?: laid.firstOrNull { top(it) + it.box.h() > scroll }
		offset = card?.let { top(it) - scroll } ?: 0
	}

	/** After it (laid out at `scroll`): the scroll that puts that card back, or `scroll` without one. Once per [take]. */
	fun scroll(cards: List<Card>, list: Rect, scroll: Int): Int {
		val c = card ?: return scroll
		card = null
		return if (c in cards) c.box.y() - list.y() + scroll - offset else scroll
	}
}
