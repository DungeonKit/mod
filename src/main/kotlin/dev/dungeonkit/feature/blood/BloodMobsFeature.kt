package dev.dungeonkit.feature.blood

import dev.dungeonkit.core.alerts.AlertSounds
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.alerts.SoundOut
import dev.dungeonkit.core.blood.BloodWait
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.config.AlertSample
import java.util.function.LongSupplier

/**
 * "Blood mobs ready": from the blood door opening, a "Blood 0:24" row on the Run overview counts down to when the Watcher's first mobs
 * can be hit ([BloodWait]), then says "Ready" until the room is cleared, and a soft `info` alert comes once. "Only as Mage" keeps both
 * for the player who usually camps blood; an unknown class counts as not Mage, so nothing is guessed. Draws no panel of its own: the row
 * is [bloodLeft], read by the Run overview.
 */
class BloodMobsFeature(
	config: Config, private val alerts: Alerts, private val sound: SoundOut?, private val now: LongSupplier,
) {
	companion object {
		const val ROW_KEY = "row"
		const val ALERT_KEY = "alert"
		const val MAGE_KEY = "only_mage"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("blood_mobs", "Blood mobs ready",
			"Counts down from the blood door opening to when the Watcher's first mobs can be hit.", Category.RUN_INFO, true,
			OptionSpec.bool(ROW_KEY, "Run overview row", "Shows the wait as a Blood row on the Run overview panel.", true),
			OptionSpec.bool(ALERT_KEY, "Alert", "Shows a title when the first blood mobs can be hit.", true),
			OptionSpec.bool(MAGE_KEY, "Only as Mage", "Keeps the row and the alert to runs where you play Mage, who usually camps blood.",
				true),
			AlertSounds.soundOption("the alert"), AlertSounds.volumeOption())

		const val TITLE = "Blood mobs ready"
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val wait = BloodWait()
	private var tick = 0L
	private var mage = false

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		mage = s?.localClass()?.orElse(null) == DungeonClass.MAGE
		wait.onState(s, tick)
	}

	/** Every client tick, with the tick count. The moment is taken even when nothing shows, so switching on later replays nothing. */
	fun onTick(tick: Long) {
		this.tick = tick
		if (!wait.ready(tick) || !shows() || !settings.options().bool(ALERT_KEY)) return
		alerts.show(Sigil.EYE, TITLE, null, Theme.TEXT_PRIMARY, Severity.INFO, now.asLong)
		AlertSounds.play(settings, sound, Severity.INFO)
	}

	/** Whole seconds until the mobs can be hit, 0 once they can, -1 while there is no row to show (read every frame: no boxing). */
	fun bloodLeft(): Int {
		if (!shows() || !settings.options().bool(ROW_KEY)) return -1
		val left = wait.left(tick)
		return if (left < 0) -1 else BloodWait.seconds(left)
	}

	private fun shows(): Boolean = settings.enabled() && (mage || !settings.options().bool(MAGE_KEY))

	/** Preview for the config screen, `null` while the alert is off. */
	fun alertSample(): AlertSample? =
		if (settings.options().bool(ALERT_KEY)) AlertSample(Sigil.EYE, TITLE, null, Theme.TEXT_PRIMARY, Severity.INFO) else null
}
