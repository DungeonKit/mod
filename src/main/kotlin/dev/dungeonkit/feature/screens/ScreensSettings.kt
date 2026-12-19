package dev.dungeonkit.feature.screens

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec

/**
 * "Minecraft screens" (docs/DESIGN.md "Themed screens"): whether the game's own screens are drawn in the theme, each screen
 * and each piece on its own. Draws nothing by itself; `mc.screens.ScreenSkin` asks it. They are cards and `/dk set` keys
 * like any other option.
 */
class ScreensSettings(config: Config) {
	companion object {
		const val TITLE = "title"
		const val BUTTONS = "buttons"
		const val BACKDROP = "backdrop"
		const val ANIMATED_BACKDROP = "animatedBackdrop"
		const val WORDMARK = "wordmark"
		const val PAUSE = "pause"
		const val DK_ROW = "dkRow"
		const val CONTAINERS = "containers"
		const val HIDE_FILLER = "hideFiller"
		const val TOOLTIPS = "tooltips"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("screens", "Minecraft screens",
			"Draws the game's own screens in the theme: title screen, pause menu, buttons and more; off leaves them as they come.",
			Category.GENERAL, true,
			OptionSpec.bool(TITLE, "Title screen", "Shows the title screen in the theme, with every button where the game puts it.", true),
			OptionSpec.bool(BUTTONS, "Button style", "Draws buttons on themed screens in the theme; they click as before.", true),
			OptionSpec.bool(BACKDROP, "Backdrop", "Puts the theme's backdrop behind the title screen in place of the panorama.", true),
			OptionSpec.bool(ANIMATED_BACKDROP, "Animated backdrop", "Lets the backdrop move a little; Reduce motion holds it still.", true),
			OptionSpec.bool(WORDMARK, "Wordmark", "Shows the DungeonKit name under the Minecraft logo.", true),
			OptionSpec.bool(PAUSE, "Pause menu", "Puts the pause menu's buttons in a window in the theme, where the game puts them.", true),
			OptionSpec.bool(DK_ROW, "DungeonKit row", "Adds \"DungeonKit\" and \"HUD editor\" buttons under the pause menu's own.", true),
			OptionSpec.bool(CONTAINERS, "Containers", "Draws chests, Hypixel's menus and other containers in the theme; slots stay where they are.", true),
			OptionSpec.bool(HIDE_FILLER, "Hide filler panes", "Leaves out the blank glass panes round a Hypixel menu's buttons; they still click as before.", true),
			OptionSpec.bool(TOOLTIPS, "Tooltips", "Draws item tooltips on themed screens in the theme; their text keeps its colours.", true))
	}

	private val settings: FeatureSettings = config.register(SPEC)

	fun enabled(): Boolean = settings.enabled()

	fun title(): Boolean = settings.options().bool(TITLE)

	fun buttons(): Boolean = settings.options().bool(BUTTONS)

	fun backdrop(): Boolean = settings.options().bool(BACKDROP)

	fun animatedBackdrop(): Boolean = settings.options().bool(ANIMATED_BACKDROP)

	fun wordmark(): Boolean = settings.options().bool(WORDMARK)

	fun pause(): Boolean = settings.options().bool(PAUSE)

	fun dkRow(): Boolean = settings.options().bool(DK_ROW)

	fun containers(): Boolean = settings.options().bool(CONTAINERS)

	fun hideFiller(): Boolean = settings.options().bool(HIDE_FILLER)

	fun tooltips(): Boolean = settings.options().bool(TOOLTIPS)
}
