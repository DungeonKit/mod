package dev.dungeonkit.feature.openterminals

import dev.dungeonkit.core.boss.OpenTerminals
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.WorldLabel

/**
 * "Open terminals": in Goldor's phase of F7 and M7 every terminal that is still open carries a world label "Terminal" over the game's
 * own name tag, gone the moment somebody finishes it. Depth-tested like every label of ours, so only one in sight shows. With the
 * option "Only where nobody is" a terminal a teammate stands at has none. Which terminals are open comes from
 * [OpenTerminals]; the `mc` side ([dev.dungeonkit.mc.OpenTerminalScanner]) reads the stands and the players. Display only.
 */
class OpenTerminalsFeature(config: Config) {
	companion object {
		const val ALONE_KEY = "alone"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("open_terminals", "Open terminals",
			"Marks every terminal still open in Goldor's phase with a label, gone once it is done (F7 and M7).", Category.BOSS, true,
			OptionSpec.bool(ALONE_KEY, "Only where nobody is",
				"Hides the label of a terminal a teammate stands at, so you run to one nobody does.", false))

		const val LABEL = "Terminal"
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val terminals = OpenTerminals()
	/** Where each spot's stand was last seen, and how tall it is: x, y, z, height. */
	private val stands = Array(OpenTerminals.SPOTS.size) { DoubleArray(4) }
	/** Spots a teammate stands at, one bit each. */
	private var occupied = 0
	private var builtVersion = -1
	private var builtOccupied = -1
	private var labels: List<WorldLabel> = emptyList()

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) = terminals.onState(s)

	/** Whether the scanner should read the stands this tick. */
	fun active(): Boolean = settings.enabled() && terminals.active()

	/** A named armour stand at x, y, z, [height] tall ([plain] without formatting). */
	fun onStand(plain: String, x: Double, y: Double, z: Double, height: Double) {
		val i = terminals.onStand(plain, x, y, z)
		if (i < 0) return
		val at = stands[i]
		if (at[0] == x && at[1] == y && at[2] == z && at[3] == height) return
		at[0] = x
		at[1] = y
		at[2] = z
		at[3] = height
		builtVersion = -1
	}

	/** The spots teammates stand at this tick, one bit per index of [OpenTerminals.SPOTS]. */
	fun onPlayers(mask: Int) {
		occupied = mask
	}

	/** The labels to draw; the same list until a terminal, a stand or (with the option) a teammate's spot changed. */
	fun labels(): List<WorldLabel> {
		if (!active()) return emptyList()
		val mask = if (settings.options().bool(ALONE_KEY)) occupied else 0
		if (builtVersion == terminals.version && builtOccupied == mask) return labels
		builtVersion = terminals.version
		builtOccupied = mask
		val out = ArrayList<WorldLabel>()
		for (i in OpenTerminals.SPOTS.indices) {
			if (!terminals.open(i) || mask and (1 shl i) != 0) continue
			val (x, y, z, h) = stands[i]
			out.add(WorldLabel.overName(LABEL, x, y, z, h, false, Theme.TEXT_PRIMARY))
		}
		labels = out
		return labels
	}
}
