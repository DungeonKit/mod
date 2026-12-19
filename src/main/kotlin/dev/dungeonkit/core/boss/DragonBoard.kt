package dev.dungeonkit.core.boss

/**
 * The five dragons of M7's last phase: the health of each living one, from the sidebar, and which are done for good, their statue
 * destroyed. A living dragon is never done, whatever its statue looks like.
 */
class DragonBoard {
	private val health = arrayOfNulls<String>(Dragon.entries.size)
	private val statueGone = BooleanArray(Dragon.entries.size)

	/** Goes up with every change, so a panel rebuilds only then. */
	var version = 0
		private set

	/** The sidebar's lines; whether anything changed. A dragon at 0 or without a line isn't alive. */
	fun onSidebar(lines: List<String>): Boolean {
		var changed = false
		for (d in Dragon.entries) {
			var text: String? = null
			for (line in lines) {
				if (!line.contains(d.word, ignoreCase = true)) continue
				val read = DragonLine.parse(line) ?: continue
				if (read.dragon == d && read.health > 0) {
					text = read.text
					break
				}
			}
			if (text != health[d.ordinal]) {
				health[d.ordinal] = text
				changed = true
			}
		}
		if (changed) version++
		return changed
	}

	/** Whether the block of [dragon]'s statue chin is air; once it was, the statue stays gone. Whether anything changed. */
	fun onChin(dragon: Dragon, air: Boolean): Boolean {
		if (!air || statueGone[dragon.ordinal]) return false
		statueGone[dragon.ordinal] = true
		version++
		return true
	}

	fun clear() {
		if (health.all { it == null } && statueGone.none { it }) return
		health.fill(null)
		statueGone.fill(false)
		version++
	}

	/** "640M" while it is alive, else null. */
	fun health(dragon: Dragon): String? = health[dragon.ordinal]

	fun done(dragon: Dragon): Boolean = statueGone[dragon.ordinal] && health[dragon.ordinal] == null

	fun doneCount(): Int = Dragon.entries.count { done(it) }
}
