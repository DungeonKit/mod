package dev.dungeonkit.ui.config

import dev.dungeonkit.core.hud.Rect

/**
 * Where the classic settings screen cuts its card list off, and which cards it draws at all. A card's hover glow reaches
 * [GLOW] px out of its box, so the cut leaves that much room above and to the left of the list (the top card's glow is not
 * shaved off); right and bottom end at the list.
 */
object ListClip {
	/** How far a card's glow reaches out of its box. */
	const val GLOW = 2

	/** The scissor for the cards. */
	@JvmStatic
	fun rect(list: Rect) = Rect(list.x() - GLOW, list.y() - GLOW, list.w() + GLOW, list.h() + GLOW)

	/** Whether any of a card with `box` (or its glow) shows inside [rect]: the rest are not drawn. */
	@JvmStatic
	fun shows(box: Rect, list: Rect) = box.bottom() >= list.y() - GLOW && box.y() <= list.bottom()
}
