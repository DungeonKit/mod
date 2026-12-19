package dev.dungeonkit.gametest

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.SimpleContainer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.ItemStack
import java.nio.file.Files

/**
 * "Wanted items" after the score: two names typed with `/dk want` (one in quotes, one in another case), the list in the
 * chat (`<name>want-list`), then a reward chest with both and three other items, every built-in theme at GUI scales 4
 * and 2 (`<name>want-<theme>-s<scale>`). The list is emptied again at the end, so later parts start without it.
 * The chest's title, layout and items are synthetic (# synthetic: to capture with "Capture: menus").
 */
internal object WantedChests {
	private val THEMES = listOf("cryptlight", "orbit", "vigil", "competitive")
	private val WANTED = listOf("\"Necron's Handle\"", "recombobulator")
	private val ITEMS = mapOf(
		11 to ("stick" to "§5Necron's Handle"),
		12 to ("nether_star" to "§5Wither Essence §8x20"),
		13 to ("enchanted_book" to "§9Enchanted Book"),
		14 to ("player_head" to "§6Recombobulator 3000"),
		15 to ("bone" to "§9Enchanted Bone §8x3"),
	)

	@JvmStatic
	fun pictures(context: ClientGameTestContext, server: TestServerContext, name: String, theme: String) {
		for (w in WANTED) GameSteps.command(context, "dk want $w")
		val file = FabricLoader.getInstance().configDir.resolve("dungeonkit-wanted.json")
		val saved = Files.readString(file)
		check(saved.contains("Necron's Handle") && saved.contains("recombobulator")) { "Wanted file: $saved" }
		GameSteps.command(context, "dk want")
		context.setScreen { ChatScreen("", false) }
		context.waitTicks(GameSteps.SETTLE_TICKS)
		context.takeScreenshot("${name}want-list")
		context.setScreen { null }
		for (t in THEMES) {
			GameSteps.command(context, "dk set theme $t")
			open(context, server)
			for (scale in intArrayOf(4, 2)) {
				GameSteps.guiScale(context, scale)
				context.waitTicks(GameSteps.SETTLE_TICKS)
				context.takeScreenshot("${name}want-$t-s$scale")
			}
			GameSteps.guiScale(context, 4)
			context.getInput().pressKey(InputConstants.KEY_ESCAPE)
			context.waitForScreen(null)
			context.waitTicks(2)
		}
		GameSteps.command(context, "dk set theme $theme")
		GameSteps.command(context, "dk want remove Necron's Handle")
		GameSteps.command(context, "dk want remove Recombobulator")
		val emptied = Files.readString(file)
		check(!emptied.contains("Necron") && !emptied.contains("ecombobulator")) { "Wanted file after removing: $emptied" }
	}

	private fun item(id: String) = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id))

	private fun open(context: ClientGameTestContext, server: TestServerContext) {
		val chest = SimpleContainer(36)
		server.runOnServer<RuntimeException> { s ->
			for (i in 0 until 36) chest.setItem(i, ItemStack(item("black_stained_glass_pane")))
			for ((slot, it) in ITEMS) {
				chest.setItem(slot, ItemStack(item(it.first)).apply { set(DataComponents.CUSTOM_NAME, Component.literal(it.second)) })
			}
			s.playerList.players.first().openMenu(SimpleMenuProvider({ id, inv, _ ->
				ChestMenu(MenuType.GENERIC_9x4, id, inv, chest, 4)
			}, Component.literal("Bedrock Chest")))
		}
		context.waitFor { mc -> mc.gui.screen() != null && mc.player?.containerMenu is ChestMenu }
	}
}
