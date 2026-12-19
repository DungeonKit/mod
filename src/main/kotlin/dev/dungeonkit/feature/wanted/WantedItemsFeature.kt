package dev.dungeonkit.feature.wanted

import dev.dungeonkit.core.alerts.AlertSounds
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.alerts.SoundOut
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.wanted.SlotName
import dev.dungeonkit.core.wanted.WantedItems
import dev.dungeonkit.ui.SlotHighlight
import dev.dungeonkit.ui.Theme

/**
 * "Wanted items": in any open container an item whose name contains an entry of the player's list (`/dk want`) gets a
 * filled slot mark in gold (docs/DESIGN.md "Colour": "earned"), and the menu plays the soft info sound once. So the one chest that
 * mattered isn't closed unread. Only marks; never clicks or moves an item.
 *
 * @param sound where the sound goes; `null` for silent (tests)
 */
class WantedItemsFeature(config: Config, private val items: WantedItems, private val sound: SoundOut?) {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec("wanted_items", "Wanted items",
			"Marks the items on your /dk want list in any chest you open.", Category.RUN_INFO, true,
			listOf(AlertSounds.soundOption("a chest that holds one"), AlertSounds.volumeOption()))

		/** Good news with time to act: the soft note (docs/DESIGN.md "Sound"). */
		private val SEVERITY = Severity.INFO
	}

	private val settings: FeatureSettings = config.register(SPEC)

	fun enabled(): Boolean = settings.enabled()

	/** Whether an open container is looked at at all: off, or nothing on the list, costs nothing per frame. */
	fun wanted(): Boolean = enabled() && items.list.entries.isNotEmpty()

	/** A newly opened container; one [Menu] per screen, so the sound plays once per menu. */
	fun menu(): Menu = Menu()

	inner class Menu internal constructor() {
		private var rang = false

		/** The marks for the items the container holds now; the first time there are any, the sound. */
		fun marks(names: List<SlotName>): List<SlotHighlight> {
			if (!enabled()) return emptyList()
			val list = items.list
			val marks = names.filter { list.match(it.name) != null }
				.map { SlotHighlight(it.slot, Theme.GOLD, Theme.tint(Theme.GOLD)) }
			if (marks.isNotEmpty() && !rang) {
				rang = true
				AlertSounds.play(settings, sound, SEVERITY)
			}
			return marks
		}
	}
}
