package dev.dungeonkit.ui.hud

import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Tween
import dev.dungeonkit.ui.UiPrefs

/**
 * Our panels make way for the game's own overlays (General setting "Fade for Tab and F3"): while the player list key
 * is held they fade to [UNDER_PLAYER_LIST] in [Theme.MOTION_ENTER_MS] and come back when it is let go (at once with Reduce
 * motion); while the debug screen is open (F3, not the entries a player pinned to stay) they aren't drawn at all. Alerts and toasts aren't panels and stay. Logic only:
 * `mc.HudRenderer` reads the keys and passes them to [update] once a frame. Allocation-free.
 */
class StepAside(prefs: UiPrefs) {
	private val fade = Tween(prefs, Theme.MOTION_ENTER_MS, 0.0)

	/** Panels aren't drawn this frame. */
	var hidden = false
		private set

	/** Opacity every panel is multiplied by this frame. */
	var alpha = 1f
		private set

	/**
	 * @param on the setting
	 * @param playerList the player list key is held
	 * @param debugScreen the debug screen (F3) is up
	 */
	fun update(on: Boolean, playerList: Boolean, debugScreen: Boolean, nowMs: Long) {
		if (!on) {
			fade.snap(0.0)
			hidden = false
			alpha = 1f
			return
		}
		hidden = debugScreen
		alpha = 1f - (1f - UNDER_PLAYER_LIST) * fade.towards(playerList, nowMs)
	}

	companion object {
		/** Opacity of the panels while the player list is held. */
		const val UNDER_PLAYER_LIST = 0.25f
	}
}
