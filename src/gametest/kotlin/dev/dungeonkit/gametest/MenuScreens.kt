package dev.dungeonkit.gametest

import com.mojang.blaze3d.platform.InputConstants
import dev.dungeonkit.DungeonKit
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.mc.screens.ScreenSkin
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractSelectionList
import net.minecraft.client.gui.screens.DirectJoinServerScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.options.LanguageSelectScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.gui.screens.options.VideoSettingsScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import net.minecraft.client.multiplayer.ServerData

/**
 * The screens the title leads to, opened from the title with no world loaded: `menu-<screen>-<theme>-s<scale>`.
 * Every screen in Cryptlight and Orbit at GUI scale 4; the world list, the server list and the options (each group's engraved
 * motif) in Cryptlight, Orbit and Vigil at 4 and 2, Competitive (plain) the world list only. Fewer pictures than before for the time it takes. The world list gets a click on its first row (a selected and
 * hovered row in the picture), the option and language lists the mouse over theirs. Fails if a screen isn't themed (all but Competitive: backdrop) or its drawing
 * fell back to vanilla.
 */
object MenuScreens {
	private val THEMES = listOf("cryptlight", "orbit", "vigil", "competitive")

	/** [everywhere]: pictured in every theme at both scales, the rest in the slab themes at 4 only. */
	private class Menu(val picture: String, val mouse: Mouse, val everywhere: Boolean = false, val open: (Minecraft, Screen) -> Unit)

	/** Where the mouse goes: a click on the first row (a world: only selects it), only over it, or nowhere. */
	private enum class Mouse { CLICK, HOVER, NONE }

	private val MENUS = listOf(
		Menu("worlds", Mouse.CLICK, true) { mc, title -> mc.gui.setScreen(SelectWorldScreen(title)) },
		Menu("create-world", Mouse.NONE) { mc, title -> CreateWorldScreen.openFresh(mc) { mc.gui.setScreen(title) } },
		Menu("servers", Mouse.NONE, true) { mc, title -> mc.gui.setScreen(JoinMultiplayerScreen(title)) },
		Menu("direct-connect", Mouse.NONE) { mc, title ->
			mc.gui.setScreen(DirectJoinServerScreen(title, { mc.gui.setScreen(title) }, ServerData("", "", ServerData.Type.OTHER)))
		},
		Menu("options", Mouse.NONE, true) { mc, title -> mc.gui.setScreen(OptionsScreen(title, mc.options)) },
		Menu("video", Mouse.HOVER) { mc, title -> mc.gui.setScreen(VideoSettingsScreen(title, mc, mc.options)) },
		Menu("language", Mouse.HOVER) { mc, title -> mc.gui.setScreen(LanguageSelectScreen(title, mc.options, mc.languageManager)) },
	)

	fun pictures(context: ClientGameTestContext) {
		context.waitForScreen(TitleScreen::class.java)
		for (t in THEMES) {
			context.runOnClient<RuntimeException> { DungeonKit.CONFIG.global().set(Config.THEME, t) }
			for (m in MENUS) {
				val scales = when {
					t == "competitive" && m.picture != "worlds" -> continue
					m.everywhere -> intArrayOf(4, 2)
					t == "cryptlight" || t == "orbit" -> intArrayOf(4)
					else -> continue
				}
				for (scale in scales) {
					GameSteps.guiScale(context, scale)
					context.runOnClient<RuntimeException> { mc -> m.open(mc, mc.gui.screen()!!) }
					context.waitTicks(3)
					if (m.mouse != Mouse.NONE) firstRow(context, m.mouse == Mouse.CLICK)
					context.waitTicks(GameSteps.SETTLE_TICKS)
					val name = context.computeOnClient<String, RuntimeException> { mc -> mc.gui.screen()?.javaClass?.simpleName ?: "none" }
					GameSteps.check(context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.menu(mc.gui.screen()) },
						"$name (${m.picture}) isn't themed in $t")
					GameSteps.check(t == "competitive" ||
						context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.menuBackdrop(mc.gui.screen()) },
						"$name has no themed backdrop in $t")
					context.takeScreenshot("menu-${m.picture}-$t-s$scale")
					GameSteps.check(!context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.hasFailed(mc.gui.screen()!!.javaClass) },
						"The themed $name failed in $t")
					context.getInput().setCursorPos(0.0, 0.0)
					context.runOnClient<RuntimeException> { mc -> mc.gui.setScreen(TitleScreen()) }
					context.waitForScreen(TitleScreen::class.java)
				}
			}
		}
		GameSteps.guiScale(context, 4)
		context.runOnClient<RuntimeException> { DungeonKit.CONFIG.global().set(Config.THEME, "cryptlight") }
	}

	/** The mouse on the first row of the screen's list, and with [click] a real click on it (the row selected). */
	private fun firstRow(context: ClientGameTestContext, click: Boolean) {
		val at = context.computeOnClient<DoubleArray?, RuntimeException> { mc ->
			val list = mc.gui.screen()?.children()?.firstOrNull { it is AbstractSelectionList<*> } as AbstractSelectionList<*>?
			list?.let {
				val scale = mc.window.guiScale
				doubleArrayOf((it.x + it.width / 2.0) * scale, (it.y + 12.0) * scale)
			}
		} ?: return
		context.getInput().setCursorPos(at[0], at[1])
		context.waitTick()
		if (click) context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT)
	}
}
