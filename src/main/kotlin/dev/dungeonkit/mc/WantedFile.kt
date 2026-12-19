package dev.dungeonkit.mc

import dev.dungeonkit.DungeonKit
import dev.dungeonkit.core.io.JsonFile
import dev.dungeonkit.core.wanted.WantedItems
import dev.dungeonkit.core.wanted.WantedList
import net.fabricmc.loader.api.FabricLoader

/**
 * The `/dk want` list in `config/dungeonkit-wanted.json`, next to the config: a list the player typed, not a setting, so
 * `/dk reset` leaves it alone. Read once at start; written on every change. A broken file is kept as a backup.
 */
object WantedFile {
	@JvmStatic
	fun load(): WantedItems {
		val json = JsonFile(FabricLoader.getInstance().configDir.resolve("dungeonkit-wanted.json"), "Wanted items") { message, cause ->
			DungeonKit.LOG.warn(message, cause)
		}
		val initial = json.read().map { WantedList.fromJson(it) }.orElse(WantedList.EMPTY)
		return WantedItems(initial) { json.write(it.toJson()) }
	}
}
