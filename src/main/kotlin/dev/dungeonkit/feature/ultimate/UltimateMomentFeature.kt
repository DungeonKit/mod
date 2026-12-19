package dev.dungeonkit.feature.ultimate

import dev.dungeonkit.core.alerts.AlertSounds
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.alerts.SoundOut
import dev.dungeonkit.core.alerts.Subtitle
import dev.dungeonkit.core.boss.UltimateMoment
import dev.dungeonkit.core.boss.UltimateMoments
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.config.AlertPreview
import dev.dungeonkit.ui.config.AlertSample
import java.util.function.LongSupplier

/**
 * "Ultimate moment": a soft `info` title "Use your ultimate" at the boss line where the player's class wants it, the reason under it
 * ("Maxor is enraged"). One toggle per [UltimateMoment]; which line is whose, and once a run, is [UltimateMoments]. Only a title: the
 * ability is never pressed. The bell sigil is its identity in [Alerts] (no other alert uses it), so it waits behind another
 * alert instead of replacing it.
 */
class UltimateMomentFeature(
	config: Config, private val alerts: Alerts, private val sound: SoundOut?, private val now: LongSupplier,
) {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("ultimate_moment", "Ultimate moment",
			"Shows a title at the boss line where your class should use its ultimate.", Category.BOSS, true,
			OptionSpec.bool(UltimateMoment.LIVID.key, "Livid's fight",
				"Alerts a Healer or Tank when Livid's fight starts (F5, M5).", true),
			OptionSpec.bool(UltimateMoment.SADAN.key, "Sadan's giants",
				"Alerts every class when Sadan sends out his giants (F6, M6).", true),
			OptionSpec.bool(UltimateMoment.MAXOR.key, "Maxor enraged",
				"Alerts a Healer when Maxor is enraged (F7, M7).", true),
			OptionSpec.bool(UltimateMoment.GOLDOR.key, "Goldor's fight",
				"Alerts a Healer or Tank when Goldor's fight starts after the terminals (F7, M7).", true),
			AlertSounds.soundOption("each alert"), AlertSounds.volumeOption())

		const val TITLE = "Use your ultimate"

		/** Shown on the settings card when no single moment is asked for: the first one a run on floor 7 has. */
		private val SAMPLE_ORDER = listOf(UltimateMoment.MAXOR, UltimateMoment.GOLDOR, UltimateMoment.LIVID, UltimateMoment.SADAN)

		private fun subtitle(m: UltimateMoment): Subtitle = Subtitle.detail(m.reason)
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val moments = UltimateMoments()

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) = moments.onState(s)

	/** A chat line or subtitle without formatting. The moment is taken even while it is off, so switching on later replays nothing. */
	fun onLine(plain: String) {
		val m = moments.onLine(plain) ?: return
		if (!settings.enabled() || !settings.options().bool(m.key)) return
		alerts.show(Sigil.ALERTS, TITLE, subtitle(m), Theme.TEXT_PRIMARY, Severity.INFO, now.asLong)
		AlertSounds.play(settings, sound, Severity.INFO)
	}

	/** Preview for the config screen: the moment [option] switches on, or the first that is on; `null` if none is. */
	fun alertSample(option: String?): AlertSample? {
		val m = SAMPLE_ORDER.firstOrNull { AlertPreview.shows(settings.options(), it.key, option) } ?: return null
		return AlertSample(Sigil.ALERTS, TITLE, subtitle(m), Theme.TEXT_PRIMARY, Severity.INFO)
	}
}
