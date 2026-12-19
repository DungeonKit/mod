package dev.dungeonkit.core.leap

import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.PartyMember
import dev.dungeonkit.core.text.Text

/** A player head in the leap menu: its container slot and its item name, formatting already stripped. */
data class LeapHead(val slot: Int, val name: String)

/** A head that belongs to a teammate whose class is known; [dead] teammates can't be leapt to. */
data class LeapMark(val slot: Int, val dungeonClass: DungeonClass, val dead: Boolean)

/**
 * Hypixel's teammate picker, opened by Spirit Leap and Infinileap. The heads fill in after the menu opens, and a rank can
 * stand before the name.
 */
object LeapMenu {
	private val TITLES = setOf("Spirit Leap", "Teleport to Player")

	// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/dungeon/leapmenu/LeapMenu.kt (playerRegex),
	// tied to the end and to a username's 16 characters.
	private val HEAD_NAME = Regex("""^(?:\[.+?] )?(\w{1,16})$""")

	@JvmStatic
	fun isMenu(title: String): Boolean = Text.cleanLine(title) in TITLES

	/** The player a head's item name stands for, rank dropped; `null` when the name isn't a username. */
	@JvmStatic
	fun headOwner(itemName: String): String? = HEAD_NAME.find(itemName.trim())?.groupValues?.get(1)

	/**
	 * The heads that belong to a teammate whose class is known, matched by name ignoring case, in slot order. A name on
	 * two heads is marked on the first only.
	 */
	@JvmStatic
	fun marks(heads: List<LeapHead>, party: List<PartyMember>): List<LeapMark> {
		val seen = HashSet<String>()
		return heads.sortedBy { it.slot }.mapNotNull { head ->
			val owner = headOwner(head.name)?.lowercase() ?: return@mapNotNull null
			val member = party.firstOrNull { it.name.lowercase() == owner } ?: return@mapNotNull null
			val c = member.dungeonClass().orElse(null) ?: return@mapNotNull null
			if (seen.add(owner)) LeapMark(head.slot, c, member.dead()) else null
		}
	}
}
