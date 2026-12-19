package dev.dungeonkit.core.map

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import java.util.OptionalInt

/**
 * How many rooms the dungeon map last showed without a checkmark ([MapGrid.roomsLeft]), while clearing. The glue hands it the map's
 * colours on the ticks it asks for ([due]); everything else (no map, the boss, outside a dungeon) is "not known".
 */
class RoomsLeft {
	private var left = -1

	/** Twice a second is plenty: a checkmark comes once per room. */
	fun due(tick: Long): Boolean = tick % EVERY == 0L

	/** @param colours the 128×128 colours of the map in the ninth hotbar slot, `null` when there is none */
	fun read(colours: ByteArray?, state: DungeonState?) {
		val floor = state?.floor()?.orElse(null)
		left = if (colours == null || floor == null || !state.inDungeon() || state.phase() != RunPhase.CLEARING) -1
		else MapGrid.read(colours, floor.number())?.roomsLeft ?: -1
	}

	fun current(): OptionalInt = if (left < 0) OptionalInt.empty() else OptionalInt.of(left)

	private companion object {
		const val EVERY = 10L
	}
}
