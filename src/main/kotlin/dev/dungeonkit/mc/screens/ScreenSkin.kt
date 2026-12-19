package dev.dungeonkit.mc.screens

import dev.dungeonkit.DungeonKit
import dev.dungeonkit.core.screens.MenuGroup
import dev.dungeonkit.core.screens.ScreenFamily
import dev.dungeonkit.core.theme.ThemeRegistry
import dev.dungeonkit.core.theme.ThemeSpec
import dev.dungeonkit.feature.screens.ScreensSettings
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.MenuColours
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.screens.ScreenLook
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen
import net.minecraft.client.gui.screens.DirectJoinServerScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.screens.ManageServerScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen
import net.minecraft.client.gui.screens.options.ChatOptionsScreen
import net.minecraft.client.gui.screens.options.FontOptionsScreen
import net.minecraft.client.gui.screens.options.LanguageSelectScreen
import net.minecraft.client.gui.screens.options.MouseSettingsScreen
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen
import net.minecraft.client.gui.screens.options.SoundOptionsScreen
import net.minecraft.client.gui.screens.options.VideoSettingsScreen
import net.minecraft.client.gui.screens.options.controls.ControlsScreen
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.inventory.AnvilScreen
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.CraftingScreen
import net.minecraft.client.gui.screens.inventory.DispenserScreen
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen
import net.minecraft.client.gui.screens.inventory.FurnaceScreen
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen
import net.minecraft.client.gui.screens.inventory.HopperScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.inventory.MerchantScreen
import net.minecraft.client.gui.screens.inventory.SmithingScreen
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
import net.minecraft.client.gui.screens.inventory.SmokerScreen
import net.minecraft.client.gui.screens.inventory.StonecutterScreen

/**
 * Which of Minecraft's screens are drawn in the theme now (docs/DESIGN.md "Themed screens"). A screen is themed when its class
 * *is* one of ours (a subclass from another mod keeps its look), its switch is on, no other mod restyles it
 * ([ScreenCompat]) and our drawing hasn't failed on it this session ([fail]). The mixins ask here and draw only then.
 */
object ScreenSkin {
	private var settings: ScreensSettings? = null
	private var prefs: UiPrefs? = null

	/** Screen classes whose drawing threw: vanilla for the rest of the session. */
	private val failed = HashSet<Class<*>>()

	/** What the pause menu's DungeonKit row opens: the settings as `/dk` does, and the HUD editor. */
	private var openSettings: Runnable? = null
	private var openHudEditor: Runnable? = null

	/** Called once at start. */
	@JvmStatic
	fun install(settings: ScreensSettings, prefs: UiPrefs) {
		this.settings = settings
		this.prefs = prefs
	}

	/** Called once at start, when the screens that `/dk` and `/dk gui` open are known. */
	@JvmStatic
	fun actions(openSettings: Runnable, openHudEditor: Runnable) {
		this.openSettings = openSettings
		this.openHudEditor = openHudEditor
	}

	/** Opens the settings as plain `/dk` does. */
	@JvmStatic
	fun openSettings() = openSettings?.run()

	/** Opens the HUD editor as `/dk gui` does. */
	@JvmStatic
	fun openHudEditor() = openHudEditor?.run()

	/** Whether the DungeonKit row goes under the buttons of [screen] (a themed pause menu). */
	@JvmStatic
	fun dkRow(screen: Screen?): Boolean = settings?.dkRow() == true && openSettings != null && themes(screen)

	/** Whether the colourblind palette is on (the anvil's error cross takes its danger swap). */
	@JvmStatic
	fun colourblind(): Boolean = prefs?.colourblind() == true

	/** Whether [screen] is drawn in the theme. */
	@JvmStatic
	fun themes(screen: Screen?): Boolean {
		val s = settings ?: return false
		if (screen == null || !s.enabled() || ScreenCompat.steppedBack()) return false
		val type = screen.javaClass
		if (type in failed) return false
		return when (type) {
			TitleScreen::class.java -> s.title()
			// F3+Esc pauses without the menu: nothing of ours then.
			PauseScreen::class.java -> s.pause() && (screen as PauseScreen).showsPauseMenu()
			in CONTAINERS -> s.containers()
			// The screens the title leads to, only before a world is loaded: in a world they keep the game's blur over it.
			in MENUS -> s.title() && Minecraft.getInstance().level == null
			else -> false
		}
	}

	/**
	 * The container classes drawn in the theme: chests (and every Hypixel menu, ender chest, barrel), shulker, hopper, dispenser
	 * the player's inventory and the machines (crafting table, furnace, smoker, blast furnace, brewing stand, anvil, enchanting
	 * table, smithing table) and the villager.
	 */
	private val CONTAINERS: Set<Class<*>> = setOf(ContainerScreen::class.java, ShulkerBoxScreen::class.java, HopperScreen::class.java,
		DispenserScreen::class.java, InventoryScreen::class.java, CraftingScreen::class.java, FurnaceScreen::class.java,
		SmokerScreen::class.java, BlastFurnaceScreen::class.java, BrewingStandScreen::class.java, AnvilScreen::class.java,
		EnchantmentScreen::class.java, MerchantScreen::class.java, SmithingScreen::class.java,
		GrindstoneScreen::class.java, StonecutterScreen::class.java)

	/**
	 * The screens the title screen leads to, drawn on the title's backdrop with themed lists and text fields: world
	 * select and creation, the server list and its dialogs, options and every sub-screen, language, packs, credits.
	 */
	private val MENUS: Set<Class<*>> = setOf(SelectWorldScreen::class.java, CreateWorldScreen::class.java, EditWorldScreen::class.java,
		ExperimentsScreen::class.java, WorldCreationGameRulesScreen::class.java, JoinMultiplayerScreen::class.java,
		ManageServerScreen::class.java, DirectJoinServerScreen::class.java, ConnectScreen::class.java, DisconnectedScreen::class.java,
		OptionsScreen::class.java, VideoSettingsScreen::class.java, SoundOptionsScreen::class.java, ControlsScreen::class.java,
		KeyBindsScreen::class.java, MouseSettingsScreen::class.java, ChatOptionsScreen::class.java, AccessibilityOptionsScreen::class.java,
		SkinCustomizationScreen::class.java, OnlineOptionsScreen::class.java, FontOptionsScreen::class.java,
		LanguageSelectScreen::class.java, PackSelectionScreen::class.java, CreditsAndAttributionScreen::class.java,
		TelemetryInfoScreen::class.java)

	private val WORLDS: Set<Class<*>> = setOf(SelectWorldScreen::class.java, CreateWorldScreen::class.java, EditWorldScreen::class.java,
		ExperimentsScreen::class.java, WorldCreationGameRulesScreen::class.java)
	private val SERVERS: Set<Class<*>> = setOf(JoinMultiplayerScreen::class.java, ManageServerScreen::class.java,
		DirectJoinServerScreen::class.java, ConnectScreen::class.java, DisconnectedScreen::class.java)

	/** Which group of the title's screens [screen] is in, for its backdrop motif: worlds, servers, or the rest (options). */
	@JvmStatic
	fun menuGroup(screen: Screen): MenuGroup = when (screen.javaClass) {
		in WORLDS -> MenuGroup.WORLDS
		in SERVERS -> MenuGroup.SERVERS
		else -> MenuGroup.OPTIONS
	}

	/** Whether [screen] is one the title leads to, themed now. */
	@JvmStatic
	fun menu(screen: Screen?): Boolean = screen != null && screen.javaClass in MENUS && themes(screen)

	/** Whether [screen]'s backdrop is the title's (a themed menu screen, a theme with its own backdrop, the option on). */
	@JvmStatic
	fun menuBackdrop(screen: Screen?): Boolean = menu(screen) && backdrop(screen)

	/** Whether lists and text fields on the screen open now are drawn in the theme: on a menu screen with our backdrop. */
	@JvmStatic
	fun menuWidgetsNow(): Boolean = menuBackdrop(Minecraft.getInstance().gui.screen())

	/** Whether [screen] is a themed container. */
	@JvmStatic
	fun container(screen: Screen?): Boolean = screen != null && screen.javaClass in CONTAINERS && themes(screen)

	/** Whether [screen] is a themed container that leaves out Hypixel's filler panes. */
	@JvmStatic
	fun hidesFiller(screen: Screen?): Boolean = settings?.hideFiller() == true && container(screen)

	/** Whether tooltips are drawn in the theme now: their switch on and a themed screen open. */
	@JvmStatic
	fun tooltipsNow(): Boolean = settings?.tooltips() == true && themesNow()

	/** Whether the screen open now is themed. */
	@JvmStatic
	fun themesNow(): Boolean = themes(Minecraft.getInstance().gui.screen())

	/** Whether buttons on the screen open now get the theme's button. */
	@JvmStatic
	fun buttonsNow(): Boolean = settings?.buttons() == true && themesNow()

	/** Whether the screen open now puts its buttons in one of our windows (the pause menu, a container's frame). */
	@JvmStatic
	fun windowNow(): Boolean = Minecraft.getInstance().gui.screen().let { it is PauseScreen || (it != null && it.javaClass in CONTAINERS) }

	/** Whether [screen]'s backdrop is ours: never in Competitive, which keeps the game's panorama. */
	@JvmStatic
	fun backdrop(screen: Screen?): Boolean = settings?.backdrop() == true && themes(screen) && family() != ScreenFamily.PANORAMA

	/** Whether the wordmark goes under the logo of [screen]. */
	@JvmStatic
	fun wordmark(screen: Screen?): Boolean = settings?.wordmark() == true && themes(screen)

	/** Whether the backdrop moves: its option on and Reduce motion off. */
	@JvmStatic
	fun animated(): Boolean = settings?.animatedBackdrop() == true && prefs?.reduceMotion() != true

	/** The look of the theme drawn now. */
	@JvmStatic
	fun look(): ScreenLook = ScreenLook.of(family(), MenuColours.current())

	private var lastSpec: ThemeSpec? = null
	private var lastFamily = ScreenFamily.CRYPT

	/** The family of the theme drawn now; worked out again only when the theme changes. */
	@JvmStatic
	fun family(): ScreenFamily {
		val spec = Look.current().spec()
		if (spec !== lastSpec) {
			lastFamily = ScreenFamily.of(spec) { ThemeRegistry.installed().find(it).orElse(null) }
			lastSpec = spec
		}
		return lastFamily
	}

	/**
	 * Our drawing threw on a screen of [type]: that class goes back to vanilla for the session, and the log says so once. The
	 * caller draws what the game would have.
	 */
	@JvmStatic
	fun fail(type: Class<*>, e: Throwable) {
		if (failed.add(type)) DungeonKit.LOG.error("Drawing {} in the theme failed; it is drawn as the game draws it until restart", type.simpleName, e)
	}

	/** For the game test: whether drawing [type] has failed. */
	@JvmStatic
	fun hasFailed(type: Class<*>): Boolean = type in failed
}
