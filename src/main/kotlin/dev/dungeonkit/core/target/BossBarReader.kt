package dev.dungeonkit.core.target

import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.text.Text
import java.util.Optional
import java.util.function.Function

/**
 * Reads boss bars into [Target]s ([BossHealth]) once per change, not once per tick: a bar's name is turned into text and
 * cleaned only when the name object is a new one (`key`, compared by identity: the game swaps it only when the server renames the
 * bar), and the same [Target] instance comes back while name, share and floor stay the same, so the card isn't refilled. One
 * reader keeps the last [SLOTS] bars, which is more than are ever up at once in a dungeon.
 *
 * @param text the bar's name as a string, formatting codes allowed (only asked for a new `key`)
 */
class BossBarReader<K : Any>(private val text: Function<K, String>) {
	companion object {
		const val SLOTS = 4
	}

	private val keys = arrayOfNulls<Any>(SLOTS)
	private val names = arrayOfNulls<String>(SLOTS)
	private val shares = FloatArray(SLOTS)
	private val floors = arrayOfNulls<Optional<Floor>>(SLOTS)
	private val targets = arrayOfNulls<Target>(SLOTS)
	private var next = 0

	/** How many times a name was turned into text and cleaned (for tests: an unchanged bar costs nothing). */
	var cleaned = 0
		private set

	/** The boss of the bar named `key` that is `progress` full, or `null` when its maximum is unknown ([BossHealth.of]). */
	fun read(key: K, progress: Float, floor: Optional<Floor>): Target? {
		var slot = keys.indexOfFirst { it === key }
		if (slot < 0) {
			slot = next
			next = (next + 1) % SLOTS
			keys[slot] = key
			names[slot] = Text.cleanLine(text.apply(key))
			cleaned++
			floors[slot] = null
			targets[slot] = null
		} else if (floors[slot] == floor && shares[slot].toBits() == progress.toBits()) {
			return targets[slot]
		}
		shares[slot] = progress
		floors[slot] = floor
		targets[slot] = BossHealth.of(names[slot], progress, floor)
		return targets[slot]
	}
}
