package dev.dungeonkit.gametest

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.network.chat.Component
import net.minecraft.world.SimpleContainer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * A Spirit Leap menu opened by the server as a real chest, with a head per teammate of the staged tab list (`Alex` is the
 * healer, `jeb_` dead with no class known): each known teammate's head carries their class letter and colour. Pictures
 * `<name>leap-<theme>-s<scale>` in every built-in theme, then the theme the run had is set again.
 * The layout and head names are synthetic (# synthetic: to capture with "Capture: menus"); the title is the one Hypixel uses.
 */
internal object LeapMenus {
	private val THEMES = listOf("cryptlight", "orbit", "vigil", "competitive")
	private val HEADS = mapOf(11 to "§bSteve", 12 to "§6Alex", 13 to "§a[VIP§6+§a] Notch", 14 to "§7jeb_", 15 to "§7Dinnerbone")

	@JvmStatic
	fun pictures(context: ClientGameTestContext, server: TestServerContext, name: String, theme: String) {
		for (t in THEMES) {
			GameSteps.command(context, "dk set theme $t")
			open(context, server)
			for (scale in intArrayOf(4, 2)) {
				GameSteps.guiScale(context, scale)
				context.waitTicks(GameSteps.SETTLE_TICKS)
				context.takeScreenshot("${name}leap-$t-s$scale")
			}
			GameSteps.guiScale(context, 4)
			context.getInput().pressKey(InputConstants.KEY_ESCAPE)
			context.waitForScreen(null)
			context.waitTicks(2)
		}
		GameSteps.command(context, "dk set theme $theme")
	}

	private fun open(context: ClientGameTestContext, server: TestServerContext) {
		val chest = SimpleContainer(36)
		server.runOnServer<RuntimeException> { s ->
			for (i in 0 until 36) chest.setItem(i, ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("black_stained_glass_pane"))))
			for ((slot, head) in HEADS) {
				chest.setItem(slot, ItemStack(Items.PLAYER_HEAD).apply { set(DataComponents.CUSTOM_NAME, Component.literal(head)) })
			}
			s.playerList.players.first().openMenu(SimpleMenuProvider({ id, inv, _ ->
				ChestMenu(MenuType.GENERIC_9x4, id, inv, chest, 4)
			}, Component.literal("Spirit Leap")))
		}
		context.waitFor { mc -> mc.gui.screen() != null && mc.player?.containerMenu is ChestMenu }
	}
}
