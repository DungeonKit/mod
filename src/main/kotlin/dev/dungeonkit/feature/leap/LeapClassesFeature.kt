package dev.dungeonkit.feature.leap

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.leap.LeapHead
import dev.dungeonkit.core.leap.LeapMenu
import dev.dungeonkit.core.party.PartyRoster
import dev.dungeonkit.ui.SlotHighlight
import dev.dungeonkit.ui.Theme

/**
 * "Spirit Leap classes": in the leap menu each teammate's head gets an outline in their class colour and the class letter
 * on the slot's plate, so the healer is found by letter, not by reading names mid-fight. Only marks; never clicks. Dead
 * teammates keep their letter (the roster remembers their class) with the fainter outline only: a leap to them fails.
 */
class LeapClassesFeature(config: Config) {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("leap_classes", "Spirit Leap classes",
			"Shows each teammate's class letter and colour on their head in the Spirit Leap menu.", Category.BOSS, true)

		/** How faint a dead teammate's outline is, as `SlotHighlight.ranked`'s "later". */
		private const val DEAD_ALPHA = 0.4f
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val roster = PartyRoster()
	private var fed: DungeonState? = null

	fun enabled(): Boolean = settings.enabled()

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		if (s == null || !s.inDungeon()) {
			roster.reset()
			fed = null
			return
		}
		fed?.let { if (RunBoundary.newRun(it, s)) roster.reset() }
		fed = s
		roster.update(s.party())
	}

	/** Whether a container with this title gets marks at all. */
	fun wants(title: String): Boolean = enabled() && LeapMenu.isMenu(title)

	/** The marks for the heads the menu shows now; empty while the heads haven't loaded. */
	fun marks(heads: List<LeapHead>): List<SlotHighlight> {
		if (!enabled()) return emptyList()
		return LeapMenu.marks(heads, roster.party()).map { m ->
			val colour = Theme.classColour(m.dungeonClass)
			if (m.dead) SlotHighlight(m.slot, Theme.fade(colour, DEAD_ALPHA), 0, m.dungeonClass.letter())
			else SlotHighlight(m.slot, colour, Theme.tint(colour), m.dungeonClass.letter())
		}
	}
}
