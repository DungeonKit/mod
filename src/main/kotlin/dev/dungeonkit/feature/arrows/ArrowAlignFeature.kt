package dev.dungeonkit.feature.arrows

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.device.ArrowAlign
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.WorldLabel

/**
 * "Arrow Align": in Goldor's phase of F7 and M7, every arrow of the third device that still points the wrong way carries the number of
 * clicks it needs; a right one carries none, and once all are right one "Aligned" stands in the middle of the wall. The board comes
 * from [ArrowAlign]; the `mc` side ([dev.dungeonkit.mc.ArrowAlignScanner]) reads the item frames. An unknown board shows nothing.
 * Display only: it never clicks and never stops a click.
 */
class ArrowAlignFeature(config: Config) {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("arrow_align", "Arrow Align",
			"Writes on each arrow of the third device how many clicks it still needs (F7 and M7).", Category.BOSS, true)

		const val ALIGNED = "Aligned"

		/**
		 * Just in front of the arrow (a frame and its item reach about 0.1 out of the wall): any farther and, seen from the floor, the
		 * label slides off its own frame towards the middle of the wall.
		 */
		const val LABEL_X = ArrowAlign.X + 0.15

		/** From a frame's bottom edge to a label's: low in the frame, so the arrow's head stays in sight. */
		const val LABEL_RISE = 0.12

		/** The labels for a wall of [now] rotations: none for an unknown board, "Aligned" for a done one. */
		@JvmStatic
		fun labels(now: IntArray): List<WorldLabel> {
			val clicks = ArrowAlign.solve(now) ?: return emptyList()
			val out = ArrayList<WorldLabel>()
			for (i in clicks.indices) {
				if (clicks[i] == 0) continue
				val y = ArrowAlign.Y + i % ArrowAlign.SIDE
				val z = ArrowAlign.Z + i / ArrowAlign.SIDE
				out.add(WorldLabel(clicks[i].toString(), LABEL_X, y + LABEL_RISE, z + 0.5, Theme.TEXT_PRIMARY))
			}
			if (out.isEmpty()) {
				val middle = ArrowAlign.SIDE / 2
				out.add(WorldLabel(ALIGNED, LABEL_X, ArrowAlign.Y + middle + LABEL_RISE, ArrowAlign.Z + middle + 0.5, Theme.SUCCESS))
			}
			return out
		}
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private var inPhase = false
	/** Whether [shown] holds a wall that was read, so an unchanged one needs nothing. */
	private var read = false
	private val shown = IntArray(ArrowAlign.SIZE) { ArrowAlign.EMPTY }
	private var labels: List<WorldLabel> = emptyList()

	/** Every state the tracker publishes: on in Goldor's phase (floor 7 only has one). */
	fun onState(s: DungeonState?) {
		val now = s != null && s.inDungeon() && s.inBoss() && s.bossPhase().map { it == BossPhase.GOLDOR }.orElse(false)
		if (now == inPhase) return
		inPhase = now
		forget()
	}

	/** Whether the scanner should read the wall this tick. */
	fun active(): Boolean = settings.enabled() && inPhase

	/** The wall's rotations this tick ([ArrowAlign.EMPTY] where no arrow is); the labels change only when it did. */
	fun onWall(now: IntArray) {
		if (read && now.contentEquals(shown)) return
		read = true
		now.copyInto(shown)
		labels = labels(now)
	}

	/** Too far from the wall, or out of the phase: no labels until the wall is read again. */
	fun forget() {
		read = false
		labels = emptyList()
	}

	/** The labels to draw; the same list until the wall changes. */
	fun labels(): List<WorldLabel> = if (active()) labels else emptyList()
}
