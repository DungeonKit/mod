package dev.dungeonkit.feature.puzzles

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.puzzle.PuzzleFails
import dev.dungeonkit.core.puzzle.PuzzleNews
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.config.ToastSample
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Puzzle fails": a `warning` toast "Quiz failed by Steve" / "First Draft resets it" when a puzzle fails, a quiet "Quiz is open
 * again" once it was reset, and (off by default) "Puzzles done" when the last one turns ✔. Toasts, not alerts: none of it has to
 * be acted on this second. The logic is [PuzzleFails], fed while the feature is off too, so switching on later replays nothing.
 *
 * @param width the text width in GUI pixels: a line longer than [LINE_MAX] drops its least needed words
 */
class PuzzleFailsFeature(
	config: Config, private val toasts: Toasts, private val now: LongSupplier, private val width: ToIntFunction<String>,
) {
	companion object {
		const val FAIL_KEY = "fail"
		const val OPEN_KEY = "open_again"
		const val DONE_KEY = "done"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("puzzle_fails", "Puzzle fails",
			"Shows a message when a puzzle fails, while an Architect's First Draft can still reset it.", Category.PUZZLES, true,
			OptionSpec.bool(FAIL_KEY, "Failed puzzle",
				"Names the puzzle that failed and who failed it, as the chat says.", true),
			OptionSpec.bool(OPEN_KEY, "Open again",
				"Tells the party when a failed puzzle was reset and can be solved again.", true),
			OptionSpec.bool(DONE_KEY, "Puzzles done",
				"Says so once the last puzzle of the run is solved.", false))

		const val DRAFT = "First Draft resets it"
		const val DONE = "Puzzles done"

		/** What a toast's line may take at GUI scale 4, where it stands right of the hotbar (docs/DESIGN.md "Toast"). */
		const val LINE_MAX = 128
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val fails = PuzzleFails()

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) = fails.onState(s).forEach(::show)

	/** A chat line without formatting. */
	fun onLine(plain: String) {
		fails.onLine(plain)?.let(::show)
	}

	private fun show(news: PuzzleNews) {
		if (!settings.enabled()) return
		val toast = toast(news) ?: return
		toasts.push(Sigil.PUZZLES, toast.title(), toast.body(), toast.colour(), now.asLong)
	}

	/** The toast for [news], whether or not its option is on; `null` when it is off. */
	private fun toast(news: PuzzleNews): ToastSample? {
		val key = when (news) {
			is PuzzleNews.Failed -> FAIL_KEY
			is PuzzleNews.OpenAgain -> OPEN_KEY
			PuzzleNews.AllDone -> DONE_KEY
		}
		if (!settings.options().bool(key)) return null
		return when (news) {
			is PuzzleNews.Failed -> {
				val blamed = news.player?.let { "${news.puzzle} failed by $it" }
				val title = blamed?.takeIf(::fits) ?: "${news.puzzle} failed"
				ToastSample(Sigil.PUZZLES, title, DRAFT, Theme.WARNING)
			}
			is PuzzleNews.OpenAgain -> {
				val whole = "${news.puzzle} is open again"
				if (fits(whole)) ToastSample(Sigil.PUZZLES, whole, null, Theme.TEXT_PRIMARY)
				else ToastSample(Sigil.PUZZLES, news.puzzle, "Open again", Theme.TEXT_PRIMARY)
			}
			PuzzleNews.AllDone -> ToastSample(Sigil.PUZZLES, DONE, null, Theme.TEXT_PRIMARY)
		}
	}

	private fun fits(line: String): Boolean = width.applyAsInt(line) <= LINE_MAX

	/** Preview for the config screen: the first toast whose option is on, also while the feature is off; `null` if none is. */
	fun toastSample(): ToastSample? =
		listOf(PuzzleNews.Failed("Quiz", "Steve"), PuzzleNews.OpenAgain("Quiz"), PuzzleNews.AllDone).firstNotNullOfOrNull(::toast)
}
