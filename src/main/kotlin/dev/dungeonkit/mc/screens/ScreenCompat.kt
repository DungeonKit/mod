package dev.dungeonkit.mc.screens

import dev.dungeonkit.DungeonKit
import net.fabricmc.loader.api.FabricLoader

/**
 * Mods that already restyle Minecraft's screens: while one is loaded we leave those screens alone, so there are never two
 * frames. The mods listed repaint buttons, menus, every container screen and tooltips by default, and their settings can't be
 * read from here, so we step back from every screen. Mods that only add or remove buttons are not listed: their buttons get
 * our theme like the rest.
 */
object ScreenCompat {
	/** Mod ids that restyle every screen we do. */
	private val RESTYLE_ALL = listOf("blackaddons", "blackaddons-cheat", "blackaddons-extras")

	/** The loaded mod that restyles the screens, or null; asked once. */
	@JvmStatic
	val other: String? by lazy {
		val loader = FabricLoader.getInstance()
		RESTYLE_ALL.firstOrNull { loader.isModLoaded(it) }?.also {
			DungeonKit.LOG.info("{} already restyles Minecraft's screens; DungeonKit leaves them to it", it)
		}
	}

	/** Whether another mod has the screens. */
	@JvmStatic
	fun steppedBack(): Boolean = other != null
}
