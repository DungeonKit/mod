package dev.dungeonkit.feature.livid

import dev.dungeonkit.core.boss.Livid
import dev.dungeonkit.core.boss.LividFinder
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.mobs.HighlightStyle
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.WorldHighlight
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Real Livid": in the boss of floor 5 and M5, outlines the one Livid whose colour the ceiling's wool has, in the boss colour and the
 * highlight style of the starred mobs (docs/DESIGN.md "World highlights"), and, with the option "Livid panel", names that colour in a
 * one-line panel ("Livid  Red"). The logic is [LividFinder]; the `mc` side ([dev.dungeonkit.mc.LividScanner]) reads the wool and finds the body.
 * Display only: never hides the other Livids, never aims or hits.
 */
class RealLividFeature(
	config: Config, textWidth: ToIntFunction<String>, prefs: UiPrefs, private val now: LongSupplier?,
) : HudElement {
	companion object {
		const val PANEL_KEY = "panel"
		const val STYLE_KEY = "highlight_style"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("real_livid", "Real Livid",
			"Outlines the real Livid in the floor 5 boss, read from the colour of the wool in the ceiling.", Category.BOSS, true,
			OptionSpec.bool(PANEL_KEY, "Livid panel", "Names the real Livid's colour in a small panel during the fight.", false),
			OptionSpec.choice(STYLE_KEY, "Highlight style",
				"Draws the real Livid as a box, a thin box with lock-on brackets, or a thin box only.", HighlightStyle.LOCK_ON))

		/** In the default top-left column ([HudStack]); hidden outside the fight, so it leaves no hole. */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN

		const val TITLE = "Livid"

		/** The preview's Livid. */
		@JvmField
		val PREVIEW: Livid = Livid.HOCKEY

		private val SCENES = setOf(HudScene.BOSS)

		/** A boss, as the target card colours one. */
		@JvmStatic
		fun colour(): Int = Theme.DANGER

		/**
		 * One line, the header alone: "Livid" and the colour as its status, a muted "—" before the wool is read. A header over a single
		 * row would say the same thing twice (and read "Livid:" with nothing after it in a plain look). Room for the longest colour from
		 * the start, so the panel doesn't widen when the wool is read.
		 */
		@JvmStatic
		fun fill(p: Panel, real: Livid?) {
			p.clearRows()
			p.reserve(TITLE, null, longestColour())
			if (real != null) p.header(TITLE, real.colour, Theme.TEXT_PRIMARY)
			else p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED)
		}

		private fun longestColour(): String = Livid.entries.maxBy { it.colour.length }.colour
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val finder = LividFinder()
	private val livePanel = Panel(textWidth).sigil(Sigil.EYE).also { if (now != null) it.motion(prefs) }
	private val previewPanel = Panel(textWidth).sigil(Sigil.EYE)
	private var shownVersion = -1

	/** The box round the body while it is seen, rebuilt only when it moved ([seen] holds what it was built from). */
	private var boxes: List<WorldHighlight> = emptyList()
	private val seen = DoubleArray(8)

	init {
		fill(previewPanel, PREVIEW)
	}

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled() && settings.options().bool(PANEL_KEY)

	override fun scenes(): Set<HudScene> = SCENES

	override fun turn(): String = HudElement.BOSS_PHASE

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		finder.onState(s)
		if (!finder.active) lost()
	}

	/** Whether the scanner should read the wool and look for the body this tick. */
	fun active(): Boolean = settings.enabled() && finder.active

	/** The ceiling's wool this tick, as its registry path ("red_wool"). */
	fun onWool(path: String?) {
		val before = finder.real
		finder.onWool(path)
		if (finder.real != before) lost()
	}

	/** The real Livid, null before the wool is read or outside the fight. */
	fun real(): Livid? = finder.real

	/** The real Livid's body where it is now and one tick ago (px, py, pz), in sight of the player. */
	fun see(x: Double, y: Double, z: Double, px: Double, py: Double, pz: Double, width: Double, height: Double) {
		if (boxes.isNotEmpty() && seen[0] == x && seen[1] == y && seen[2] == z && seen[3] == px && seen[4] == py && seen[5] == pz
			&& seen[6] == width && seen[7] == height) return
		seen[0] = x; seen[1] = y; seen[2] = z; seen[3] = px; seen[4] = py; seen[5] = pz; seen[6] = width; seen[7] = height
		boxes = listOf(WorldHighlight.mob(x, y, z, px, py, pz, width, height, colour(), false))
	}

	/** The body is out of sight, gone, or not known. */
	fun lost() {
		boxes = emptyList()
	}

	/** How the real Livid is drawn (the "Highlight style" option). */
	fun style(): HighlightStyle = settings.options().choice(STYLE_KEY, HighlightStyle::class.java)

	/** The box round the real Livid, while it is in sight. */
	fun highlights(): List<WorldHighlight> = if (active()) boxes else emptyList()

	/** The same box, when the style has brackets. */
	fun bracketed(): List<WorldHighlight> = if (style().brackets()) highlights() else emptyList()

	override fun preview(): Panel = previewPanel.layout()

	override fun live(): Panel? {
		if (!finder.active || !settings.enabled()) {
			if (shownVersion != -1) {
				shownVersion = -1
				livePanel.resetWidth()
			}
			return null
		}
		now?.let { livePanel.now(it.asLong) }
		if (finder.version != shownVersion) {
			shownVersion = finder.version
			fill(livePanel, finder.real)
		}
		return livePanel.layout()
	}
}
