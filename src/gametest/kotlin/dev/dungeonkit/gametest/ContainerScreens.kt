package dev.dungeonkit.gametest

import com.mojang.blaze3d.platform.InputConstants
import dev.dungeonkit.mc.screens.ScreenSkin
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.AnvilScreen
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.inventory.MerchantScreen
import net.minecraft.client.gui.screens.inventory.SmithingScreen
import net.minecraft.client.gui.screens.inventory.StonecutterScreen
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.SimpleContainer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.AnvilMenu
import net.minecraft.world.inventory.BlastFurnaceMenu
import net.minecraft.world.inventory.BrewingStandMenu
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.CraftingMenu
import net.minecraft.world.inventory.DispenserMenu
import net.minecraft.world.inventory.EnchantmentMenu
import net.minecraft.world.inventory.FurnaceMenu
import net.minecraft.world.inventory.GrindstoneMenu
import net.minecraft.world.inventory.HopperMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.MerchantMenu
import net.minecraft.world.inventory.SmithingMenu
import net.minecraft.world.inventory.ShulkerBoxMenu
import net.minecraft.world.inventory.SimpleContainerData
import net.minecraft.world.inventory.SmokerMenu
import net.minecraft.world.inventory.StonecutterMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.trading.ItemCost
import net.minecraft.world.item.trading.MerchantOffer
import net.minecraft.world.item.trading.MerchantOffers
import net.minecraft.world.entity.npc.ClientSideMerchant
import java.util.Optional

/**
 * The themed chest-like containers: Hypixel's menus by their real titles, with blank-named filler panes round a
 * few typical buttons, then a plain 3-row chest, a shulker box, a hopper and a dispenser; every built-in theme at GUI scales 4
 * and 2 (`chest-<name>-<theme>-s<scale>`). "Bedrock Chest" holds a wanted item (`/dk want`), so the picture shows our slot
 * marks still drawn over the themed cells. SkyBlock Menu and Bedrock Chest are also shot with the mouse on an item (the themed
 * tooltip) and on a filler pane (nothing), and the player's inventory follows each theme's menus (`inventory-<theme>-s<scale>`).
 * Then the machines: crafting table with a recipe laid in, furnace, smoker and blast furnace lit and half done, and a
 * brewing stand mid-brew with fuel, `machine-<name>-<theme>-s<scale>` (scale 2 in Cryptlight only).
 * Fails if a container isn't themed or its drawing, or a tooltip's, fell back to vanilla.
 * The titles are Hypixel's; the layouts and items are synthetic (# synthetic: to capture with "Capture: menus").
 */
internal object ContainerScreens {
	private val THEMES = listOf("cryptlight", "orbit", "vigil", "competitive")

	private enum class Kind { CHEST, SHULKER, HOPPER, DISPENSER }

	/** A menu to stage: [rows] of nine (chests), filler panes of [filler] ("" for none) in every slot not in [items]. */
	private class Staged(val picture: String, val title: String, val kind: Kind, val rows: Int, val filler: String,
		val items: Map<Int, Pair<String, String>>, val tooltip: Int? = null)

	private const val BLACK = "black_stained_glass_pane"
	private const val GREY = "gray_stained_glass_pane"

	private val MENUS = listOf(
		Staged("skyblock-menu", "SkyBlock Menu", Kind.CHEST, 6, BLACK, mapOf(
			13 to ("player_head" to "§aYour SkyBlock Profile"), 19 to ("diamond_sword" to "§aYour Skills"),
			20 to ("painting" to "§aCollections"), 21 to ("book" to "§aRecipe Book"), 22 to ("experience_bottle" to "§aSkyBlock Leveling"),
			23 to ("writable_book" to "§aQuest Log"), 24 to ("clock" to "§aCalendar and Events"), 25 to ("ender_chest" to "§aStorage"),
			29 to ("bone" to "§aPets"), 30 to ("crafting_table" to "§aCrafting Table"), 31 to ("leather_chestplate" to "§aWardrobe"),
			32 to ("player_head" to "§aPersonal Bank"), 33 to ("ender_pearl" to "§bFast Travel"), 48 to ("name_tag" to "§aProfile Management"),
			49 to ("barrier" to "§cClose"), 50 to ("redstone_torch" to "§aSettings")), tooltip = 19),
		Staged("storage", "Storage", Kind.CHEST, 6, BLACK, mapOf(
			4 to ("ender_chest" to "§aEnder Chest"),
			10 to ("purple_stained_glass_pane" to "§aEnder Chest Page 1"), 11 to ("purple_stained_glass_pane" to "§aEnder Chest Page 2"),
			12 to ("purple_stained_glass_pane" to "§aEnder Chest Page 3"), 13 to ("gray_dye" to "§cLocked Page"),
			22 to ("chest" to "§aBackpack Slots"),
			27 to ("player_head" to "§aGreater Backpack"), 28 to ("player_head" to "§aJumbo Backpack"), 29 to ("brown_stained_glass_pane" to "§eEmpty Backpack Slot"),
			48 to ("arrow" to "§aGo Back"), 49 to ("barrier" to "§cClose"))),
		Staged("party-finder", "Party Finder", Kind.CHEST, 6, GREY, mapOf(
			10 to ("player_head" to "§aSkyblockPro's Party"), 11 to ("player_head" to "§aMageMain's Party"), 12 to ("player_head" to "§aTankyBoi's Party"),
			13 to ("player_head" to "§aArchery's Party"),
			45 to ("emerald_block" to "§aRefresh"), 46 to ("redstone_block" to "§cFloor: Floor VII"), 48 to ("arrow" to "§aGo Back"),
			49 to ("barrier" to "§cClose"), 50 to ("nether_star" to "§aCreate Party"), 53 to ("book" to "§aSettings"))),
		Staged("croesus", "Croesus", Kind.CHEST, 6, BLACK, mapOf(
			10 to ("chest" to "§aThe Catacombs - Floor VII"), 11 to ("chest" to "§aThe Catacombs - Floor VII"),
			12 to ("chest" to "§cMaster Mode The Catacombs - Floor VII"), 13 to ("chest" to "§aThe Catacombs - Floor VI"),
			49 to ("barrier" to "§cClose"), 50 to ("bone" to "§aKismet Feather"))),
		Staged("auctions", "Auctions Browser", Kind.CHEST, 6, GREY, mapOf(
			0 to ("golden_sword" to "§6Weapons"), 9 to ("diamond_chestplate" to "§bArmor"), 18 to ("glowstone_dust" to "§2Accessories"),
			27 to ("apple" to "§cConsumables"), 36 to ("grass_block" to "§eBlocks"), 45 to ("stick" to "§dTools & Misc"),
			11 to ("diamond_sword" to "§6Hyperion"), 12 to ("bow" to "§5Juju Shortbow"), 13 to ("player_head" to "§6Wither Goggles"),
			14 to ("stick" to "§5Necron's Handle"), 15 to ("bone" to "§6Bonzo's Staff"), 16 to ("golden_hoe" to "§9Midas Staff"),
			20 to ("leather_boots" to "§6Storm's Boots"), 21 to ("nether_star" to "§5Wither Catalyst"),
			47 to ("oak_sign" to "§aSearch"), 48 to ("arrow" to "§aGo Back"), 49 to ("barrier" to "§cClose"), 50 to ("hopper" to "§aSort"),
			53 to ("arrow" to "§aNext Page"))),
		Staged("bazaar", "Bazaar ➜ Farming", Kind.CHEST, 6, GREY, mapOf(
			0 to ("golden_hoe" to "§eFarming"), 9 to ("diamond_pickaxe" to "§bMining"), 18 to ("iron_sword" to "§cCombat"),
			27 to ("fishing_rod" to "§6Woods & Fishes"), 36 to ("enchanting_table" to "§dOddities"),
			11 to ("wheat" to "§aWheat & Seeds"), 12 to ("carrot" to "§aCarrot"), 13 to ("potato" to "§aPotato"), 14 to ("pumpkin" to "§aPumpkin"),
			15 to ("melon_slice" to "§aMelon"), 20 to ("brown_mushroom" to "§aMushrooms"), 21 to ("cocoa_beans" to "§aCocoa Beans"),
			22 to ("cactus" to "§aCactus"), 23 to ("sugar_cane" to "§aSugar Cane"), 24 to ("nether_wart" to "§aNether Wart"),
			47 to ("oak_sign" to "§aSearch"), 49 to ("barrier" to "§cClose"), 50 to ("book" to "§aManage Orders"))),
		Staged("wardrobe", "Wardrobe (1/2)", Kind.CHEST, 6, BLACK, mapOf(
			0 to ("player_head" to "§6Necron's Helmet"), 9 to ("leather_chestplate" to "§6Necron's Chestplate"),
			18 to ("leather_leggings" to "§6Necron's Leggings"), 27 to ("leather_boots" to "§6Necron's Boots"),
			1 to ("player_head" to "§6Storm's Helmet"), 10 to ("leather_chestplate" to "§6Storm's Chestplate"),
			19 to ("leather_leggings" to "§6Storm's Leggings"), 28 to ("leather_boots" to "§6Storm's Boots"),
			2 to ("red_stained_glass_pane" to "§7Slot 3: Helmet"), 11 to ("red_stained_glass_pane" to "§7Slot 3: Chestplate"),
			20 to ("red_stained_glass_pane" to "§7Slot 3: Leggings"), 29 to ("red_stained_glass_pane" to "§7Slot 3: Boots"),
			36 to ("lime_dye" to "§7Slot 1: §aEquipped"), 37 to ("pink_dye" to "§7Slot 2: §aReady"), 38 to ("gray_dye" to "§7Slot 3: §cEmpty"),
			48 to ("arrow" to "§aGo Back"), 49 to ("barrier" to "§cClose"), 53 to ("arrow" to "§aNext Page"))),
		Staged("pets", "Pets (1/3)", Kind.CHEST, 6, BLACK, mapOf(
			4 to ("bone" to "§aPets"),
			10 to ("player_head" to "§7[Lvl 100] §6Golden Dragon"), 11 to ("player_head" to "§7[Lvl 100] §6Ender Dragon"),
			12 to ("player_head" to "§7[Lvl 100] §dSpirit"), 13 to ("player_head" to "§7[Lvl 87] §6Black Cat"),
			14 to ("player_head" to "§7[Lvl 100] §6Baby Yeti"), 15 to ("player_head" to "§7[Lvl 100] §5Enderman"),
			16 to ("player_head" to "§7[Lvl 62] §9Sheep"), 19 to ("player_head" to "§7[Lvl 100] §6Wither Skeleton"),
			47 to ("arrow" to "§aPrevious Page"), 48 to ("arrow" to "§aGo Back"), 49 to ("barrier" to "§cClose"),
			50 to ("stone_button" to "§aConvert Pet to an Item"), 53 to ("arrow" to "§aNext Page"))),
		Staged("bedrock-chest", "Bedrock Chest", Kind.CHEST, 4, BLACK, mapOf(
			11 to ("stick" to "§5Necron's Handle"), 12 to ("nether_star" to "§5Wither Essence §8x20"),
			13 to ("enchanted_book" to "§9Enchanted Book"), 15 to ("bone" to "§9Enchanted Bone §8x3"),
			31 to ("chest" to "§aOpen Reward Chest")), tooltip = 11),
		Staged("chest", "Chest", Kind.CHEST, 3, "", mapOf(
			0 to ("oak_log" to ""), 1 to ("cobblestone" to ""), 4 to ("torch" to ""), 9 to ("iron_ingot" to ""), 13 to ("bread" to ""),
			22 to ("diamond" to ""))),
		Staged("shulker", "Shulker Box", Kind.SHULKER, 3, "", mapOf(
			0 to ("ender_pearl" to ""), 1 to ("golden_apple" to ""), 10 to ("arrow" to ""), 26 to ("firework_rocket" to ""))),
		Staged("hopper", "Item Hopper", Kind.HOPPER, 1, "", mapOf(0 to ("redstone" to ""), 2 to ("iron_ingot" to ""))),
		Staged("dispenser", "Dispenser", Kind.DISPENSER, 3, "", mapOf(0 to ("arrow" to ""), 4 to ("water_bucket" to ""), 8 to ("fire_charge" to ""))),
	)

	@JvmStatic
	fun pictures(context: ClientGameTestContext, server: TestServerContext) {
		GameSteps.command(context, "dk want \"Necron's Handle\"")
		server.runOnServer<RuntimeException> { s ->
			val inv = s.playerList.players.first().inventory
			listOf("diamond_sword", "bow", "ender_pearl", "golden_apple", "", "", "", "", "compass").forEachIndexed { i, id ->
				if (id.isNotEmpty()) inv.setItem(i, ItemStack(item(id)))
			}
			inv.setItem(9, ItemStack(item("arrow"), 64))
			inv.setItem(20, ItemStack(item("tnt"), 16))
		}
		val mode = server.computeOnServer<String, RuntimeException> { s -> s.playerList.players.first().gameMode().name.lowercase() }
		server.runCommand("gamemode survival @p")
		for (t in THEMES) {
			GameSteps.command(context, "dk set theme $t")
			for (m in MENUS) {
				// Hypixel's menus share one frame: only in Cryptlight and Orbit, to keep the part under its time limit.
				if (m.filler.isNotEmpty() && t != "cryptlight" && t != "orbit") continue
				open(context, server, m)
				// Hypixel's menus share one frame: at scale 2 only SkyBlock Menu in Cryptlight, to keep the part under its time limit.
				val scales = if (m.filler.isEmpty() || (t == "cryptlight" && m.picture == "skyblock-menu")) intArrayOf(4, 2) else intArrayOf(4)
				for (scale in scales) {
					GameSteps.guiScale(context, scale)
					context.waitTicks(3)
					GameSteps.check(context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.container(mc.gui.screen()) }, "${m.title} isn't themed in $t")
					context.takeScreenshot("chest-${m.picture}-$t-s$scale")
				}
				// Tooltips only in Cryptlight: the other themes' are in the run part's pictures, and the part has a time limit.
				if (t == "cryptlight") m.tooltip?.let { tooltips(context, m.picture, t, it, m.filler.isNotEmpty()) }
				closes(context, m.title, t)
			}
			inventory(context, t)
			// The other containers only in the slab themes (Vigil's and Competitive's are in docs/screens), to keep
			// the part under its time limit now that the menus are pictured at both scales.
			if (t != "cryptlight" && t != "orbit") continue
			for (m in Machine.entries) machine(context, server, m, t)
			anvil(context, server, t, error = false)
			if (t == "cryptlight") anvil(context, server, t, error = true)
			enchanting(context, server, t)
			smithing(context, server, t, error = false)
			if (t == "cryptlight") smithing(context, server, t, error = true)
			villager(context, server, t, outOfStock = false)
			if (t == "cryptlight") villager(context, server, t, outOfStock = true)
			grindstone(context, server, t, error = false)
			if (t == "cryptlight") grindstone(context, server, t, error = true)
			stonecutter(context, server, t)
		}
		server.runCommand("xp set @p 0 levels")
		server.runCommand("gamemode $mode @p")
		GameSteps.guiScale(context, 4)
		GameSteps.command(context, "dk set theme cryptlight")
		GameSteps.command(context, "dk want remove Necron's Handle")
	}

	/**
	 * The mouse on the container's slot [slot] (a real item: the tooltip in the theme), `tip-<name>-<theme>-s<scale>`, and, when
	 * the menu has filler, on the filler pane in slot 0 (nothing shows), `tip-<name>-filler-<theme>-s<scale>`.
	 */
	private fun tooltips(context: ClientGameTestContext, name: String, theme: String, slot: Int, filler: Boolean) {
		for (scale in intArrayOf(4, 2)) {
			GameSteps.guiScale(context, scale)
			mouseOn(context, slot)
			context.takeScreenshot("tip-$name-$theme-s$scale")
			if (filler) {
				mouseOn(context, 0)
				context.takeScreenshot("tip-$name-filler-$theme-s$scale")
			}
		}
		context.getInput().setCursorPos(0.0, 0.0)
		GameSteps.guiScale(context, 4)
	}

	/**
	 * The player's inventory (survival, so the game doesn't swap in the creative one) at scales 4 and 2,
	 * `inventory-<theme>-s<scale>`, then the mouse on the sword in the hotbar, `inventory-tip-<theme>-s4`.
	 */
	private fun inventory(context: ClientGameTestContext, theme: String) {
		context.runOnClient<RuntimeException> { mc -> mc.gui.setScreen(InventoryScreen(mc.player!!)) }
		context.waitForScreen(InventoryScreen::class.java)
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		for (scale in intArrayOf(4, 2)) {
			GameSteps.guiScale(context, scale)
			context.waitTicks(3)
			GameSteps.check(context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.container(mc.gui.screen()) }, "The inventory isn't themed in $theme")
			context.takeScreenshot("inventory-$theme-s$scale")
		}
		// The hotbar tooltip at scale 4 only, to keep the part under its time limit.
		GameSteps.guiScale(context, 4)
		mouseOn(context, HOTBAR_FIRST)
		context.takeScreenshot("inventory-tip-$theme-s4")
		context.getInput().setCursorPos(0.0, 0.0)
		GameSteps.guiScale(context, 4)
		closes(context, "inventory", theme)
	}

	/** The inventory menu's first hotbar slot (the sword). */
	private const val HOTBAR_FIRST = 36

	/** Puts the mouse on the middle of the open container's slot [index] and lets the tooltip come up. */
	private fun mouseOn(context: ClientGameTestContext, index: Int) {
		val at = context.computeOnClient<DoubleArray, RuntimeException> { mc ->
			val screen = mc.gui.screen() as AbstractContainerScreen<*>
			val slot = screen.menu.slots[index]
			val scale = mc.window.guiScale.toDouble()
			doubleArrayOf((pos(screen, "leftPos") + slot.x + 8) * scale, (pos(screen, "topPos") + slot.y + 8) * scale)
		}
		context.getInput().setCursorPos(at[0], at[1])
		context.waitTicks(3)
	}

	private fun pos(screen: AbstractContainerScreen<*>, field: String): Int =
		AbstractContainerScreen::class.java.getDeclaredField(field).apply { isAccessible = true }.getInt(screen)

	/** Fails if drawing the open container in the theme fell back to vanilla; then closes it with Esc. */
	private fun closes(context: ClientGameTestContext, what: String, theme: String) {
		val failed = context.computeOnClient<Boolean, RuntimeException> { mc -> mc.gui.screen()?.let { ScreenSkin.hasFailed(it.javaClass) } ?: true }
		GameSteps.check(!failed, "The themed $what failed in $theme")
		GameSteps.check(!context.computeOnClient<Boolean, RuntimeException> { ScreenSkin.hasFailed(TooltipRenderUtil::class.java) }, "Themed tooltips failed in $theme")
		context.getInput().pressKey(InputConstants.KEY_ESCAPE)
		context.waitForScreen(null)
	}

	/** The machines, with what goes in their slots (slot index to item id, count). */
	private enum class Machine(val picture: String, val title: String, val slots: Int, val items: Map<Int, Pair<String, Int>>) {
		CRAFTING("crafting", "Crafting", 10, mapOf(0 to ("crafting_table" to 1), 1 to ("oak_planks" to 1), 2 to ("oak_planks" to 1), 4 to ("oak_planks" to 1),
			5 to ("oak_planks" to 1))),
		FURNACE("furnace", "Furnace", 3, mapOf(0 to ("raw_iron" to 12), 1 to ("coal" to 7), 2 to ("iron_ingot" to 3))),
		SMOKER("smoker", "Smoker", 3, mapOf(0 to ("beef" to 5), 1 to ("oak_log" to 4))),
		BLAST("blast-furnace", "Blast Furnace", 3, mapOf(0 to ("raw_gold" to 8), 1 to ("charcoal" to 2), 2 to ("gold_ingot" to 1))),
		BREWING("brewing", "Brewing Stand", 5, mapOf(0 to ("potion" to 1), 1 to ("potion" to 1), 2 to ("potion" to 1),
			3 to ("nether_wart" to 1), 4 to ("blaze_powder" to 3))),
	}

	/**
	 * Opens [m] with its items, lit and half done (the game's own data: the furnaces' flame and arrow, the brewing stand's fuel,
	 * bubbles and arrow are the game's sprites over our shapes), at scale 4 and, in Cryptlight, 2; then closes it, the crafting
	 * grid emptied first so nothing lands in the player's inventory.
	 */
	private fun machine(context: ClientGameTestContext, server: TestServerContext, m: Machine, theme: String) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			val box = SimpleContainer(m.slots)
			val data = SimpleContainerData(4)
			player.openMenu(SimpleMenuProvider({ id, inv, _ ->
				when (m) {
					Machine.CRAFTING -> CraftingMenu(id, inv)
					Machine.FURNACE -> FurnaceMenu(id, inv, box, data)
					Machine.SMOKER -> SmokerMenu(id, inv, box, data)
					Machine.BLAST -> BlastFurnaceMenu(id, inv, box, data)
					Machine.BREWING -> BrewingStandMenu(id, inv, box, data)
				} as AbstractContainerMenu
			}, Component.literal(m.title)))
			// The crafting result is set by hand: with no block the menu works nothing out. Furnaces: lit time, lit duration, cooking progress, cooking total. Brewing: brew time left, fuel, brew total, fuel total.
			if (m == Machine.BREWING) intArrayOf(240, 12, 400, 20).forEachIndexed { i, v -> data.set(i, v) }
			else intArrayOf(120, 200, 110, 200).forEachIndexed { i, v -> data.set(i, v) }
			val menu = player.containerMenu
			for ((slot, item) in m.items) menu.slots[slot].set(ItemStack(item(item.first), item.second))
			menu.broadcastChanges()
		}
		context.waitFor { mc -> mc.gui.screen() is AbstractContainerScreen<*> && mc.player?.containerMenu?.slots?.size == m.slots + 36 }
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		for (scale in if (theme == "cryptlight") intArrayOf(4, 2) else intArrayOf(4)) {
			GameSteps.guiScale(context, scale)
			context.waitTicks(3)
			GameSteps.check(context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.container(mc.gui.screen()) }, "${m.title} isn't themed in $theme")
			context.takeScreenshot("machine-${m.picture}-$theme-s$scale")
		}
		GameSteps.guiScale(context, 4)
		server.runOnServer<RuntimeException> { s ->
			val menu = s.playerList.players.first().containerMenu
			for (i in 0 until m.slots) menu.slots[i].set(ItemStack.EMPTY)
		}
		closes(context, m.title, theme)
	}

	/**
	 * An anvil (no block: `ContainerLevelAccess.NULL` still works the result out) repairing a worn diamond sword with a diamond, so
	 * the name box holds the sword's name and the cost shows, `machine-anvil-<theme>-s<scale>`; with [error], a sword and a stick
	 * that make nothing, so the game asks for its error cross, `machine-anvil-error-<theme>-s4`.
	 */
	private fun anvil(context: ClientGameTestContext, server: TestServerContext, theme: String, error: Boolean) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.openMenu(SimpleMenuProvider({ id, inv, _ -> AnvilMenu(id, inv) }, Component.translatable("container.repair")))
			val menu = player.containerMenu
			menu.slots[0].set(ItemStack(item("diamond_sword")).apply { setDamageValue(900) })
			menu.slots[1].set(if (error) ItemStack(item("stick")) else ItemStack(item("diamond")))
			menu.broadcastChanges()
		}
		context.waitFor { mc -> mc.gui.screen() is AnvilScreen && mc.player?.containerMenu?.slots?.get(0)?.hasItem() == true }
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		val name = if (error) "anvil-error" else "anvil"
		shots(context, name, theme, if (error) intArrayOf(4) else null)
		empty(context, server, 3, name, theme)
	}

	/**
	 * An enchanting table (no block, so the costs are set by hand) with a sword and three lapis: the first row can be taken, the
	 * mouse on the second (the hovered plate, the game's tooltip), the third too dear for the player's 20 levels,
	 * `machine-enchanting-<theme>-s<scale>`.
	 */
	private fun enchanting(context: ClientGameTestContext, server: TestServerContext, theme: String) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.setExperienceLevels(20)
			player.openMenu(SimpleMenuProvider({ id, inv, _ -> EnchantmentMenu(id, inv) }, Component.translatable("container.enchant")))
			val menu = player.containerMenu as EnchantmentMenu
			menu.slots[0].set(ItemStack(item("diamond_sword")))
			menu.slots[1].set(ItemStack(item("lapis_lazuli"), 3))
			intArrayOf(5, 14, 30).forEachIndexed { i, c -> menu.costs[i] = c }
			menu.broadcastChanges()
		}
		context.waitFor { mc -> (mc.player?.containerMenu as? EnchantmentMenu)?.costs?.get(2) == 30 && mc.gui.screen() is EnchantmentScreen }
		context.waitTicks(GameSteps.SETTLE_TICKS)
		shots(context, "enchanting", theme, null) { mc ->
			val screen = mc.gui.screen() as AbstractContainerScreen<*>
			val scale = mc.window.guiScale.toDouble()
			// The second row: 108x19 at (60, 33) in the container.
			doubleArrayOf((pos(screen, "leftPos") + 100) * scale, (pos(screen, "topPos") + 41) * scale)
		}
		empty(context, server, 2, "enchanting table", theme)
	}

	/**
	 * A smithing table (no block) upgrading a diamond chestplate to netherite: template, base, addition and the result, the
	 * armour stand wearing it, `machine-smithing-<theme>-s<scale>`; with [error], a stick for the addition, which makes nothing,
	 * so the game asks for its error cross, `machine-smithing-error-<theme>-s4`.
	 */
	private fun smithing(context: ClientGameTestContext, server: TestServerContext, theme: String, error: Boolean) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.openMenu(SimpleMenuProvider({ id, inv, _ -> SmithingMenu(id, inv) }, Component.translatable("container.upgrade")))
			val menu = player.containerMenu
			menu.slots[0].set(ItemStack(item("netherite_upgrade_smithing_template")))
			menu.slots[1].set(ItemStack(item("diamond_chestplate")))
			menu.slots[2].set(ItemStack(item(if (error) "stick" else "netherite_ingot")))
			menu.broadcastChanges()
		}
		context.waitFor { mc -> mc.gui.screen() is SmithingScreen && mc.player?.containerMenu?.slots?.get(2)?.hasItem() == true }
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		val name = if (error) "smithing-error" else "smithing"
		shots(context, name, theme, if (error) intArrayOf(4) else null)
		empty(context, server, 4, name, theme)
	}

	/**
	 * A villager's trades (no villager: a plain merchant on the server and the offers sent as the game sends them), an
	 * apprentice with 30 XP and eight trades (so the list scrolls), the third out of stock and the second discounted. The
	 * player holds emeralds; the mouse clicks the first trade (its costs move into the slots, the bar shows the XP it adds)
	 * and stays on it, `machine-villager-<theme>-s<scale>`. With [outOfStock], the out of stock trade is clicked: the game's
	 * cross over the arrow, `machine-villager-out-<theme>-s4`.
	 */
	private fun villager(context: ClientGameTestContext, server: TestServerContext, theme: String, outOfStock: Boolean) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.inventory.setItem(VILLAGER_EMERALDS, ItemStack(item("emerald"), 64))
			val offers = MerchantOffers()
			listOf("bread" to 6, "cooked_porkchop" to 4, "iron_helmet" to 1, "bow" to 1, "arrow" to 16, "map" to 1, "lantern" to 1,
				"book" to 1).forEachIndexed { i, (id, n) ->
				val second = if (i == 1) Optional.of(ItemCost(item("coal"), 15)) else Optional.empty()
				offers.add(MerchantOffer(ItemCost(item("emerald"), 2 + i), second, ItemStack(item(id), n), 0, 12, 10, 0.05f))
			}
			offers[1].setSpecialPriceDiff(-1)
			offers[2].setToOutOfStock()
			val merchant = ClientSideMerchant(player)
			merchant.overrideOffers(offers)
			val id = player.openMenu(SimpleMenuProvider({ id, inv, _ -> MerchantMenu(id, inv, merchant) }, Component.literal("Librarian")))
			id.ifPresent { player.sendMerchantOffers(it, offers, 2, 30, true, true) }
		}
		context.waitFor { mc -> mc.gui.screen() is MerchantScreen && (mc.player?.containerMenu as? MerchantMenu)?.offers?.size == 8 }
		context.waitTicks(GameSteps.SETTLE_TICKS)
		val trade = if (outOfStock) 2 else 0
		val at = { mc: net.minecraft.client.Minecraft ->
			val screen = mc.gui.screen() as AbstractContainerScreen<*>
			val scale = mc.window.guiScale.toDouble()
			// Trade button i: 88x20 at (5, 18 + 20 i) in the container.
			doubleArrayOf((pos(screen, "leftPos") + 40) * scale, (pos(screen, "topPos") + 28 + 20 * trade) * scale)
		}
		GameSteps.guiScale(context, 4)
		val first = context.computeOnClient<DoubleArray, RuntimeException> { mc -> at(mc) }
		context.getInput().setCursorPos(first[0], first[1])
		context.waitTicks(3)
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		val name = if (outOfStock) "villager-out" else "villager"
		shots(context, name, theme, if (outOfStock) intArrayOf(4) else null, at)
		empty(context, server, 3, name, theme)
		server.runOnServer<RuntimeException> { s -> s.playerList.players.first().inventory.setItem(VILLAGER_EMERALDS, ItemStack.EMPTY) }
	}

	/**
	 * A grindstone (no block) mending two worn diamond swords into one, `machine-grindstone-<theme>-s<scale>`; with [error], a
	 * stick alone, which it can't take apart, so the game asks for its error cross, `machine-grindstone-error-<theme>-s4`.
	 */
	private fun grindstone(context: ClientGameTestContext, server: TestServerContext, theme: String, error: Boolean) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.openMenu(SimpleMenuProvider({ id, inv, _ -> GrindstoneMenu(id, inv) }, Component.translatable("container.grindstone_title")))
			val menu = player.containerMenu
			if (error) menu.slots[0].set(ItemStack(item("stick")))
			else {
				menu.slots[0].set(ItemStack(item("diamond_sword")).apply { setDamageValue(900) })
				menu.slots[1].set(ItemStack(item("diamond_sword")).apply { setDamageValue(1200) })
			}
			menu.broadcastChanges()
		}
		context.waitFor { mc -> mc.gui.screen() is GrindstoneScreen && mc.player?.containerMenu?.slots?.get(0)?.hasItem() == true &&
			(error || mc.player?.containerMenu?.slots?.get(2)?.hasItem() == true) }
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
		val name = if (error) "grindstone-error" else "grindstone"
		shots(context, name, theme, if (error) intArrayOf(4) else null)
		empty(context, server, 3, name, theme)
	}

	/**
	 * A stonecutter (no block) with 32 cobbled deepslate: its 17 recipes fill the list past its three rows (stone has only 11),
	 * so the scroller can move; the
	 * third recipe chosen (the selected plate, the result in its cell) and the mouse on the sixth (the hovered plate, its
	 * tooltip), `machine-stonecutter-<theme>-s<scale>`.
	 */
	private fun stonecutter(context: ClientGameTestContext, server: TestServerContext, theme: String) {
		server.runOnServer<RuntimeException> { s ->
			val player = s.playerList.players.first()
			player.openMenu(SimpleMenuProvider({ id, inv, _ -> StonecutterMenu(id, inv) }, Component.translatable("container.stonecutter")))
			val menu = player.containerMenu as StonecutterMenu
			menu.slots[0].set(ItemStack(item("cobbled_deepslate"), 32))
			menu.broadcastChanges()
			menu.clickMenuButton(player, 2)
			menu.broadcastChanges()
		}
		context.waitFor { mc -> mc.gui.screen() is StonecutterScreen &&
			(mc.player?.containerMenu as? StonecutterMenu)?.let { it.numberOfVisibleRecipes > 0 && it.selectedRecipeIndex == 2 } == true }
		context.waitTicks(GameSteps.SETTLE_TICKS)
		// Recipe i: 16x18 at (52 + 16 (i % 4), 15 + 18 (i / 4)) in the container; the sixth is i = 5.
		val at = { mc: net.minecraft.client.Minecraft ->
			val screen = mc.gui.screen() as AbstractContainerScreen<*>
			val scale = mc.window.guiScale.toDouble()
			doubleArrayOf((pos(screen, "leftPos") + 52 + 16 + 8) * scale, (pos(screen, "topPos") + 15 + 18 + 9) * scale)
		}
		shots(context, "stonecutter", theme, null, at)
		empty(context, server, 2, "stonecutter", theme)
	}

	/** Where the player's emeralds for the villager go: an empty slot of the main inventory. */
	private const val VILLAGER_EMERALDS = 30

	/**
	 * Pictures of the open container `machine-<name>-<theme>-s<scale>`, at [scales] (default: 4, and 2 in Cryptlight), each
	 * checked themed; [mouse] puts the mouse somewhere first (screen pixels), else it stays in the corner.
	 */
	private fun shots(context: ClientGameTestContext, name: String, theme: String, scales: IntArray?,
			mouse: ((net.minecraft.client.Minecraft) -> DoubleArray)? = null) {
		for (scale in scales ?: if (theme == "cryptlight") intArrayOf(4, 2) else intArrayOf(4)) {
			GameSteps.guiScale(context, scale)
			context.waitTicks(3)
			mouse?.let { m ->
				val at = context.computeOnClient<DoubleArray, RuntimeException> { mc -> m(mc) }
				context.getInput().setCursorPos(at[0], at[1])
				context.waitTicks(3)
			}
			GameSteps.check(context.computeOnClient<Boolean, RuntimeException> { mc -> ScreenSkin.container(mc.gui.screen()) }, "$name isn't themed in $theme")
			context.takeScreenshot("machine-$name-$theme-s$scale")
		}
		context.getInput().setCursorPos(0.0, 0.0)
		GameSteps.guiScale(context, 4)
	}

	/** Empties the open menu's first [slots] slots (nothing lands in the player's inventory), then [closes] it. */
	private fun empty(context: ClientGameTestContext, server: TestServerContext, slots: Int, what: String, theme: String) {
		server.runOnServer<RuntimeException> { s ->
			val menu = s.playerList.players.first().containerMenu
			for (i in 0 until slots) menu.slots[i].set(ItemStack.EMPTY)
		}
		closes(context, what, theme)
	}

	private fun item(id: String) = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id))

	private fun open(context: ClientGameTestContext, server: TestServerContext, m: Staged) {
		val size = when (m.kind) {
			Kind.CHEST, Kind.SHULKER -> m.rows * 9
			Kind.HOPPER -> 5
			Kind.DISPENSER -> 9
		}
		val box = SimpleContainer(size)
		server.runOnServer<RuntimeException> { s ->
			for (i in 0 until size) {
				val it = m.items[i]
				val stack = when {
					it != null -> ItemStack(item(it.first)).apply { if (it.second.isNotEmpty()) set(DataComponents.CUSTOM_NAME, Component.literal(it.second)) }
					m.filler.isNotEmpty() -> ItemStack(item(m.filler)).apply { set(DataComponents.CUSTOM_NAME, Component.literal(" ")) }
					else -> ItemStack.EMPTY
				}
				box.setItem(i, stack)
			}
			s.playerList.players.first().openMenu(SimpleMenuProvider({ id, inv, _ ->
				when (m.kind) {
					Kind.CHEST -> ChestMenu(CHESTS[m.rows - 1], id, inv, box, m.rows)
					Kind.SHULKER -> ShulkerBoxMenu(id, inv, box)
					Kind.HOPPER -> HopperMenu(id, inv, box)
					Kind.DISPENSER -> DispenserMenu(id, inv, box)
				} as AbstractContainerMenu
			}, Component.literal(m.title)))
		}
		context.waitFor { mc -> mc.gui.screen() is AbstractContainerScreen<*> && mc.player?.containerMenu?.slots?.size == size + 36 }
		context.getInput().setCursorPos(0.0, 0.0)
		context.waitTicks(GameSteps.SETTLE_TICKS)
	}

	private val CHESTS = listOf(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3, MenuType.GENERIC_9x4,
		MenuType.GENERIC_9x5, MenuType.GENERIC_9x6)
}
