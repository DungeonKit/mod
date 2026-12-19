package dev.dungeonkit.core.target

import dev.dungeonkit.core.mobs.MobPairing
import dev.dungeonkit.core.mobs.StarredName
import dev.dungeonkit.core.model.PartyMember

/**
 * Which marked-mob tag floats over the body the player looks at: the tag spawned right after it ([MobPairing.bodyId]) wins at
 * once; else the nearest one with the body in reach under it ([MobPairing.inReach]). The scanner [start]s it for a body and
 * [offer]s every parsed tag nearby until one is the body's own; [best] is the answer. One instance, reused tick after tick:
 * nothing here allocates.
 */
class TagOver {
	private var bodyId = 0
	private var x = 0.0
	private var y = 0.0
	private var z = 0.0
	private var bestDistance = Double.MAX_VALUE

	/** The tag over the body so far, `null` while none fits. */
	var best: StarredName.Tag? = null
		private set

	/** Starts over for the body with entity id [bodyId] (any int: ids can be negative) standing at [x], [y], [z]. */
	fun start(bodyId: Int, x: Double, y: Double, z: Double): TagOver {
		this.bodyId = bodyId
		this.x = x
		this.y = y
		this.z = z
		best = null
		bestDistance = Double.MAX_VALUE
		return this
	}

	/** A tag with entity id [tagId] at [tx], [ty], [tz]; `true` when it is the body's own, so there is no need to look on. */
	fun offer(tagId: Int, tag: StarredName.Tag, tx: Double, ty: Double, tz: Double): Boolean {
		if (MobPairing.bodyId(tagId, tag.name()) == bodyId) {
			best = tag
			bestDistance = -1.0
			return true
		}
		if (!MobPairing.inReach(tx, ty, tz, x, y, z)) return false
		val dx = tx - x
		val dy = ty - y
		val dz = tz - z
		val d = dx * dx + dy * dy + dz * dz
		if (d < bestDistance) {
			bestDistance = d
			best = tag
		}
		return false
	}

	companion object {
		/** The party member called [name] (the tab list's case may differ from the profile's), or `null`. */
		@JvmStatic
		fun teammate(party: List<PartyMember>, name: String): PartyMember? = party.firstOrNull { it.name().equals(name, ignoreCase = true) }
	}
}
