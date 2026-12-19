package dev.dungeonkit.core.boss

/**
 * The five dragons of M7's last phase: the word the sidebar names them by, the colour players call them, and the block of their
 * statue's chin, which is air once the statue is destroyed.
 * Facts from NoammAddons (CC0): features/impl/floor7/dragons/WitherDragonEnum.kt and DragonCheck.kt.
 */
enum class Dragon(val word: String, val colour: String, val chinX: Int, val chinY: Int, val chinZ: Int) {
	POWER("Power", "Red", 32, 19, 59),
	FLAME("Flame", "Orange", 80, 19, 56),
	APEX("Apex", "Green", 32, 18, 94),
	ICE("Ice", "Blue", 79, 19, 94),
	SOUL("Soul", "Purple", 56, 18, 128);

	/** "Power Dragon", as the sidebar writes it (in any case). */
	val sidebarName: String = "$word Dragon"
}
