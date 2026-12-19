package dev.dungeonkit.ui.config

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.hud.Rect

/**
 * The held slider of a settings screen (the classic one and the ClickGUI): grabbed by the mouse on its track or moved by Left
 * and Right. While held the config is in a batch, so it saves once, on [release]. `O` is what the row belongs to (a card, a
 * module), whose options it changes.
 */
internal class SliderGrip<O : Any>(private val config: Config) {
	/** The slider held, or `null`. */
	var row: OptionRow? = null
		private set

	/** What [row] belongs to. */
	var owner: O? = null
		private set

	/** The track the mouse grabbed; `null` while the keys hold it. */
	var track: Rect? = null
		private set

	/** Held by Left and Right, not the mouse: let go when the key is. */
	var byKey = false
		private set

	/** Holds `row` of `owner`, ending a hold of another one first; `track` `null` means by key. Nothing if it holds `row` already. */
	fun hold(row: OptionRow, owner: O, track: Rect?) {
		if (this.row === row && this.track == track) return
		release()
		this.row = row
		this.owner = owner
		this.track = track
		byKey = track == null
		config.beginBatch()
	}

	/** Lets go: the config saves once now. Nothing if none is held. */
	fun release() {
		if (row == null) return
		row = null
		owner = null
		track = null
		byKey = false
		config.endBatch()
	}
}
