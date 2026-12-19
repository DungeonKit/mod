package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.DungeonState

/**
 * Which Livid is real, from the ceiling's wool. Looks only in the boss of floor 5 or M5; the wool is read every tick there, because its
 * colour can change. A block that is no Livid's wool keeps what was known. Leaving the
 * boss forgets it.
 */
class LividFinder {
	/** In the boss of floor 5 or M5, where the wool means something. */
	var active: Boolean = false
		private set

	/** The real Livid, null until the wool has been read. */
	var real: Livid? = null
		private set

	/** Goes up with every change of [active] or [real], so a panel rebuilds only then. */
	var version: Int = 0
		private set

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		val now = s != null && s.inDungeon() && s.inBoss() && s.floor().map { it.number() == FLOOR }.orElse(false)
		if (now == active) return
		active = now
		real = null
		version++
	}

	/** The registry path of the block at the wool's place this tick ("red_wool"), or null when it can't be read. */
	fun onWool(path: String?) {
		if (!active) return
		val livid = Livid.byWool(path) ?: return
		if (livid == real) return
		real = livid
		version++
	}

	companion object {
		const val FLOOR = 5
	}
}
