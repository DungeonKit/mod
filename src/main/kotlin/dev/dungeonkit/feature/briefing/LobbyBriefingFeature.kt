package dev.dungeonkit.feature.briefing

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.run.FinishedRun
import dev.dungeonkit.core.run.LobbyBriefing
import dev.dungeonkit.core.splits.Split
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.config.ToastSample
import java.util.function.LongSupplier

/**
 * "Lobby briefing": in a floor's lobby one toast, "F7 last 6:12, best 5:41" over "Most lost: Blood cleared", so the
 * run starts with what to do better in mind. A toast, not a panel row: Splits and Score aren't up in the lobby.
 * The logic is [LobbyBriefing], which is fed while the feature is off too, so turning it on mid-session knows the runs.
 */
class LobbyBriefingFeature(config: Config, bests: SplitBests, private val toasts: Toasts, private val now: LongSupplier) {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec("lobby_briefing", "Lobby briefing",
			"Shows your best time on the floor and how your last run there went while you wait in the lobby.",
			Category.RUN_INFO, true, listOf())

		/** Longer than a toast's usual 4 s: two lines to read while the party gets ready. */
		const val SHOW_MS = 8_000L

		/** The mod's own message, not a best or a failure (docs/DESIGN.md "Toast"). */
		private val COLOUR = Theme.ACCENT
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val briefing = LobbyBriefing { bests.of(it).get(Split.END) }

	fun enabled(): Boolean = settings.enabled()

	/** Each run that reached its score screen ([dev.dungeonkit.core.run.LastRun.Listener]). */
	fun ended(run: FinishedRun) = briefing.ended(run)

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		val b = briefing.onState(s) ?: return
		if (enabled()) toasts.push(Sigil.SPLITS, b.title, b.body, COLOUR, SHOW_MS, now.asLong)
	}

	/** Preview for the config screen. */
	fun toastSample(): ToastSample = ToastSample(Sigil.SPLITS, "F7 last 6:12, best 5:41", "Most lost: Blood cleared", COLOUR)
}
